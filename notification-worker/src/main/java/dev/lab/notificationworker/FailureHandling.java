package dev.lab.notificationworker;

import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory.ConfirmType;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.retry.RepublishMessageRecovererWithConfirms;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.rabbitmq.autoconfigure.SimpleRabbitListenerContainerFactoryConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Retries and dead letters for this service's queue (ADR 0008, rabbitmq/README.md). */
@Configuration
class FailureHandling {

    static final String QUEUE = "notification.order-created";
    /** Routes to {@code <queue>.dlq} by queue name (rabbitmq/definitions.json). */
    static final String DEAD_LETTER_EXCHANGE = "orders.dead-letter";

    /** Boot's listener container settings (application.yml), plus {@link RetryOrPark} around every delivery. */
    @Bean
    SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            SimpleRabbitListenerContainerFactoryConfigurer configurer,
            ConnectionFactory connectionFactory,
            RabbitTemplate rabbit,
            @Value("${lab.retry.max-attempts}") int maxAttempts) {
        var factory = new SimpleRabbitListenerContainerFactory();
        configurer.configure(factory, connectionFactory);
        // Waits for the broker's confirm before the original message is acked: nothing is lost on the way.
        var deadLetterQueue =
                new RepublishMessageRecovererWithConfirms(rabbit, DEAD_LETTER_EXCHANGE, QUEUE, ConfirmType.CORRELATED);
        factory.setAdviceChain(new RetryOrPark(maxAttempts, deadLetterQueue));
        return factory;
    }
}
