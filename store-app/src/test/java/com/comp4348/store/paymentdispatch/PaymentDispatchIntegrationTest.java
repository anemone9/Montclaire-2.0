package com.comp4348.store.paymentdispatch;
import com.comp4348.common.events.*;
import com.comp4348.store.PostgresTestConfiguration;
import com.comp4348.store.auth.*;
import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.orderinitiation.repository.*;
import com.comp4348.store.orderinitiation.service.*;
import com.comp4348.store.paymentdispatch.client.*;
import com.comp4348.store.paymentdispatch.domain.*;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask.Phase;
import com.comp4348.store.paymentdispatch.repository.*;
import com.comp4348.store.paymentdispatch.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.junit.jupiter.api.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
@SpringBootTest(properties={"store.processing.enabled=false","store.processing.dispatch-delay-seconds=0",
        "spring.rabbitmq.listener.simple.auto-startup=false","spring.rabbitmq.dynamic=false"})
@Import(PostgresTestConfiguration.class)
class PaymentDispatchIntegrationTest {
    @Autowired TaskCoordinator coordinator;
    @Autowired ProcessingTaskRepository tasks;
    @Autowired PaymentRepository payments;
    @Autowired EmailOutboxRepository outbox;
    @Autowired OrderPlacementService placement;
    @Autowired OrderRepository orders;
    @Autowired WarehouseStockRepository stocks;
    @Autowired ProductRepository products;
    @Autowired WarehouseRepository warehouses;
    @Autowired UserRepository users;
    @Autowired TransactionTemplate tx;
    @Autowired PaymentService payment;
    @Autowired DispatchService dispatch;
    @MockBean BankClient bank;
    @MockBean DeliveryCoClient delivery;
    Long testProductId;
    @BeforeEach void clear() {
        outbox.deleteAll(); tasks.deleteAll(); payments.deleteAll(); orders.deleteAll();
        stocks.deleteAll();
        var testProduct=products.findAll().stream().findFirst().orElseThrow();
        testProductId=testProduct.getId();
        for(var warehouse:warehouses.findAll()) stocks.save(new WarehouseStock(warehouse,testProduct,10));
    }
    Long order() { return order(1); }
    Long order(int quantity) {
        var customer=users.findByUsername("customer").orElseThrow();
        return placement.placeOrder(customer,new OrderPlacementService.PlaceOrderRequest(testProductId,quantity,"Sydney")).getId();
    }
    TaskCoordinator.Claim claim(Long id) { coordinator.discover(); return coordinator.claim(id); }
    void due(Long id) { tx.executeWithoutResult(s->{var task=tasks.lock(id).orElseThrow(); task.advance(task.getPhase(),0);}); }
    ProcessingWorker worker() { return new ProcessingWorker(coordinator,tasks,payment,dispatch); }
    PaymentResponse success(Long id) { return new PaymentResponse(id,true,"ref-"+id,null); }
    int reserved() { return stocks.findAll().stream().mapToInt(WarehouseStock::getQuantityReserved).sum(); }
    @Test void multiWarehouseDispatchContainsAllAllocationsAndAddress() {
        Long id=order(15); coordinator.transferred(claim(id),success(id));
        var dispatch=coordinator.claim(id);
        assertEquals("Sydney",dispatch.delivery().customerAddress());
        assertEquals(2,dispatch.delivery().warehouseItems().size());
        assertEquals(15,dispatch.delivery().warehouseItems().stream().flatMap(w->w.items().stream()).mapToInt(DeliveryRequestEvent.OrderLine::quantity).sum());
    }
    @Test void definitiveDeliveryRejectionRestoresStockAndSchedulesRefund() {
        Long id=order(); coordinator.transferred(claim(id),success(id));
        var dispatch=coordinator.claim(id);
        coordinator.failed(dispatch,org.springframework.web.client.HttpClientErrorException.create(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid warehouse",org.springframework.http.HttpHeaders.EMPTY,new byte[0],null));
        assertEquals(OrderStatus.CANCELLED,orders.findById(id).orElseThrow().getStatus());
        assertEquals(0,reserved()); assertEquals(Phase.REFUND,tasks.findById(id).orElseThrow().getPhase());
    }
    @Test void definitiveRefundFailureIsVisibleAndEnqueuesStatusNotification() {
        Long id=order(); coordinator.transferred(claim(id),success(id));
        coordinator.cancel(id,users.findByUsername("customer").orElseThrow().getId());
        coordinator.transferred(coordinator.claim(id),new PaymentResponse(id,false,null,"insufficient funds"));
        assertEquals(Phase.BLOCKED,tasks.findById(id).orElseThrow().getPhase());
        assertEquals(2,outbox.count()); assertEquals(PaymentStatus.SUCCEEDED,payments.findByOrderId(id).orElseThrow().getStatus());
    }
    @Test void acceptedPaymentAndDispatchFinaliseStockExactlyOnce() {
        Long id=order(); var c=claim(id); coordinator.transferred(c,success(id));
        assertEquals(OrderStatus.PAYMENT_CONFIRMED,orders.findById(id).orElseThrow().getStatus());
        var d=coordinator.claim(id); dispatch.process(d);
        assertEquals(OrderStatus.DISPATCHED,orders.findById(id).orElseThrow().getStatus());
        assertEquals(StockStatus.FINALISED,orders.findById(id).orElseThrow().getStockStatus());
        assertEquals(0,reserved()); assertEquals(Phase.DONE,tasks.findById(id).orElseThrow().getPhase());
        worker().processOne(id); verify(delivery,times(1)).requestDelivery(any());
    }
    @Test void bankOutagePreservesReservationAndNewWorkerResumesDurableTask() {
        Long id=order(); coordinator.discover();
        when(bank.transfer(any(),eq("payment"))).thenThrow(new ResourceAccessException("Bank offline"));
        worker().processOne(id);
        assertEquals(OrderStatus.PAYMENT_PENDING,orders.findById(id).orElseThrow().getStatus());
        assertEquals(1,reserved()); assertEquals(1,tasks.findById(id).orElseThrow().getAttempts());
        assertNotNull(tasks.findById(id).orElseThrow().getLastError()); verifyNoInteractions(delivery);
        when(bank.transfer(any(),eq("payment"))).thenReturn(success(id)); due(id);
        worker().processOne(id); worker().processOne(id);
        assertEquals(OrderStatus.DISPATCHED,orders.findById(id).orElseThrow().getStatus());
    }
    @Test void unknownPaymentOutcomeRetriesSameKeyAndDispatchesOnce() {
        Long id=order(); coordinator.discover();
        AtomicReference<PaymentRequest> first=new AtomicReference<>();
        when(bank.transfer(any(),eq("payment"))).thenAnswer(invocation->{first.set(invocation.getArgument(0)); throw new ResourceAccessException("Response lost after debit");});
        worker().processOne(id);
        when(bank.transfer(any(),eq("payment"))).thenAnswer(invocation->{assertEquals(first.get(),invocation.getArgument(0)); return success(id);});
        due(id); worker().processOne(id); worker().processOne(id);
        assertEquals(1,payments.count()); verify(bank,times(2)).transfer(any(),eq("payment")); verify(delivery,times(1)).requestDelivery(any());
    }
    @Test void deliveryResponseLossRetriesSameRequestAndDeductsStockOnce() {
        Long id=order(); coordinator.transferred(claim(id),success(id));
        doThrow(new ResourceAccessException("Delivery response lost")).doNothing().when(delivery).requestDelivery(any());
        int before=stocks.findAll().stream().mapToInt(WarehouseStock::getQuantityOnHand).sum();
        worker().processOne(id);
        assertEquals(OrderStatus.DISPATCHING,orders.findById(id).orElseThrow().getStatus()); assertEquals(1,reserved());
        due(id); worker().processOne(id);
        assertEquals(before-1,stocks.findAll().stream().mapToInt(WarehouseStock::getQuantityOnHand).sum()); assertEquals(0,reserved());
        var captor=org.mockito.ArgumentCaptor.forClass(DeliveryRequestEvent.class);
        verify(delivery,times(2)).requestDelivery(captor.capture()); assertEquals(captor.getAllValues().get(0),captor.getAllValues().get(1));
    }
    @Test void bankRejectionCancelsReleasesStockAndEnqueuesEmailInSameTransaction() {
        Long id=order(); coordinator.transferred(claim(id),new PaymentResponse(id,false,null,"insufficient funds"));
        assertEquals(OrderStatus.CANCELLED,orders.findById(id).orElseThrow().getStatus()); assertEquals(0,reserved());
        assertEquals(PaymentStatus.FAILED,payments.findByOrderId(id).orElseThrow().getStatus()); assertEquals(1,outbox.count()); verifyNoInteractions(delivery);
    }
    @Test void latePaymentAfterCancellationIsRefundedWithoutDispatch() {
        Long id=order(); var c=claim(id); Long customer=users.findByUsername("customer").orElseThrow().getId();
        coordinator.cancel(id,customer); coordinator.transferred(c,success(id));
        assertEquals(OrderStatus.CANCELLED,orders.findById(id).orElseThrow().getStatus()); assertEquals(Phase.REFUND,tasks.findById(id).orElseThrow().getPhase());
        var refund=coordinator.claim(id); assertEquals("store",refund.transfer().customerAccountId());
        coordinator.transferred(refund,success(id));
        assertEquals(OrderStatus.REFUNDED,orders.findById(id).orElseThrow().getStatus()); assertEquals(0,reserved());
        assertEquals(PaymentStatus.REFUNDED,payments.findByOrderId(id).orElseThrow().getStatus()); assertEquals(2,outbox.count()); verifyNoInteractions(delivery);
    }
    @Test void duplicateWorkersCannotClaimActiveLeaseAndStaleResultCannotAdvanceTask() {
        Long id=order(); var first=claim(id); assertNull(coordinator.claim(id));
        due(id); var second=coordinator.claim(id);
        coordinator.transferred(first,success(id)); assertEquals(PaymentStatus.PENDING,payments.findByOrderId(id).orElseThrow().getStatus());
        coordinator.transferred(second,success(id)); assertEquals(PaymentStatus.SUCCEEDED,payments.findByOrderId(id).orElseThrow().getStatus());
    }
    @Test void paidCancellationRefundOutageRemainsDurableUntilRecovery() {
        Long id=order(); coordinator.transferred(claim(id),success(id));
        coordinator.cancel(id,users.findByUsername("customer").orElseThrow().getId());
        when(bank.transfer(any(),eq("refund"))).thenThrow(new ResourceAccessException("Refund offline")); worker().processOne(id);
        assertEquals(Phase.REFUND,tasks.findById(id).orElseThrow().getPhase()); assertEquals(PaymentStatus.SUCCEEDED,payments.findByOrderId(id).orElseThrow().getStatus());
        when(bank.transfer(any(),eq("refund"))).thenReturn(success(id)); due(id); worker().processOne(id);
        assertEquals(OrderStatus.REFUNDED,orders.findById(id).orElseThrow().getStatus()); verifyNoInteractions(delivery);
    }
}
