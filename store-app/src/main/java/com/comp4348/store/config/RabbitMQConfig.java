package com.comp4348.store.config;

import com.comp4348.common.messaging.RabbitConstants;
import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Wires up the topic exchange + the queues store-app listens on
 * (delivery.status.* from deliveryco-service). TODO(B/C): add queues here
 * as you build out payment resilience / email publishing.
 */
@Configuration
public class RabbitMQConfig {
    // Bean definition for RabbitMQ queue
    @Bean
    public TopicExchange storeEventsExchange() {
        return new TopicExchange(RabbitConstants.STORE_EVENTS_EXCHANGE);
    }
    @Bean
    public Queue deliveryStatusQueue() {
        return new Queue(RabbitConstants.DELIVERY_STATUS_QUEUE);
    }
    @Bean
    public Binding deliveryStatusBinding(@org.springframework.beans.factory.annotation.Qualifier("deliveryStatusQueue") Queue deliveryStatusQueue, TopicExchange storeEventsExchange) {
        return BindingBuilder.bind(deliveryStatusQueue)
                .to(storeEventsExchange)
                .with(RabbitConstants.DELIVERY_STATUS_ROUTING_KEY);
    }

    @Bean
    public Queue emailNotificationQueue() { return new Queue(RabbitConstants.EMAIL_NOTIFICATION_QUEUE,true); }
    @Bean
    public Binding emailNotificationBinding(@org.springframework.beans.factory.annotation.Qualifier("emailNotificationQueue") Queue queue,
                                            TopicExchange storeEventsExchange) {
        return BindingBuilder.bind(queue).to(storeEventsExchange).with(RabbitConstants.EMAIL_NOTIFICATION_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
