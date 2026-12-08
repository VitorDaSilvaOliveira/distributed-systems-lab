package dev.lab.orderapi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Announces new orders on the "orders" exchange. Fire and forget: order-api does not wait for consumers. */
@Component
public class OrderCreatedPublisher {

    private static final Logger log = LoggerFactory.getLogger(OrderCreatedPublisher.class);

    private final RabbitTemplate rabbit;

    public OrderCreatedPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publish(OrderController.Order order) {
        rabbit.convertAndSend(Messaging.EXCHANGE, Messaging.ORDER_CREATED, OrderCreated.of(order), message -> {
            message.getMessageProperties().setType(OrderCreated.TYPE);
            return message;
        });
        // One line per order and instance: shows how the gateway spreads requests over the replicas.
        log.info("published OrderCreated for order {}", order.id());
    }
}
