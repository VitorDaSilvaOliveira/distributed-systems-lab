package dev.lab.orderapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class OrderCreatedPublisherTest {

    private final RabbitTemplate rabbit = mock(RabbitTemplate.class);
    private final OrderCreatedPublisher publisher = new OrderCreatedPublisher(rabbit);

    @Test
    void publishesOrderCreatedToTheOrdersExchange() {
        var order = new OrderController.Order(42, "ana", new BigDecimal("99.9"), "CREATED", Instant.now());

        publisher.publish(order);

        var event = ArgumentCaptor.forClass(Object.class);
        var postProcessor = ArgumentCaptor.forClass(MessagePostProcessor.class);
        verify(rabbit).convertAndSend(eq("orders"), eq("order.created"), event.capture(), postProcessor.capture());

        assertThat(event.getValue()).isInstanceOfSatisfying(OrderCreated.class, e -> {
            assertThat(e.eventId()).isNotNull();
            assertThat(e.orderId()).isEqualTo(42);
            assertThat(e.customer()).isEqualTo("ana");
            assertThat(e.amount()).isEqualByComparingTo("99.9");
        });
        var message = postProcessor.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
        assertThat(message.getMessageProperties().getType()).isEqualTo("OrderCreated.v1");
    }
}
