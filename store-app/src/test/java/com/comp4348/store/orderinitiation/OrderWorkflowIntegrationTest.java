package com.comp4348.store.orderinitiation;

import com.comp4348.store.PostgresTestConfiguration;
import com.comp4348.store.auth.*;
import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.orderinitiation.repository.*;
import com.comp4348.store.orderinitiation.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.support.TransactionTemplate;
import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"store.processing.enabled=false", "spring.rabbitmq.listener.simple.auto-startup=false", "spring.rabbitmq.dynamic=false"})
@Import(PostgresTestConfiguration.class)
class OrderWorkflowIntegrationTest {
    @Autowired OrderPlacementService placement;
    @Autowired OrderWorkflowService workflow;
    @Autowired OrderRepository orders;
    @Autowired WarehouseStockRepository stocks;
    @Autowired WarehouseRepository warehouses;
    @Autowired ProductRepository products;
    @Autowired UserRepository users;
    @Autowired TransactionTemplate transaction;
    AppUser customer;
    Product product;

    @BeforeEach void seed() {
        transaction.executeWithoutResult(status -> {
            orders.deleteAll();
            stocks.deleteAll();
            warehouses.deleteAll();
            products.deleteAll();
            product = products.save(new Product("Gadget", new BigDecimal("49.99")));
            Warehouse first = warehouses.save(new Warehouse("Sydney", "Broadway"));
            Warehouse second = warehouses.save(new Warehouse("Melbourne", "Collins Street"));
            stocks.save(new WarehouseStock(first, product, 10));
            stocks.save(new WarehouseStock(second, product, 10));
            customer = users.findByUsername("customer").orElseThrow();
        });
    }

    Order place(int quantity) {
        return placement.placeOrder(customer, new OrderPlacementService.PlaceOrderRequest(product.getId(), quantity, "1 Test Street, Sydney"));
    }

    int available() { return stocks.findByProductId(product.getId()).stream().mapToInt(WarehouseStock::availableToReserve).sum(); }
    int reserved() { return stocks.findByProductId(product.getId()).stream().mapToInt(WarehouseStock::getQuantityReserved).sum(); }
    int onHand() { return stocks.findByProductId(product.getId()).stream().mapToInt(WarehouseStock::getQuantityOnHand).sum(); }

    @Test void singleWarehouseIsPreferredWhenItCanFulfilTheOrder() {
        Order order = place(5);
        assertEquals(1, order.getItems().size());
        assertEquals(5, reserved());
        assertEquals(20, onHand());
    }

    @Test void multiWarehouseOrderIsSavedWithCheckoutSnapshotAndDurableHandoff() {
        Order order = place(15);
        assertEquals(2, order.getItems().size());
        assertEquals(15, order.getItems().stream().mapToInt(OrderItem::getQuantity).sum());
        assertEquals(new BigDecimal("749.85"), order.getTotalAmount());
        assertEquals("customer-1", order.getCustomerBankAccountId());
        assertEquals("1 Test Street, Sydney", order.getDeliveryAddress());
        assertEquals(StockStatus.RESERVED, order.getStockStatus());
        assertEquals(15, reserved());
        assertEquals(5, available());
        assertEquals(1, orders.findByStatusOrderByIdAsc(OrderStatus.STOCK_RESERVED, PageRequest.of(0, 20)).getTotalElements());
    }

    @Test void insufficientStockAndInvalidInputLeaveNoPartialReservation() {
        assertThrows(IllegalStateException.class, () -> place(21));
        assertThrows(IllegalArgumentException.class, () -> place(0));
        assertThrows(IllegalArgumentException.class, () -> placement.placeOrder(customer,
                new OrderPlacementService.PlaceOrderRequest(product.getId(), 1, " ")));
        assertEquals(0, reserved());
        assertEquals(0, orders.count());
    }

