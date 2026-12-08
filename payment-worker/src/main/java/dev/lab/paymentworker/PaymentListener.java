package dev.lab.paymentworker;

import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Charges each order once. Every replica of this service consumes the same queue, and RabbitMQ hands
 * each message to only one of them (competing consumers): more replicas, more orders charged per second.
 */
@Component
public class PaymentListener {

    private static final Logger log = LoggerFactory.getLogger(PaymentListener.class);

    private final Duration paymentTime;
    private final PaymentRepository payments;

    PaymentListener(@Value("${lab.payment.time}") Duration paymentTime, PaymentRepository payments) {
        this.paymentTime = paymentTime;
        this.payments = payments;
    }

    @RabbitListener(queues = "payment.order-created")
    public void on(OrderCreated event) throws InterruptedException {
        // Simulated payment gateway: it only takes time.
        Thread.sleep(paymentTime);
        // The message is acknowledged only after this returns: if the insert fails, it goes back to the queue.
        // A redelivery after a successful insert would charge twice; deduplication is step #3 (idempotency).
        payments.save(new Payment(event.orderId(), event.customer(), event.amount(), Instant.now()));
        log.info("paid order {} ({} {})", event.orderId(), event.customer(), event.amount());
    }
}
