package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;

/** At-least-once delivery, idempotent consumer: the same order published three times is charged once. */
@SpringBootTest(properties = "lab.payment.time=0ms")
@Import({MySqlContainerConfig.class, RabbitMqContainerConfig.class})
@ExtendWith(OutputCaptureExtension.class)
class DuplicateEventsTest {

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private PaymentRepository payments;

    @Test
    void chargesADuplicatedOrderOnce(CapturedOutput output) {
        var event = new OrderCreated(UUID.randomUUID(), 201, "ana", new BigDecimal("10.00"));

        rabbit.convertAndSend("orders", "order.created", event); // the original
        rabbit.convertAndSend("orders", "order.created", event); // a redelivery: same event id
        rabbit.convertAndSend( // the producer published it again: new event id, same order
                "orders", "order.created", new OrderCreated(UUID.randomUUID(), 201, "ana", new BigDecimal("10.00")));

        await().atMost(Duration.ofSeconds(30))
                .until(() -> output.getOut().split("order 201 already charged", -1).length - 1 == 2);
        assertThat(payments.findByOrderId(201)).hasSize(1);
        assertThat(output).containsOnlyOnce("paid order 201");
    }
}
