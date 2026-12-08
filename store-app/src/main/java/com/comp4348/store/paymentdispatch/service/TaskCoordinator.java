package com.comp4348.store.paymentdispatch.service;

import com.comp4348.common.events.*;
import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.orderinitiation.service.OrderWorkflowService;
import com.comp4348.store.paymentdispatch.domain.*;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask.Phase;
import com.comp4348.store.paymentdispatch.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.slf4j.*;
import java.util.*;

/** Short database transactions. No network requests while order/stock rows are locked. */
@Service @Transactional
public class TaskCoordinator {
    private static final Logger log=LoggerFactory.getLogger(TaskCoordinator.class);
    private final OrderRepository orders;
    private final OrderWorkflowService workflow;
    private final ProcessingTaskRepository tasks;
    private final PaymentRepository payments;
    private final EmailOutboxRepository outbox;
    private final String storeAccount;
    private final long dispatchDelay;
    public TaskCoordinator(OrderRepository orders, OrderWorkflowService workflow, ProcessingTaskRepository tasks,
                           PaymentRepository payments, EmailOutboxRepository outbox,
                           @Value("${store.processing.store-account:store}") String storeAccount,
                           @Value("${store.processing.dispatch-delay-seconds:3}") long dispatchDelay) {
        this.orders=orders; this.workflow=workflow; this.tasks=tasks; this.payments=payments;
        this.outbox=outbox; this.storeAccount=storeAccount; this.dispatchDelay=dispatchDelay;
    }
    public record Claim(Long orderId,String token,Phase phase,PaymentRequest transfer,DeliveryRequestEvent delivery) { }
    public void discover() {
        for(Long id:orders.findUnscheduledReserved(PageRequest.of(0,20))) {
            Order order=orders.findByIdForUpdate(id).orElseThrow();
            if(order.getStatus()==OrderStatus.STOCK_RESERVED && !tasks.existsById(id)) tasks.save(new ProcessingTask(id));
        }
    }
    private boolean cancelled(Order o) { return o.getStatus()==OrderStatus.CANCELLED || o.getStatus()==OrderStatus.REFUNDED; }
    public Claim claim(Long id) {
        Order o=orders.findByIdForUpdate(id).orElseThrow();
        ProcessingTask t=tasks.lock(id).orElseThrow();
        if(!t.available()) return null;
        Payment p=payments.findByOrderId(id).orElse(null);
        if(t.getPhase()==Phase.PAYMENT) {
            if(p==null && cancelled(o)) { notifyCancelled(o); t.advance(Phase.DONE,0); return null; }
            if(p!=null && p.getStatus()==PaymentStatus.SUCCEEDED) {
                t.advance(cancelled(o)?Phase.REFUND:Phase.DISPATCH,0); return null;
            }
            if(o.getStatus()==OrderStatus.STOCK_RESERVED) workflow.startPayment(id);
            if(p==null) payments.save(new Payment(o,o.getTotalAmount()));
            return new Claim(id,t.claim(),Phase.PAYMENT,new PaymentRequest(id,o.getCustomerBankAccountId(),storeAccount,o.getTotalAmount()),null);
        }
        if(t.getPhase()==Phase.DISPATCH) {
            if(cancelled(o)) { notifyCancelled(o); t.advance(Phase.REFUND,0); return null; }
            if(o.getStatus()==OrderStatus.PAYMENT_CONFIRMED) workflow.beginDispatch(id);
            if(o.getStatus()!=OrderStatus.DISPATCHING) { t.advance(Phase.DONE,0); return null; }
            Map<Long,List<DeliveryRequestEvent.OrderLine>> allocations=new LinkedHashMap<>();
            for(OrderItem item:o.getItems()) allocations.computeIfAbsent(item.getWarehouse().getId(), k->new ArrayList<>())
                    .add(new DeliveryRequestEvent.OrderLine(item.getProduct().getId(),item.getQuantity()));
            var warehouses=allocations.entrySet().stream().map(e->new DeliveryRequestEvent.WarehouseItems(e.getKey(),e.getValue())).toList();
            return new Claim(id,t.claim(),Phase.DISPATCH,null,new DeliveryRequestEvent(id,o.getDeliveryAddress(),warehouses));
        }
        if(t.getPhase()==Phase.REFUND) {
            if(p==null || p.getStatus()!=PaymentStatus.SUCCEEDED) { t.advance(Phase.DONE,0); return null; }
            return new Claim(id,t.claim(),Phase.REFUND,new PaymentRequest(id,storeAccount,o.getCustomerBankAccountId(),p.getAmount()),null);
        }
        return null;
    }
    public void transferred(Claim c,PaymentResponse response) {
        Order o=orders.findByIdForUpdate(c.orderId()).orElseThrow();
        ProcessingTask t=tasks.lock(c.orderId()).orElseThrow();
        if(!t.owned(c.token())) return;
        Payment p=payments.findByOrderId(c.orderId()).orElseThrow();
        if(c.phase()==Phase.REFUND) {
            if(!response.success()) {
                notifyOnce(o,"refund-failed","Refund requires attention","Refund for order "+o.getId()+" was rejected: "+response.failureReason());
                t.block("Refund rejected; manual reconciliation required: "+response.failureReason()); return;
            }
            p.setStatus(PaymentStatus.REFUNDED); workflow.confirmRefund(c.orderId());
            notifyOnce(o,"refund","Refund completed","Payment for order "+o.getId()+" has been refunded.");
            t.advance(Phase.DONE,0);
        } else if(response.success()) {
            p.setStatus(PaymentStatus.SUCCEEDED); p.setBankReference(response.reference());
            if(cancelled(o)) { notifyCancelled(o); t.advance(Phase.REFUND,0); }
            else { workflow.confirmPayment(c.orderId()); t.advance(Phase.DISPATCH,dispatchDelay); }
        } else {
            p.setStatus(PaymentStatus.FAILED);
            if(!cancelled(o)) workflow.rejectPayment(c.orderId());
            notifyCancelled(o); t.advance(Phase.DONE,0);
        }
        log.info("IN Bank order={} phase={} success={} next={}",c.orderId(),c.phase(),response.success(),t.getPhase());
    }
    public void dispatched(Claim c) {
        Order o=orders.findByIdForUpdate(c.orderId()).orElseThrow();
        ProcessingTask t=tasks.lock(c.orderId()).orElseThrow();
        if(!t.owned(c.token())) return;
        if(cancelled(o)) { notifyCancelled(o); t.advance(Phase.REFUND,0); }
        else { workflow.confirmDispatch(o.getId()); t.advance(Phase.DONE,0); }
        log.info("IN DeliveryCo accepted order={}, stock={}",o.getId(),o.getStockStatus());
    }
    public void failed(Claim c,Exception failure) {
        Order o=orders.findByIdForUpdate(c.orderId()).orElseThrow();
        ProcessingTask t=tasks.lock(c.orderId()).orElseThrow();
        if(!t.owned(c.token())) return;
        // Timeout/5xx is an UNKNOWN outcome; retry same remote key, never blindly restore/refund.
        if(failure instanceof org.springframework.web.client.HttpClientErrorException http
                && (http.getStatusCode().value()==400 || http.getStatusCode().value()==422) && c.phase()==Phase.DISPATCH) {
            workflow.cancelAfterFailure(o.getId()); notifyCancelled(o); t.advance(Phase.REFUND,0);
        } else if(failure instanceof org.springframework.web.client.HttpClientErrorException http
                && http.getStatusCode().value()!=408 && http.getStatusCode().value()!=429) {
            t.block("Manual reconciliation required: "+failure.getMessage());
        } else t.retry(failure.getMessage());
        log.warn("RETRY order={} phase={} attempts={} next={} error={}",o.getId(),t.getPhase(),t.getAttempts(),t.getNextAttemptAt(),t.getLastError());
    }
    public void cancel(Long id,Long customerId) {
        Order o=orders.findByIdForUpdate(id).orElseThrow();
        workflow.cancelByCustomer(id,customerId); notifyCancelled(o);
        ProcessingTask t=tasks.lock(id).orElse(null);
        if(t==null) return;
        // An in-flight payment MUST first be reconciled by its worker; preserve its lease/token.
        if(t.getPhase()==Phase.DISPATCH) t.advance(Phase.REFUND,0);
    }
    /** C calls after its definitive failure handler has cancelled the order and restored inventory. */
    public void enqueueRefund(Long id) {
        Order o=orders.findByIdForUpdate(id).orElseThrow();
        if(!cancelled(o)) throw new IllegalStateException("Cancel the order before requesting a refund");
        notifyCancelled(o);
        Payment p=payments.findByOrderId(id).orElse(null);
        if(p==null || p.getStatus()==PaymentStatus.FAILED || p.getStatus()==PaymentStatus.REFUNDED) return;
        ProcessingTask t=tasks.lock(id).orElseGet(()->tasks.save(new ProcessingTask(id)));
        if(p.getStatus()==PaymentStatus.SUCCEEDED && t.getPhase()!=Phase.REFUND) t.advance(Phase.REFUND,0);
    }
    private void notifyCancelled(Order o) { notifyOnce(o,"cancelled","Order cancelled","Order "+o.getId()+" was cancelled. Any captured payment will be refunded."); }
    private void notifyOnce(Order o,String event,String subject,String body) {
        String key="order:"+o.getId()+":"+event;
        if(!outbox.existsById(key)) outbox.save(new EmailOutbox(o.getId(),event,o.getCustomer().getEmail(),subject,body));
    }
}
