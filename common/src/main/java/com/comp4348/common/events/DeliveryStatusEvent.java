package com.comp4348.common.events;

import java.time.Instant;
import java.util.UUID;

/**
 * DeliveryCo -> Store, published to the topic exchange with routing key
 * "delivery.status.<stage>" (owner: Member C).
 *
 * messageId exists specifically so the consumer can implement idempotent
 * handling (dedupe on messageId) -- this is the suggested "duplicate
 * message" failure scenario from the group's task-allocation discussion.
 */
public record DeliveryStatusEvent(
        UUID messageId,
        Long orderId,
        Stage stage,
        boolean lost,
        Instant occurredAt
) {
    public enum Stage {
        REQUEST_RECEIVED, PICKED_UP, IN_TRANSIT, DELIVERED
    }
}
