package com.comp4348.store.postdispatch;

import com.comp4348.common.events.DeliveryStatusEvent;
import com.comp4348.store.PostgresTestConfiguration;
import com.comp4348.store.orderinitiation.domain.OrderStatus;
import com.comp4348.store.auth.UserRepository;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.orderinitiation.repository.ProductRepository;
import com.comp4348.store.orderinitiation.repository.WarehouseRepository;
import com.comp4348.store.orderinitiation.repository.WarehouseStockRepository;
import com.comp4348.store.orderinitiation.service.OrderPlacementService;
import com.comp4348.store.orderinitiation.domain.WarehouseStock;
import com.comp4348.store.postdispatch.domain.DeliveryStatus;
import com.comp4348.store.postdispatch.listener.DeliveryStatusListener;
import com.comp4348.store.postdispatch.repository.DeliveryRepository;
import com.comp4348.store.postdispatch.repository.ProcessedDeliveryMessageRepository;
import com.comp4348.store.paymentdispatch.client.BankClient;
import com.comp4348.store.paymentdispatch.client.DeliveryCoClient;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask.Phase;
import com.comp4348.store.paymentdispatch.repository.EmailOutboxRepository;
import com.comp4348.store.paymentdispatch.repository.PaymentRepository;
import com.comp4348.store.paymentdispatch.repository.ProcessingTaskRepository;
import com.comp4348.store.paymentdispatch.service.DispatchService;
import com.comp4348.store.paymentdispatch.service.TaskCoordinator;
import com.comp4348.common.events.PaymentResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.junit.jupiter.api.*;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Owner: Member C. Covers normal delivery progression, duplicate-message
 * dedup, lost-package cancellation/refund, and the transactional
 * rollback/redelivery guarantee added to DeliveryStatusListener.
 */
@SpringBootTest(properties = {"store.processing.enabled=false", "store.processing.dispatch-delay-seconds=0",
        "store.delivery-tracking.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false", "spring.rabbitmq.dynamic=false"})
@Import(PostgresTestConfiguration.class)
class DeliveryStatusListenerIntegrationTest {
    @Autowired DeliveryStatusListener listener;
    @Autowired DeliveryRepository deliveries;
    @Autowired ProcessedDeliveryMessageRepository processedMessages;
    @Autowired EmailOutboxRepository outbox;
    @Autowired ProcessingTaskRepository tasks;
    @Autowired PaymentRepository payments;
    @Autowired OrderRepository orders;
    @Autowired OrderPlacementService placement;
    @Autowired WarehouseStockRepository stocks;
    @Autowired ProductRepository products;
    @Autowired WarehouseRepository warehouses;
    @Autowired UserRepository users;
    @Autowired TaskCoordinator coordinator;
    @Autowired DispatchService dispatch;
    @MockBean BankClient bank;
    @MockBean DeliveryCoClient delivery;

    @BeforeEach
    void clear() {
        processedMessages.deleteAll();
        outbox.deleteAll();
        tasks.deleteAll();
        deliveries.deleteAll();
        payments.deleteAll();
        orders.deleteAll();
        stocks.deleteAll();
        var product = products.findAll().stream().findFirst().orElseThrow();
        for (var warehouse : warehouses.findAll()) stocks.save(new WarehouseStock(warehouse, product, 10));
    }

    // Drives a real order through payment + dispatch (same sequence as
    // PaymentDispatchIntegrationTest) so it's in a realistic DISPATCHED
    // state before any delivery-status event is exercised.
    Long dispatchedOrder() {
        var customer = users.findByUsername("customer").orElseThrow();
        var product = products.findAll().stream().findFirst().orElseThrow();
        Long id = placement.placeOrder(customer, new OrderPlacementService.PlaceOrderRequest(product.getId(), 1, "Sydney")).getId();
        coordinator.discover();
        var payment = coordinator.claim(id);
        coordinator.transferred(payment, new PaymentResponse(id, true, "ref-" + id, null));
        var dispatchClaim = coordinator.claim(id);
        dispatch.process(dispatchClaim);
        assertEquals(OrderStatus.DISPATCHED, orders.findById(id).orElseThrow().getStatus());
        return id;
    }

    DeliveryStatusEvent event(Long orderId, DeliveryStatusEvent.Stage stage, boolean lost) {
        return new DeliveryStatusEvent(UUID.randomUUID(), orderId, stage, lost, Instant.now());
    }

