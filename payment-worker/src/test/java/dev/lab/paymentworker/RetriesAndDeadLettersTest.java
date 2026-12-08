package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;

/**
 * The whole path of a failing message, on a real broker with the lab's topology: retried through
 * payment.order-created.retry (2 s TTL), or parked in payment.order-created.dlq.
 */
@SpringBootTest(properties = "lab.payment.time=0ms")
@Import({MySqlContainerConfig.class, RabbitMqContainerConfig.class})
@ExtendWith(OutputCaptureExtension.class)
class RetriesAndDeadLettersTest {

    private static final Duration PATIENCE = Duration.ofSeconds(30);
    private static final String DLQ = FailureHandling.QUEUE + ".dlq";

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private PaymentRepository payments;

    /** Everything read from the DLQ so far (the broker is shared by the tests of this class). */
    private final List<Message> parked = new ArrayList<>();

    @Test
    void aTransientFailureIsRetriedAndTheOrderIsCharged(CapturedOutput output) {
        publish(101, "flaky-ana");

        await().atMost(PATIENCE).until(() -> !payments.findByOrderId(101).isEmpty());
        assertThat(output).contains("payment.order-created: attempt 1/3 failed, will retry");
        assertThat(payments.findByOrderId(101)).hasSize(1);
    }

    @Test
    void aMessageThatKeepsFailingIsParkedInTheDlqAfterTheLastAttempt(CapturedOutput output) {
        publish(102, "poison-bob");

        var message = awaitParked("\"orderId\":102");
        assertThat(message.getMessageProperties().<String>getHeader("x-exception-message"))
                .contains("timed out for order 102");
        assertThat(output)
                .contains("attempt 1/3 failed, will retry")
                .contains("attempt 2/3 failed, will retry")
                .contains("parked in the DLQ after attempt 3/3");
        assertThat(payments.findByOrderId(102)).isEmpty();
    }

    @Test
    void anUnreadableMessageIsParkedAtOnce(CapturedOutput output) {
        rabbit.send(
                "orders",
                "order.created",
                MessageBuilder.withBody("{not json".getBytes(StandardCharsets.UTF_8))
                        .setContentType("application/json")
                        .build());

        awaitParked("{not json");
        assertThat(output).contains("parked in the DLQ after attempt 1/3");
    }

    private void publish(long orderId, String customer) {
        rabbit.convertAndSend(
                "orders",
                "order.created",
                new OrderCreated(UUID.randomUUID(), orderId, customer, new BigDecimal("10.00")));
    }

    private Message awaitParked(String bodyFragment) {
        return await().atMost(PATIENCE).until(() -> findParked(bodyFragment), message -> message != null);
    }

    private Message findParked(String bodyFragment) {
        for (Message m; (m = rabbit.receive(DLQ)) != null; ) {
            parked.add(m);
        }
        return parked.stream()
                .filter(m -> new String(m.getBody(), StandardCharsets.UTF_8).contains(bodyFragment))
                .findFirst()
                .orElse(null);
    }
}
