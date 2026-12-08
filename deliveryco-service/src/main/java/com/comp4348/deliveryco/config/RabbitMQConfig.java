package com.comp4348.deliveryco.config;

import com.comp4348.common.messaging.RabbitConstants;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
public class RabbitMQConfig {

    // Declaring the same exchange name/type as store-app is idempotent --
    // whichever service starts first creates it, the other just confirms it.
    @Bean
    public TopicExchange storeEventsExchange() {
        return new TopicExchange(RabbitConstants.STORE_EVENTS_EXCHANGE);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    // Used to schedule each delivery's delayed stage progression.
    @Bean
    public ThreadPoolTaskScheduler taskScheduler() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(4);
        scheduler.setThreadNamePrefix("delivery-sim-");
        scheduler.initialize();
        return scheduler;
    }
}
