package dev.lab.paymentworker;

import java.time.Duration;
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

    public PaymentListener(@Value("${lab.payment.time}") Duration paymentTime) {
        this.paymentTime = paymentTime;
    }

    @RabbitListener(queues = "payment.order-created")
    public void on(OrderCreated event) throws InterruptedException {
        // Simulated payment gateway: it only takes time.
        Thread.sleep(paymentTime);
        log.info("paid order {} ({} {})", event.orderId(), event.customer(), event.amount());
    }
}