    @Test void enclosingTransactionRollbackRevertsOrderAndAllReservations() {
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            place(15);
            throw new IllegalStateException("Simulated failure after persistence");
        }));
        assertEquals(0, reserved());
        assertEquals(0, orders.count());
    }

    @Test void concurrentOrdersCannotOversell() throws Exception {
        System.out.println("TEST: 2 threads race to reserve 15 units each from a 20-unit pool -- only 1 may win, oversell must be impossible.");
        List<Boolean> results = race(() -> { place(15); return true; }, () -> { place(15); return true; });
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(1, orders.count());
        assertEquals(15, reserved());
        assertEquals(5, available());
        System.out.println("RACE EVIDENCE concurrentOrdersCannotOversell: winners=" + results
                + " ordersCreated=" + orders.count() + " reserved=" + reserved() + " available=" + available());
    }

    @Test void concurrentRepeatedCancellationReleasesExactlyOnce() throws Exception {
        System.out.println("TEST: 2 threads race to cancel the SAME order at once -- stock must be released exactly once, not twice.");
        Long id = place(15).getId();
        List<Boolean> results = race(() -> workflow.cancelByCustomer(id, customer.getId()),
                () -> workflow.cancelByCustomer(id, customer.getId()));
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        assertEquals(20, onHand());
        assertEquals(0, reserved());
        assertEquals(StockStatus.RELEASED, orders.findById(id).orElseThrow().getStockStatus());
        assertFalse(workflow.cancelAfterFailure(id));
        System.out.println("RACE EVIDENCE concurrentRepeatedCancellationReleasesExactlyOnce: winners=" + results
                + " onHand=" + onHand() + " reserved=" + reserved());
    }

    @Test void dispatchFinalisationAndFailureRestorationAreIdempotent() {
        Long id = paidOrder();
        assertTrue(workflow.beginDispatch(id));
        assertFalse(workflow.beginDispatch(id));
        assertThrows(IllegalStateException.class, () -> workflow.cancelByCustomer(id, customer.getId()));
        assertTrue(workflow.confirmDispatch(id));
        assertFalse(workflow.confirmDispatch(id));
        assertEquals(5, onHand());
        assertEquals(0, reserved());
        assertTrue(workflow.cancelAfterFailure(id));
        assertFalse(workflow.cancelAfterFailure(id));
        assertEquals(20, onHand());
        assertEquals(StockStatus.RESTORED, orders.findById(id).orElseThrow().getStockStatus());
        assertTrue(workflow.confirmRefund(id));
        assertFalse(workflow.confirmRefund(id));
    }

    @Test void cancellationAndDispatchClaimCannotBothWin() throws Exception {
        System.out.println("TEST: 1 thread cancels, 1 thread dispatches the SAME order at once -- exactly one claim may win.");
        Long id = paidOrder();
        List<Boolean> results = race(() -> workflow.cancelByCustomer(id, customer.getId()), () -> workflow.beginDispatch(id));
        assertEquals(1, results.stream().filter(Boolean::booleanValue).count());
        Order order = orders.findById(id).orElseThrow();
        assertTrue(order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.DISPATCHING);
        assertEquals(order.getStatus() == OrderStatus.CANCELLED ? 0 : 15, reserved());
        System.out.println("RACE EVIDENCE cancellationAndDispatchClaimCannotBothWin: winners=" + results
                + " finalStatus=" + order.getStatus() + " reserved=" + reserved());
    }

    @Test void rejectedPaymentReleasesStockAndLateSuccessCannotReopenCancellation() {
        Long id = place(15).getId();
        assertTrue(workflow.startPayment(id));
        assertFalse(workflow.startPayment(id));
        assertTrue(workflow.rejectPayment(id));
        assertFalse(workflow.rejectPayment(id));
        assertEquals(0, reserved());
        assertEquals(OrderStatus.CANCELLED, orders.findById(id).orElseThrow().getStatus());
        assertThrows(IllegalStateException.class, () -> workflow.confirmPayment(id));
    }

    @Test void wrongCustomerCannotCancelAndDeliveredOrdersAreTerminal() {
        Long id = paidOrder();
        assertThrows(com.comp4348.store.common.exception.ResourceNotFoundException.class,
                () -> workflow.cancelByCustomer(id, -1L));
        workflow.beginDispatch(id);
        workflow.confirmDispatch(id);
        assertTrue(workflow.confirmDelivery(id));
        assertFalse(workflow.confirmDelivery(id));
        assertThrows(IllegalStateException.class, () -> workflow.cancelAfterFailure(id));
        assertEquals(5, onHand());
    }

    Long paidOrder() {
        Long id = place(15).getId();
        workflow.startPayment(id);
        workflow.confirmPayment(id);
        return id;
    }

    private List<Boolean> race(BooleanSupplier first, BooleanSupplier second) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        long[] startedAt = new long[2];
        long[] finishedAt = new long[2];
        try {
            java.util.function.BiFunction<BooleanSupplier, Integer, Callable<Boolean>> task = (action, slot) -> () -> {
                ready.countDown();
                if (!start.await(10, TimeUnit.SECONDS)) throw new AssertionError("Timed out waiting for concurrent test");
                startedAt[slot] = System.nanoTime();
                try { return action.getAsBoolean(); }
                catch (IllegalStateException expectedConflict) { return false; }
                finally { finishedAt[slot] = System.nanoTime(); }
            };
            Future<Boolean> a = pool.submit(task.apply(first, 0));
            Future<Boolean> b = pool.submit(task.apply(second, 1));
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<Boolean> results = List.of(a.get(20, TimeUnit.SECONDS), b.get(20, TimeUnit.SECONDS));
            System.out.printf("RACE TIMING: gap between the two threads' starts=%.3fms (both released from the same CountDownLatch) -- threadA took %.3fms, threadB took %.3fms -- results=%s%n",
                    Math.abs(startedAt[1] - startedAt[0]) / 1_000_000.0,
                    (finishedAt[0] - startedAt[0]) / 1_000_000.0,
                    (finishedAt[1] - startedAt[1]) / 1_000_000.0,
                    results);
            return results;
        } finally {
            start.countDown();
            pool.shutdownNow();
        }
    }
}
