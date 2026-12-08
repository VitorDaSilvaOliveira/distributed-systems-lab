package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentGatewayTest {

    private final PaymentGateway gateway = new PaymentGateway(Duration.ZERO);

    @Test
    void chargesARegularOrder() {
        assertThatCode(() -> gateway.charge(order(1, "ana"))).doesNotThrowAnyException();
    }

    @Test
    void failsAFlakyOrderOnlyTheFirstTime() {
        assertThatThrownBy(() -> gateway.charge(order(2, "flaky-ana"))).isInstanceOf(PaymentGateway.Unavailable.class);
        assertThatCode(() -> gateway.charge(order(2, "flaky-ana"))).doesNotThrowAnyException();
    }

    @Test
    void alwaysFailsAPoisonOrder() {
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThatThrownBy(() -> gateway.charge(order(3, "poison")))
                    .isInstanceOf(PaymentGateway.Unavailable.class)
                    .hasMessageContaining("order 3");
        }
    }

    private static OrderCreated order(long id, String customer) {
        return new OrderCreated(UUID.randomUUID(), id, customer, BigDecimal.TEN);
    }
}
