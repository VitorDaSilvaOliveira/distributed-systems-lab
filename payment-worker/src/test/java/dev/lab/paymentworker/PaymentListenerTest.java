package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class PaymentListenerTest {

    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentListener listener = new PaymentListener(new PaymentGateway(Duration.ZERO), payments);

    @Test
    void chargesTheOrderAndRecordsThePayment(CapturedOutput output) throws InterruptedException {
        listener.on(new OrderCreated(UUID.randomUUID(), 42, "ana", new BigDecimal("99.9")));

        verify(payments).save(argThat(p -> p.orderId() == 42 && p.amount().compareTo(new BigDecimal("99.9")) == 0));
        assertThat(output).contains("paid order 42 (ana 99.9)");
    }

    @Test
    void recordsNothingWhenTheGatewayFails() {
        var order = new OrderCreated(UUID.randomUUID(), 43, "poison", BigDecimal.TEN);

        assertThatThrownBy(() -> listener.on(order)).isInstanceOf(PaymentGateway.Unavailable.class);
        verifyNoInteractions(payments);
    }
}
