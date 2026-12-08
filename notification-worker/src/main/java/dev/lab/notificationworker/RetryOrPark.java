package dev.lab.notificationworker;

import java.util.List;
import java.util.Map;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.support.converter.MessageConversionException;

/**
 * Decides what happens to a message when the listener fails (ADR 0008). It wraps every delivery:
 *
 * <pre>
 * listener fails ─┬─ can succeed later, attempt &lt; max ──► reject ──► &lt;queue&gt;.retry ──(TTL)──► &lt;queue&gt;
 *                 └─ unreadable, or attempt = max ───────► &lt;queue&gt;.dlq (then ack)
 * </pre>
 *
 * The broker does the waiting and the counting: a rejected message is dead-lettered to the retry queue
 * (policy in rabbitmq/definitions.json), and each trip is recorded in its {@code x-death} header. Nothing
 * is kept in memory here, so a restart or another replica picks up where this one left off.
 *
 * <p>Copied in every consumer, like the event records: a small piece of code is cheaper than a shared
 * library that would tie the services' releases together.
 */
final class RetryOrPark implements MethodInterceptor {

    private static final Logger log = LoggerFactory.getLogger(RetryOrPark.class);

    private final int maxAttempts;
    private final MessageRecoverer deadLetterQueue;

    RetryOrPark(int maxAttempts, MessageRecoverer deadLetterQueue) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        this.maxAttempts = maxAttempts;
        this.deadLetterQueue = deadLetterQueue;
    }

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        // The container calls invokeListener(channel, message): the message is the second argument.
        var message = (Message) invocation.getArguments()[1];
        try {
            return invocation.proceed();
        } catch (Throwable failure) {
            var queue = message.getMessageProperties().getConsumerQueue();
            var cause = rootCause(failure);
            int attempt = attempt(message);
            if (cannotSucceed(failure) || attempt >= maxAttempts) {
                log.error(
                        "{}: parked in the DLQ after attempt {}/{}: {}", queue, attempt, maxAttempts, describe(cause));
                // Returns once the broker has confirmed the copy in the DLQ; only then is the original acked.
                deadLetterQueue.recover(message, cause);
                return null;
            }
            log.warn("{}: attempt {}/{} failed, will retry: {}", queue, attempt, maxAttempts, describe(cause));
            throw new AmqpRejectAndDontRequeueException("retry later", failure);
        }
    }

    /** 1 on the first delivery; +1 each time a consumer rejected this message from its queue before. */
    static int attempt(Message message) {
        var queue = message.getMessageProperties().getConsumerQueue();
        List<Map<String, ?>> deaths = message.getMessageProperties().getXDeathHeader();
        if (deaths == null) {
            return 1;
        }
        return 1
                + deaths.stream()
                        .filter(death -> queue.equals(death.get("queue")) && "rejected".equals(death.get("reason")))
                        .mapToInt(death -> ((Number) death.get("count")).intValue())
                        .sum();
    }

    /** A message that cannot be read now will not be readable after a retry either. */
    private static boolean cannotSucceed(Throwable failure) {
        for (var t = failure; t != null; t = t.getCause()) {
            if (t instanceof MessageConversionException) {
                return true;
            }
        }
        return false;
    }

    private static Throwable rootCause(Throwable failure) {
        var cause = failure;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

    private static String describe(Throwable cause) {
        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }
}
