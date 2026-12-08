package dev.lab.paymentworker;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Charges each order once. Every replica of this service consumes the same queue, and RabbitMQ hands each
 * message to only one of them (competing consumers): more replicas, more orders charged per second.
 *
 * <p>Delivery is at-least-once, so the same order can arrive twice (a redelivery after a crash, a
 * duplicated event). The listener is idempotent: a repeated order is acknowledged without charging again.
 * If anything here throws, {@link RetryOrPark} decides: retry after a delay, or park in the DLQ.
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
        // 1. Already charged? Then this is a duplicate: acknowledge it and do nothing.
        if (payments.existsByOrderId(event.orderId())) {
            log.info("order {} already charged, duplicate ignored", event.orderId());
            return;
        }
        // 2. Charge. A real provider takes the order id as idempotency key, so even two copies handled at
        // the same time by two replicas turn into a single charge on its side.
        gateway.charge(event);
        // 3. Record it. The unique order id is the final guarantee: if another copy got here first, the
        // database refuses this insert and the copy is ignored.
        try {
            payments.save(new Payment(event.orderId(), event.customer(), event.amount(), Instant.now()));
        } catch (DataIntegrityViolationException alreadyRecorded) {
            log.info("order {} already charged by another copy, duplicate ignored", event.orderId());
            return;
        }
        log.info("paid order {} ({} {})", event.orderId(), event.customer(), event.amount());
    }
}
