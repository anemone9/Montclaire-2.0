package com.comp4348.store.orderinitiation.domain;

/** Shared workflow contract. Customer cancellation and failure compensation are distinct. */
public enum OrderStatus {
    PLACED,
    STOCK_RESERVED,
    PAYMENT_PENDING,
    PAYMENT_FAILED,
    PAYMENT_CONFIRMED,
    DISPATCHING,
    DISPATCHED,
    DELIVERED,
    CANCELLED,
    REFUNDED;

    public boolean canTransitionTo(OrderStatus next) {
        if (next == null) return false;
        if (this == next) return true;
        return switch (this) {
            case PLACED -> next == STOCK_RESERVED || next == CANCELLED;
            case STOCK_RESERVED -> next == PAYMENT_PENDING || next == CANCELLED;
            case PAYMENT_PENDING -> next == PAYMENT_CONFIRMED || next == PAYMENT_FAILED || next == CANCELLED;
            case PAYMENT_FAILED -> next == CANCELLED;
            case PAYMENT_CONFIRMED -> next == DISPATCHING || next == CANCELLED;
            case DISPATCHING -> next == DISPATCHED || next == CANCELLED;
            case DISPATCHED -> next == DELIVERED || next == CANCELLED;
            case CANCELLED -> next == REFUNDED;
            case DELIVERED, REFUNDED -> false;
        };
    }

    public boolean canCustomerCancel() {
        return this == PLACED || this == STOCK_RESERVED || this == PAYMENT_PENDING
                || this == PAYMENT_CONFIRMED || this == PAYMENT_FAILED;
    }
}
