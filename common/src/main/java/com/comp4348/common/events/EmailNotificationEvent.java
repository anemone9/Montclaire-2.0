package com.comp4348.common.events;

/**
 * Store -> EmailService, published by whichever workflow stage needs to
 * notify the customer (order placed/cancelled owned by A, pickup/transit/
 * delivered owned by C, refund status owned by C). EmailService only logs
 * that a message "was sent" per the assignment's Assumptions section.
 */
public record EmailNotificationEvent(
        String toEmail,
        String subject,
        String body
) {
}
