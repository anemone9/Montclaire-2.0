package com.comp4348.store;

import org.springframework.boot.SpringApplication;
import java.util.Map;

/** IDEA/Maven launcher for A's API using a disposable local PostgreSQL, without Docker/RabbitMQ. */
public class MemberADevelopmentApplication {
    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(StoreApplication.class, PostgresTestConfiguration.class);
        app.setDefaultProperties(Map.of(
                "store.processing.enabled", "false", "spring.rabbitmq.listener.simple.auto-startup", "false",
                "spring.rabbitmq.dynamic", "false",
                "server.address", "127.0.0.1"));
        app.addInitializers(context -> context.getEnvironment().getPropertySources().addFirst(
                new org.springframework.core.env.MapPropertySource("member-a-isolation", Map.of("store.processing.enabled", "false"))));
        app.run(args);
    }
}
