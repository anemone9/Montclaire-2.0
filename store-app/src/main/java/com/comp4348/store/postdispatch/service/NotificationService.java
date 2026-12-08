package com.comp4348.store.postdispatch.service;

import com.comp4348.store.paymentdispatch.domain.EmailOutbox;
import com.comp4348.store.paymentdispatch.repository.EmailOutboxRepository;
import org.springframework.stereotype.Service;

// Owner: Member C
@Service
public class NotificationService {

    private final EmailOutboxRepository emailOutbox;

    public NotificationService(EmailOutboxRepository emailOutbox) {
        this.emailOutbox = emailOutbox;
    }

    // Reuses B's confirmed email outbox instead of publishing directly: this
    // just writes an unpublished row, in the same DB transaction as whatever
    // triggered it (see DeliveryStatusListener). EmailOutboxPublisher
    // (paymentdispatch) already polls for unpublished rows and only marks one
    // published once RabbitMQ has acked and routed it -- same durable,
    // confirmed delivery every payment/dispatch email already gets, instead
    // of the previous fire-and-forget publish with no confirmation.
    // `event` must be unique per order (e.g. "lost", "delivery-picked_up")
    // -- it becomes EmailOutbox's eventKey, so calling this twice for the
    // same event safely overwrites the same row instead of double-queuing.
    public void notify(Long orderId, String event, String toEmail, String subject, String body) {
        emailOutbox.save(new EmailOutbox(orderId, event, toEmail, subject, body));
    }
}
