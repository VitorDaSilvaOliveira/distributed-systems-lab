package dev.lab.paymentworker;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

/** Flyway creates the MySQL schema and Hibernate validates the entity against it. */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(MySqlContainerConfig.class)
class PaymentRepositoryTest {

    @Autowired
    private PaymentRepository payments;

    @Test
    void storesAPaymentAndFindsItByOrder() {
        payments.saveAndFlush(new Payment(42, "ana", new BigDecimal("99.90"), Instant.now()));

        var found = payments.findByOrderId(42);

        assertThat(found).hasSize(1);
        assertThat(found.getFirst().id()).isPositive();
        assertThat(found.getFirst().amount()).isEqualByComparingTo("99.90");
    }
}
