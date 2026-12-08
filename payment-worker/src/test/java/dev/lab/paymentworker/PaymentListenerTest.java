package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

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
    void chargesTheOrderAndRecordsThePayment(CapturedOutput output) throws InterruptedException {
        var payments = mock(PaymentRepository.class);
        var listener = new PaymentListener(Duration.ZERO, payments);

        listener.on(new OrderCreated(UUID.randomUUID(), 42, "ana", new BigDecimal("99.9")));

        verify(payments).save(argThat(p -> p.orderId() == 42 && p.amount().compareTo(new BigDecimal("99.9")) == 0));
        assertThat(output).contains("paid order 42 (ana 99.9)");
    }
}
