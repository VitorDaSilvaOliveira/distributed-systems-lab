package dev.lab.orderapi;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Event published when an order is created. Contract: docs/events/order-created.md. */
public record OrderCreated(UUID eventId, Instant occurredAt, long orderId, String customer, BigDecimal amount) {

    public static final String TYPE = "OrderCreated.v1";

    static OrderCreated of(OrderController.Order order) {
        return new OrderCreated(UUID.randomUUID(), order.createdAt(), order.id(), order.customer(), order.amount());
    }
}
