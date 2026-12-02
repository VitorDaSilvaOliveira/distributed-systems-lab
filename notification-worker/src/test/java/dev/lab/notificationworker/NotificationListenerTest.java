package dev.lab.notificationworker;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class NotificationListenerTest {

    @Test
    void notifiesTheCustomer(CapturedOutput output) throws InterruptedException {
        var listener = new NotificationListener(Duration.ZERO);

        listener.on(new OrderCreated(UUID.randomUUID(), 42, "ana"));

        assertThat(output).contains("notified ana about order 42");
    }
}
