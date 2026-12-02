package dev.lab.orderapi;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Announces new orders on the "orders" exchange. Fire and forget: order-api does not wait for consumers. */
@Component
public class OrderCreatedPublisher {

    private final RabbitTemplate rabbit;

    public OrderCreatedPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
    }

    public void publish(OrderController.Order order) {
        rabbit.convertAndSend(Messaging.EXCHANGE, Messaging.ORDER_CREATED, OrderCreated.of(order), message -> {
            message.getMessageProperties().setType(OrderCreated.TYPE);
            return message;
        });
    }
}
