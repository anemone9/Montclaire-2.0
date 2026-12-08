package com.comp4348.deliveryco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class DeliveryCoServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(DeliveryCoServiceApplication.class, args);
    }
}
