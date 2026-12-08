package com.comp4348.common.events;

import java.util.List;

/**
 * Store -> DeliveryCo. Sent as the body of the REST "create delivery" call
 * (owner: Member B). Kept here so store-app and deliveryco-service agree on
 * the contract instead of each hand-rolling their own DTO.
 */
public record DeliveryRequestEvent(
        Long orderId,
        String customerAddress,
        List<WarehouseItems> warehouseItems
) {
    public record WarehouseItems(Long warehouseId, List<OrderLine> items) {
    }

    public record OrderLine(Long productId, int quantity) {
    }
}
