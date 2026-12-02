package dev.lab.notificationworker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** Starts the whole application context (without connecting to RabbitMQ) to catch wiring errors. */
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
class NotificationWorkerApplicationTest {

    @Test
    void contextLoads() {}
}
