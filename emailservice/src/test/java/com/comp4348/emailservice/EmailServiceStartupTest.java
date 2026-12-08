package com.comp4348.emailservice;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
@SpringBootTest(properties={"spring.rabbitmq.listener.simple.auto-startup=false","spring.rabbitmq.dynamic=false"})
class EmailServiceStartupTest {
    @Test void startsWithJsonMessageConverter() { }
}
