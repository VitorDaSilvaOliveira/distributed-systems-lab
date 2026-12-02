package dev.lab.paymentworker;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * This service's view of the OrderCreated event (docs/events/order-created.md): only the fields it needs.
 * It is a copy, not a shared library, so order-api and this worker can be released independently.
 */
public record OrderCreated(UUID eventId, long orderId, String customer, BigDecimal amount) {}
