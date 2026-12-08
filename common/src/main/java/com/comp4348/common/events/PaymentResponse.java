package com.comp4348.common.events;

public record PaymentResponse(
        Long orderId,
        boolean success,
        String reference,
        String failureReason
) {
}
