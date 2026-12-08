package com.comp4348.store.config;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Declare queues even while C's listener is disabled; retry if RabbitMQ was down at startup. */
@Component
@ConditionalOnProperty(name="spring.rabbitmq.dynamic", havingValue="true", matchIfMissing=true)
public class MessagingTopologyInitializer {
    private static final Logger log = LoggerFactory.getLogger(MessagingTopologyInitializer.class);
    private final org.springframework.amqp.rabbit.core.RabbitAdmin admin;
    private volatile boolean initialized;
    public MessagingTopologyInitializer(AmqpAdmin admin) { this.admin=(org.springframework.amqp.rabbit.core.RabbitAdmin) admin; }
    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(fixedDelay=5000)
    public synchronized void initialize() {
        if (initialized) return;
        try { admin.initialize(); initialized=true; log.info("Delivery and email queues declared"); }
        catch (Exception ex) { log.warn("RabbitMQ topology not ready; retrying: {}", ex.toString()); }
    }
}
