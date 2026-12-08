package com.comp4348.store.postdispatch.listener;

import com.comp4348.common.events.DeliveryStatusEvent;
import com.comp4348.store.postdispatch.domain.DeliveryStatus;
import com.comp4348.common.messaging.RabbitConstants;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.orderinitiation.service.OrderWorkflowService;
import com.comp4348.store.postdispatch.domain.Delivery;
import com.comp4348.store.postdispatch.domain.ProcessedDeliveryMessage;
import com.comp4348.store.postdispatch.repository.DeliveryRepository;
import com.comp4348.store.postdispatch.repository.ProcessedDeliveryMessageRepository;
import com.comp4348.store.postdispatch.service.NotificationService;
import com.comp4348.store.postdispatch.service.RefundService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;


/**
 * Consumes DeliveryStatusEvent published by deliveryco-service and:
 *  - updates the Delivery entity's status,
 *  - triggers customer email notifications for pickup/in-transit/delivered,
 *  - handles "lost" as a cancellation-like flow (restore stock, refund, notify).
 *
 * Duplicate messages (same messageId redelivered) are deduped against the
 * delivery_processed_message table, not an in-memory set -- this survives
 * restarts and works across multiple instances of store-app.
 */

@Component
public class DeliveryStatusListener {
    private final NotificationService notificationService;
    private final DeliveryRepository deliveryRepository;
    private final OrderRepository orderRepository;
    private final ProcessedDeliveryMessageRepository processedDeliveryMessageRepository;
    private final OrderWorkflowService orderWorkflowService;
    private final RefundService refundService;


    public DeliveryStatusListener(NotificationService notificationService, DeliveryRepository deliveryRepository,
                                   OrderRepository orderRepository, ProcessedDeliveryMessageRepository processedDeliveryMessageRepository,
                                   OrderWorkflowService orderWorkflowService, RefundService refundService) {
        this.notificationService = notificationService;
        this.deliveryRepository = deliveryRepository;
        this.orderRepository = orderRepository;
        this.processedDeliveryMessageRepository = processedDeliveryMessageRepository;
        this.orderWorkflowService = orderWorkflowService;
        this.refundService = refundService;
    }
    // RabbitListener is the subscriber that listens for message
    //autoStartup act as a switch, if there is store.delivery-tracking enabled in config, else default is false, meaning this listener will not receive message in default
//
    // @Transactional wraps the dedupe record together with every DB state
    // change this method makes (delivery status, order cancel/confirm) in
    // one commit. The dedupe row used to be saved FIRST, before any of
    // that -- so if cancelAfterFailure/confirmDelivery threw partway
    // through, the message was already marked processed, RabbitMQ's
    // redelivery would hit existsById()==true and skip it, and the order
    // was stuck half-updated forever with no way to retry. Saving dedupe
    // last means a failure anywhere rolls back the whole transaction,
    // including the dedupe row, so redelivery reprocesses everything from
    // scratch. Safe to redo: refund() goes through B's durable, idempotent
    // task queue (enqueueRefund() is a no-op if already refunded); a
    // retried notify() can at worst send one duplicate email, which is the
    // pre-existing fire-and-forget gap tracked separately.
    @RabbitListener(queues = RabbitConstants.DELIVERY_STATUS_QUEUE, autoStartup = "${store.delivery-tracking.enabled:false}")
    @Transactional
    public void onDeliveryStatusEvent(DeliveryStatusEvent deliveryStatusEvent) {
        if (processedDeliveryMessageRepository.existsById(deliveryStatusEvent.messageId())) {
            return;
        }

        Delivery delivery = deliveryRepository.findByOrderId(deliveryStatusEvent.orderId())
                .orElseGet(() -> new Delivery(orderRepository.findById(deliveryStatusEvent.orderId())
                        .orElseThrow(() -> new EntityNotFoundException("Order with id " + deliveryStatusEvent.orderId() + " not found"))
                ));

        if (deliveryStatusEvent.lost()) {
            delivery.setStatus(DeliveryStatus.LOST);
            deliveryRepository.save(delivery);
            // false: a lost-in-transit package's stock is gone, not
            // recoverable back into the warehouse (see
            // OrderWorkflowService.cancelAfterFailure's overload).
            orderWorkflowService.cancelAfterFailure(deliveryStatusEvent.orderId(), false);
            refundService.refund(delivery.getOrder());
            notificationService.notify(deliveryStatusEvent.orderId(), "lost",
                    delivery.getOrder().getCustomer().getEmail(),
                    "Your order was lost and refund will be executed shortly",
                    "We're sorry — your order was lost in transit and will be refunded shortly."
            );
            processedDeliveryMessageRepository.save(new ProcessedDeliveryMessage(deliveryStatusEvent.messageId(), deliveryStatusEvent.orderId()));
            return;
        }

        // Stage and DeliveryStatus are separate enums with matching names -- convert by name.
        delivery.setStatus(DeliveryStatus.valueOf(deliveryStatusEvent.stage().name()));
        deliveryRepository.save(delivery);

        if (deliveryStatusEvent.stage() == DeliveryStatusEvent.Stage.DELIVERED) {
            orderWorkflowService.confirmDelivery(deliveryStatusEvent.orderId());
        }

        String stageLabel = humanize(deliveryStatusEvent.stage());
        notificationService.notify(deliveryStatusEvent.orderId(), "delivery-" + deliveryStatusEvent.stage().name().toLowerCase(),
                delivery.getOrder().getCustomer().getEmail(),
                "Delivery update: " + stageLabel,
                "Order " + deliveryStatusEvent.orderId() + " status: " + stageLabel + "."
        );
        processedDeliveryMessageRepository.save(new ProcessedDeliveryMessage(deliveryStatusEvent.messageId(), deliveryStatusEvent.orderId()));
    }

    // REQUEST_RECEIVED -> "Request received" -- the raw enum constant read
    // fine as a Java identifier but not as text a customer sees in an
    // email subject/body. "is now in" + the raw name also glued together
    // with no space ("is now inREQUEST_RECEIVED") since the old code just
    // concatenated the enum's toString() directly.
    private static String humanize(DeliveryStatusEvent.Stage stage) {
        String lower = stage.name().replace('_', ' ').toLowerCase();
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }
}