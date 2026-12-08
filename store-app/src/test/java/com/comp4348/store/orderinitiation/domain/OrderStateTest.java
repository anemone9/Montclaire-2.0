package com.comp4348.store.orderinitiation.domain;

import com.comp4348.store.auth.AppUser;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class OrderStateTest {
    private Order reserved() {
        Order order = new Order(new AppUser("customer", "hash", "customer@example.com"), BigDecimal.TEN);
        order.addItem(new Product("Widget", BigDecimal.TEN), new Warehouse("Sydney", "Broadway"), 1);
        order.markStockReserved();
        return order;
    }

    @Test void happyPathRequiresPaymentAndFinalisedStock() {
        Order order = reserved();
        assertThrows(IllegalStateException.class, () -> order.setStatus(OrderStatus.DISPATCHED));
        order.transitionTo(OrderStatus.PAYMENT_PENDING);
        order.transitionTo(OrderStatus.PAYMENT_CONFIRMED);
        order.transitionTo(OrderStatus.DISPATCHING);
        assertFalse(order.getStatus().canCustomerCancel());
        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.DISPATCHED));
        order.markStockFinalised();
        order.transitionTo(OrderStatus.DISPATCHED);
        order.transitionTo(OrderStatus.DELIVERED);
        assertFalse(order.transitionTo(OrderStatus.DELIVERED));
        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.CANCELLED));
    }

    @Test void cancelledOrdersCannotBeReopenedByLatePayment() {
        Order order = reserved();
        order.transitionTo(OrderStatus.PAYMENT_PENDING);
        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.CANCELLED));
        order.markStockReleased();
        order.transitionTo(OrderStatus.CANCELLED);
        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.PAYMENT_CONFIRMED));
        order.transitionTo(OrderStatus.REFUNDED);
        assertThrows(IllegalStateException.class, () -> order.transitionTo(OrderStatus.PAYMENT_PENDING));
    }

    @Test void deliveryFailureCanBeCompensatedAfterDispatch() {
        Order order = reserved();
        order.transitionTo(OrderStatus.PAYMENT_PENDING);
        order.transitionTo(OrderStatus.PAYMENT_CONFIRMED);
        order.transitionTo(OrderStatus.DISPATCHING);
        order.markStockFinalised();
        order.transitionTo(OrderStatus.DISPATCHED);
        assertFalse(order.getStatus().canCustomerCancel());
        order.markStockRestored();
        order.transitionTo(OrderStatus.CANCELLED);
        assertEquals(StockStatus.RESTORED, order.getStockStatus());
    }

    @Test void allocationsCannotChangeAfterReservation() {
        Order order = reserved();
        assertThrows(UnsupportedOperationException.class, () -> order.getItems().clear());
        assertThrows(IllegalStateException.class, () -> order.addItem(new Product("Other", BigDecimal.ONE), new Warehouse("Other", "Road"), 1));
    }
}
