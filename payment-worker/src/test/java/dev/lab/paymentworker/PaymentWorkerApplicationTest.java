package dev.lab.paymentworker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Starts the whole application context (MySQL from Testcontainers, without RabbitMQ) to catch wiring errors. */
@SpringBootTest(properties = "spring.rabbitmq.listener.simple.auto-startup=false")
@Import(MySqlContainerConfig.class)
class PaymentWorkerApplicationTest {

    @Test
    void contextLoads() {}
}
