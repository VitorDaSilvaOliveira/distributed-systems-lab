package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(OutputCaptureExtension.class)
class PaymentListenerTest {

    private final PaymentGateway gateway = mock(PaymentGateway.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final PaymentListener listener = new PaymentListener(gateway, payments);

    @Test
    void chargesTheOrderAndRecordsThePayment(CapturedOutput output) throws InterruptedException {
        var order = order(42, "ana");

        listener.on(order);

        verify(gateway).charge(order);
        verify(payments).save(argThat(p -> p.orderId() == 42 && p.amount().compareTo(new BigDecimal("99.9")) == 0));
        assertThat(output).contains("paid order 42 (ana 99.9)");
    }

    @Test
    void ignoresAnOrderThatWasAlreadyCharged(CapturedOutput output) throws InterruptedException {
        when(payments.existsByOrderId(42)).thenReturn(true);

        listener.on(order(42, "ana"));

        verifyNoInteractions(gateway);
        verify(payments, never()).save(any());
        assertThat(output).contains("order 42 already charged, duplicate ignored");
    }

    @Test
    void ignoresACopyThatLostTheRaceToRecordThePayment(CapturedOutput output) throws InterruptedException {
        when(payments.save(any())).thenThrow(new DataIntegrityViolationException("uq_payments_order_id"));

        listener.on(order(42, "ana"));

        assertThat(output)
                .contains("order 42 already charged by another copy, duplicate ignored")
                .doesNotContain("paid order 42");
    }

    @Test
    void recordsNothingWhenTheGatewayFails() {
        var listener = new PaymentListener(new PaymentGateway(Duration.ZERO), payments);

        assertThatThrownBy(() -> listener.on(order(43, "poison"))).isInstanceOf(PaymentGateway.Unavailable.class);
        verify(payments, never()).save(any());
    }

    private static OrderCreated order(long id, String customer) {
        return new OrderCreated(UUID.randomUUID(), id, customer, new BigDecimal("99.9"));
    }
}
