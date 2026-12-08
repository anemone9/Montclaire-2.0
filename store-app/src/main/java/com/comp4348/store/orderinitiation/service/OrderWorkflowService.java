package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.common.exception.ResourceNotFoundException;
import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.orderinitiation.repository.WarehouseStockRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * Shared A/B/C entry point. Lock order first, then stock rows in primary-key order.
 * External calls belong outside these short database transactions. See docs/member-a-contract.md.
 */
@Service
@Transactional
public class OrderWorkflowService {
    private static final Logger log = LoggerFactory.getLogger(OrderWorkflowService.class);
    private final OrderRepository orders;
    private final WarehouseStockRepository stocks;

    public OrderWorkflowService(OrderRepository orders, WarehouseStockRepository stocks) {
        this.orders = orders;
        this.stocks = stocks;
    }

    /** False means another worker already started this payment; do not charge again blindly. */
    public boolean startPayment(Long orderId) {
        Order order = locked(orderId);
        if (order.getStatus() == OrderStatus.PAYMENT_PENDING) return false;
        return transition(order, OrderStatus.PAYMENT_PENDING);
    }

    public boolean confirmPayment(Long orderId) {
        Order order = locked(orderId);
        if (List.of(OrderStatus.PAYMENT_CONFIRMED, OrderStatus.DISPATCHING,
                OrderStatus.DISPATCHED, OrderStatus.DELIVERED).contains(order.getStatus())) return false;
        // A late success after cancellation must be reconciled/refunded by B/C, never reopen the order.
        return transition(order, OrderStatus.PAYMENT_CONFIRMED);
    }

    public boolean rejectPayment(Long orderId) {
        Order order = locked(orderId);
        if (isCancelled(order)) return false;
        transition(order, OrderStatus.PAYMENT_FAILED);
        return compensate(order, true);
    }

    /** Claim immediately before sending, not when merely queueing a future delivery request. */
    public boolean beginDispatch(Long orderId) {
        Order order = locked(orderId);
        if (List.of(OrderStatus.DISPATCHING, OrderStatus.DISPATCHED, OrderStatus.DELIVERED).contains(order.getStatus())) return false;
        return transition(order, OrderStatus.DISPATCHING);
    }

    /** Call only after DeliveryCo acceptance/pickup arrangement has been confirmed. */
    public boolean confirmDispatch(Long orderId) {
        Order order = locked(orderId);
        if (order.getStatus() == OrderStatus.DISPATCHED || order.getStatus() == OrderStatus.DELIVERED) return false;
        if (order.getStatus() != OrderStatus.DISPATCHING || order.getStockStatus() != StockStatus.RESERVED) {
            throw new IllegalStateException("Only a reserved order being dispatched can be finalised");
        }
        updateStock(order, true);
        order.markStockFinalised();
        return transition(order, OrderStatus.DISPATCHED);
    }

    /** C calls this before issuing any refund/notification; the supplied customer must be authenticated. */
    public boolean cancelByCustomer(Long orderId, Long customerId) {
        Order order = locked(orderId);
        if (!order.getCustomer().getId().equals(customerId)) throw new ResourceNotFoundException("Order not found");
        if (isCancelled(order)) return false;
        if (!order.getStatus().canCustomerCancel()) {
            throw new IllegalStateException("The order can no longer be cancelled by the customer");
        }
        return compensate(order, true);
    }

    /** Internal B/C operation for a definitive failure whose stock is still recoverable (e.g. DeliveryCo rejected the dispatch request before accepting it -- nothing physically left the warehouse). */
    public boolean cancelAfterFailure(Long orderId) {
        return cancelAfterFailure(orderId, true);
    }

    /**
     * @param stockRecoverable false for a package lost/unrecoverable after
     * dispatch (C's DeliveryStatusListener) -- already-finalised stock must
     * NOT be added back to quantityOnHand, since the physical unit is gone,
     * not sitting back in the warehouse. true for any other definitive
     * failure where the goods are known to still be available.
     */
    public boolean cancelAfterFailure(Long orderId, boolean stockRecoverable) {
        Order order = locked(orderId);
        if (isCancelled(order)) return false;
        if (order.getStatus() == OrderStatus.DELIVERED) throw new IllegalStateException("Delivered orders are terminal");
        return compensate(order, stockRecoverable);
    }

    public boolean confirmDelivery(Long orderId) {
        return transition(locked(orderId), OrderStatus.DELIVERED);
    }

    /** C calls only after the Bank has confirmed a refund of an actual captured payment. */
    public boolean confirmRefund(Long orderId) {
        return transition(locked(orderId), OrderStatus.REFUNDED);
    }

    private boolean compensate(Order order, boolean stockRecoverable) {
        StockStatus before = order.getStockStatus();
        if (before == StockStatus.RESERVED) {
            updateStock(order, false);
            order.markStockReleased();
        } else if (before == StockStatus.FINALISED) {
            // stockRecoverable=false means the goods are gone for good (a
            // lost-in-transit package -- see cancelAfterFailure's overload)
            // rather than merely cancelled before anything physically
            // shipped, so skip adding the quantity back to quantityOnHand;
            // doing so unconditionally previously created phantom stock a
            // customer could still order for a unit that no longer exists.
            // markStockRestored() only clears the order's own compensation
            // guard either way; it's not itself a warehouse quantity change.
            if (stockRecoverable) updateStock(order, false);
            order.markStockRestored();
        }
        return transition(order, OrderStatus.CANCELLED);
    }

    private void updateStock(Order order, boolean finalise) {
        if (order.getItems().isEmpty()) throw new IllegalStateException("Order has no warehouse allocations");
        Long productId = order.getItems().get(0).getProduct().getId();
        List<WarehouseStock> lockedStocks = stocks.findByProductIdForUpdate(productId);
        for (OrderItem item : order.getItems()) {
            WarehouseStock stock = lockedStocks.stream()
                    .filter(s -> s.getWarehouse().getId().equals(item.getWarehouse().getId()))
                    .findFirst().orElseThrow(() -> new IllegalStateException("Allocated stock row is missing"));
            if (finalise) stock.finalise(item.getQuantity());
            else if (order.getStockStatus() == StockStatus.RESERVED) stock.release(item.getQuantity());
            else stock.restore(item.getQuantity());
        }
    }

    private Order locked(Long id) {
        return orders.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    private boolean isCancelled(Order order) {
        return order.getStatus() == OrderStatus.CANCELLED || order.getStatus() == OrderStatus.REFUNDED;
    }

    private boolean transition(Order order, OrderStatus next) {
        OrderStatus previous = order.getStatus();
        boolean changed = order.transitionTo(next);
        if (changed) log.info("Order {} {} -> {}, stock={}", order.getId(), previous, next, order.getStockStatus());
        return changed;
    }
}
