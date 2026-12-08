package com.comp4348.emailservice.config;

import com.comp4348.common.messaging.RabbitConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    @Bean
    public TopicExchange storeEventsExchange() {
        return new TopicExchange(RabbitConstants.STORE_EVENTS_EXCHANGE);
    }

    @Bean
    public Queue emailNotificationQueue() {
        return new Queue(RabbitConstants.EMAIL_NOTIFICATION_QUEUE, true);
    }

    @Bean
    public Binding emailNotificationBinding(Queue emailNotificationQueue, TopicExchange storeEventsExchange) {
        return BindingBuilder.bind(emailNotificationQueue)
                .to(storeEventsExchange)
                .with(RabbitConstants.EMAIL_NOTIFICATION_ROUTING_KEY);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}
