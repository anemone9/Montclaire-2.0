package com.comp4348.store.orderinitiation.dto;

import com.comp4348.store.orderinitiation.domain.*;
import com.comp4348.store.postdispatch.domain.DeliveryStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Deliberately excludes user entities, password hashes and bank identifiers. */
public record OrderResponse(Long id, OrderStatus status, StockStatus stockStatus, BigDecimal totalAmount,
                            String deliveryAddress, Instant createdAt, List<AllocationResponse> allocations,
                            DeliveryStatus deliveryStatus) {
    public record AllocationResponse(Long productId, String productName, Long warehouseId, int quantity) { }

    public static OrderResponse from(Order order) {
        return from(order, null);
    }

    public static OrderResponse from(Order order, DeliveryStatus deliveryStatus) {
        return new OrderResponse(order.getId(), order.getStatus(), order.getStockStatus(), order.getTotalAmount(),
                order.getDeliveryAddress(), order.getCreatedAt(), order.getItems().stream()
                .map(item -> new AllocationResponse(item.getProduct().getId(), item.getProduct().getName(),
                        item.getWarehouse().getId(), item.getQuantity())).toList(), deliveryStatus);
    }
}
