package com.comp4348.common.events;

import java.math.BigDecimal;

/**
 * Store -> Bank REST request. Account fields describe source and target;
 * refunds reverse them. Store persists work in processing_task and retries
 * with a stable Idempotency-Key header (separate payment/refund keys).
 */
public record PaymentRequest(
        Long orderId,
        String customerAccountId,
        String storeAccountId,
        BigDecimal amount
) {
}