    @Test
    void normalProgressionUpdatesDeliveryAndOrderAndQueuesOneNotificationPerStage() {
        Long id = dispatchedOrder();
        for (var stage : DeliveryStatusEvent.Stage.values()) {
            listener.onDeliveryStatusEvent(event(id, stage, false));
        }
        assertEquals(DeliveryStatus.DELIVERED, deliveries.findByOrderId(id).orElseThrow().getStatus());
        assertEquals(OrderStatus.DELIVERED, orders.findById(id).orElseThrow().getStatus());
        assertEquals(4, processedMessages.count());
        assertEquals(4, outbox.count());
    }

    @Test
    void duplicateEventIsSkippedAndDoesNotQueueASecondNotification() {
        Long id = dispatchedOrder();
        var picked = event(id, DeliveryStatusEvent.Stage.PICKED_UP, false);
        listener.onDeliveryStatusEvent(picked);
        listener.onDeliveryStatusEvent(picked); // simulated redelivery, same messageId
        assertEquals(1, processedMessages.count());
        assertEquals(1, outbox.count());
        assertEquals(DeliveryStatus.PICKED_UP, deliveries.findByOrderId(id).orElseThrow().getStatus());
    }

    @Test
    void lostPackageCancelsOrderAndEnqueuesRefundWithoutRestoringStock() {
        int before = stocks.findAll().stream().mapToInt(WarehouseStock::getQuantityOnHand).sum();
        Long id = dispatchedOrder(); // finalise() already deducted 1 unit from quantityOnHand
        listener.onDeliveryStatusEvent(event(id, DeliveryStatusEvent.Stage.IN_TRANSIT, true));
        assertEquals(DeliveryStatus.LOST, deliveries.findByOrderId(id).orElseThrow().getStatus());
        assertEquals(OrderStatus.CANCELLED, orders.findById(id).orElseThrow().getStatus());
        assertEquals(Phase.REFUND, tasks.findById(id).orElseThrow().getPhase());
        // The physical unit is gone -- cancelAfterFailure(id, false) must
        // NOT add it back to quantityOnHand (that's exactly the "phantom
        // stock" bug reported in review: a lost unit still sellable again).
        assertEquals(before - 1, stocks.findAll().stream().mapToInt(WarehouseStock::getQuantityOnHand).sum());
        // Two distinct notifications land in the outbox: TaskCoordinator's
        // own generic "order:<id>:cancelled" (fired by enqueueRefund() for
        // every cancellation, not specific to C) plus this listener's own
        // "order:<id>:lost" with the lost-in-transit explanation.
        assertEquals(2, outbox.count());
        assertTrue(outbox.existsById("order:" + id + ":cancelled"));
        assertTrue(outbox.existsById("order:" + id + ":lost"));
    }

    @Test
    void failedProcessingRollsBackDedupeRecordSoRedeliveryIsNotSilentlySkipped() {
        Long id = dispatchedOrder();
        for (var stage : DeliveryStatusEvent.Stage.values()) {
            listener.onDeliveryStatusEvent(event(id, stage, false));
        }
        assertEquals(OrderStatus.DELIVERED, orders.findById(id).orElseThrow().getStatus());

        // A "lost" event for an already-DELIVERED order hits
        // OrderWorkflowService.cancelAfterFailure()'s "Delivered orders are
        // terminal" guard -- a genuine mid-processing failure, not a mock.
        var lostEvent = event(id, DeliveryStatusEvent.Stage.IN_TRANSIT, true);
        assertThrows(IllegalStateException.class, () -> listener.onDeliveryStatusEvent(lostEvent));

        // Before the fix, the dedupe row was saved first and committed on
        // its own, so this failure would have left the event permanently
        // marked "processed" with nothing actually done. @Transactional now
        // rolls back everything together, so the dedupe row must NOT exist
        // and the delivery/order state must be untouched.
        assertFalse(processedMessages.existsById(lostEvent.messageId()));
        assertEquals(DeliveryStatus.DELIVERED, deliveries.findByOrderId(id).orElseThrow().getStatus());
        assertEquals(OrderStatus.DELIVERED, orders.findById(id).orElseThrow().getStatus());

        // Simulated RabbitMQ redelivery of the exact same event: since
        // nothing was recorded as processed, the listener genuinely
        // retries instead of silently returning on a stale dedupe hit --
        // it correctly fails again for the same legitimate business reason.
        assertThrows(IllegalStateException.class, () -> listener.onDeliveryStatusEvent(lostEvent));
        assertFalse(processedMessages.existsById(lostEvent.messageId()));
    }
}
