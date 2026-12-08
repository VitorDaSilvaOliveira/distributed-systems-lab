package dev.lab.paymentworker;

import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Stand-in for a payment provider: nothing is charged, it only takes time. To make failures visible it
 * misbehaves on purpose, chosen by the customer's name:
 *
 * <ul>
 *   <li>{@code flaky...}: unavailable the first time it sees an order, fine afterwards (a transient failure,
 *       recovered by a retry);
 *   <li>{@code poison...}: unavailable every time (a message that never succeeds and ends in the DLQ).
 * </ul>
 */
@Component
class PaymentGateway {

    private final Duration paymentTime;
    private final Set<Long> failedOnce = ConcurrentHashMap.newKeySet();

    PaymentGateway(@Value("${lab.payment.time}") Duration paymentTime) {
        this.paymentTime = paymentTime;
    }

    void charge(OrderCreated order) throws InterruptedException {
        Thread.sleep(paymentTime);
        var customer = order.customer();
        if (customer.startsWith("poison")) {
            throw new Unavailable("payment gateway timed out for order " + order.orderId() + " (simulated)");
        }
        if (customer.startsWith("flaky") && failedOnce.add(order.orderId())) {
            throw new Unavailable("payment gateway unavailable for order " + order.orderId() + " (simulated)");
        }
    }

    /** The provider could not be reached: worth trying again later. */
    static class Unavailable extends RuntimeException {
        Unavailable(String message) {
            super(message);
        }
    }
}
