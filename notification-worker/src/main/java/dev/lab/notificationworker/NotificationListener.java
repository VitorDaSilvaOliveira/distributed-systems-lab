package dev.lab.notificationworker;

import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Tells the customer about each order. It has its own queue, bound to the same exchange as payment-worker's,
 * so it receives every order whatever payment-worker does (pub/sub), and catches up after being down.
 *
 * <p>If anything here throws, {@link RetryOrPark} decides: retry after a delay, or park in the DLQ.
 * Notifications are at-least-once: a redelivered event sends the email again, which is better than not
 * sending it (ADR 0008).
 */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final Duration emailTime;

    public NotificationListener(@Value("${lab.notification.time}") Duration emailTime) {
        this.emailTime = emailTime;
    }

    @RabbitListener(queues = FailureHandling.QUEUE)
    public void on(OrderCreated event) throws InterruptedException {
        // Simulated email provider: it only takes time.
        Thread.sleep(emailTime);
        log.info("notified {} about order {}", event.customer(), event.orderId());
    }
}
