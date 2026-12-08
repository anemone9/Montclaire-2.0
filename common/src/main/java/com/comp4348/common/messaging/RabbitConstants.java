package com.comp4348.common.messaging;

/**
 * Single source of truth for exchange/queue/routing-key names so store-app,
 * bank-service, deliveryco-service and emailservice all agree on the wiring.
 * Adjust freely, but keep every module in sync when you do.
 */
public final class RabbitConstants {

    private RabbitConstants() {
    }

    // Topic exchange all order-workflow events go through.
    public static final String STORE_EVENTS_EXCHANGE = "store.events.exchange";

    // --- Payment & Dispatch (owner: Member B) ---
    // B uses a persistent database task queue in front of REST, not these reserved broker routes.
    // Payment/dispatch survive broker outages through processing_task plus persisted order status.
    public static final String PAYMENT_REQUEST_QUEUE = "payment.request.queue";
    public static final String PAYMENT_REQUEST_ROUTING_KEY = "payment.request";

    public static final String DELIVERY_REQUEST_QUEUE = "delivery.request.queue";
    public static final String DELIVERY_REQUEST_ROUTING_KEY = "delivery.request";

    // --- Post-Dispatch (owner: Member C) ---
    // DeliveryCo -> Store status updates (request received, picked up, in
    // transit, delivered). This is also the natural place to implement the
    // "duplicate message -> idempotent handling" failure scenario.
    public static final String DELIVERY_STATUS_QUEUE = "delivery.status.queue";
    public static final String DELIVERY_STATUS_ROUTING_KEY = "delivery.status.*";

    public static final String EMAIL_NOTIFICATION_QUEUE = "email.notification.queue";
    public static final String EMAIL_NOTIFICATION_ROUTING_KEY = "email.notification";
}
