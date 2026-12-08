package dev.lab.orderapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Against a real PostgreSQL (same version as docker-compose.yml): Flyway creates the schema and Hibernate
 * validates the entity against it, so a migration that drifts from the code fails here.
 */
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=validate")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class OrderRepositoryTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18.7-alpine");

    @Autowired
    private OrderRepository orders;

    @Test
    void storesAndReadsAnOrder() {
        var saved = orders.saveAndFlush(new OrderEntity("ana", new BigDecimal("99.90"), "CREATED", Instant.now()));

        var read = orders.findById(saved.toOrder().id()).orElseThrow().toOrder();

        assertThat(read.id()).isPositive();
        assertThat(read.customer()).isEqualTo("ana");
        assertThat(read.amount()).isEqualByComparingTo("99.90");
    }

    @Test
    void theDatabaseRejectsANonPositiveAmount() {
        // The API validates it too; the check constraint protects the data from any other writer.
        assertThatThrownBy(() -> orders.saveAndFlush(new OrderEntity("ana", BigDecimal.ZERO, "CREATED", Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
