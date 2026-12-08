package dev.lab.paymentworker;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Charges each order. Every replica of this service consumes the same queue, and RabbitMQ hands each
 * message to only one of them (competing consumers): more replicas, more orders charged per second.
 *
 * <p>If anything here throws, {@link RetryOrPark} decides: retry after a delay, or park in the DLQ.
 */
@Component
public class PaymentListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentListener.class);

    private final PaymentGateway gateway;
    private final PaymentRepository payments;

    PaymentListener(PaymentGateway gateway, PaymentRepository payments) {
        this.gateway = gateway;
        this.payments = payments;
    }

    @RabbitListener(queues = FailureHandling.QUEUE)
    public void on(OrderCreated event) throws InterruptedException {
        gateway.charge(event);
        // The message is acknowledged only after this returns. A redelivery after a successful insert
        // would still charge twice: deduplication comes next (idempotent consumer).
        payments.save(new Payment(event.orderId(), event.customer(), event.amount(), Instant.now()));
        log.info("paid order {} ({} {})", event.orderId(), event.customer(), event.amount());
    }
}
