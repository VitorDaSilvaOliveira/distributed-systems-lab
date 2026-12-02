package dev.lab.orderapi;

import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Where order-api publishes. It only knows the exchange and the routing key: who consumes the events
 * (and through which queues) is defined in rabbitmq/definitions.json, not here.
 */
@Configuration
public class Messaging {

    public static final String EXCHANGE = "orders";
    public static final String ORDER_CREATED = "order.created";

    /** Messages travel as JSON instead of Java serialization, so any service in any language can read them. */
    @Bean
    MessageConverter messageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
