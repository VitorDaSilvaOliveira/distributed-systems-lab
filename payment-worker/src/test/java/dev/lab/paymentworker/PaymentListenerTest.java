package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PaymentListenerTest {

    @Test
    void chargesTheOrder(CapturedOutput output) throws InterruptedException {
        var listener = new PaymentListener(Duration.ZERO);

        listener.on(new OrderCreated(UUID.randomUUID(), 42, "ana", new BigDecimal("99.9")));

        assertThat(output).contains("paid order 42 (ana 99.9)");
    }
}
