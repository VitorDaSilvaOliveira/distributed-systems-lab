package dev.lab.notificationworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.listener.ListenerExecutionFailedException;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.MessageConversionException;

class RetryOrParkTest {

    private static final String QUEUE = "notification.order-created";

    private final MessageRecoverer dlq = mock(MessageRecoverer.class);
    private final RetryOrPark advice = new RetryOrPark(3, dlq);

    @Test
    void passesSuccessfulDeliveriesThrough() throws Throwable {
        var invocation = delivery(message(), null);
        when(invocation.proceed()).thenReturn("done");

        assertThat(advice.invoke(invocation)).isEqualTo("done");
        verifyNoInteractions(dlq);
    }

    @Test
    void rejectsAFailureForRetryWhileAttemptsRemain() throws Throwable {
        var message = message(rejected(QUEUE, 1)); // second attempt
        var invocation = delivery(message, failure(new IllegalStateException("email provider down")));

        assertThatThrownBy(() -> advice.invoke(invocation)).isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(dlq);
    }

    @Test
    void parksTheMessageOnTheLastAttempt() throws Throwable {
        var message = message(rejected(QUEUE, 2)); // third attempt
        var cause = new IllegalStateException("email provider down");

        assertThat(advice.invoke(delivery(message, failure(cause)))).isNull();
        verify(dlq).recover(same(message), same(cause));
    }

    @Test
    void parksAnUnreadableMessageAtOnce() throws Throwable {
        var message = message();

        advice.invoke(delivery(message, failure(new MessageConversionException("not JSON"))));

        verify(dlq).recover(same(message), any(MessageConversionException.class));
    }

    @Test
    void countsOnlyRejectionsFromItsOwnQueue() {
        var message = message(
                rejected(QUEUE, 2),
                Map.of("queue", QUEUE + ".retry", "reason", "expired", "count", 2L),
                rejected("another.queue", 5));

        assertThat(RetryOrPark.attempt(message)).isEqualTo(3);
        assertThat(RetryOrPark.attempt(message())).isEqualTo(1);
    }

    private static Map<String, Object> rejected(String queue, long count) {
        return Map.of("queue", queue, "reason", "rejected", "count", count);
    }

    @SafeVarargs
    private static Message message(Map<String, ?>... deaths) {
        var properties = new MessageProperties();
        properties.setConsumerQueue(QUEUE);
        if (deaths.length > 0) {
            properties.setHeader(MessageProperties.X_DEATH, List.of(deaths));
        }
        return new Message("{}".getBytes(), properties);
    }

    /** What the container throws when the listener fails. */
    private static ListenerExecutionFailedException failure(Throwable cause) {
        return new ListenerExecutionFailedException("listener failed", cause);
    }

    private static MethodInvocation delivery(Message message, Throwable failure) throws Throwable {
        var invocation = mock(MethodInvocation.class);
        when(invocation.getArguments()).thenReturn(new Object[] {null, message});
        if (failure != null) {
            when(invocation.proceed()).thenThrow(failure);
        }
        return invocation;
    }
}
