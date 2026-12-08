package dev.lab.orderapi;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** Row of the "orders" table (schema: db/migration). The API exposes {@link OrderController.Order}, not this. */
@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String customer;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(nullable = false)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OrderEntity() {}

    OrderEntity(String customer, BigDecimal amount, String status, Instant createdAt) {
        this.customer = customer;
        this.amount = amount;
        this.status = status;
        this.createdAt = createdAt;
    }

    OrderController.Order toOrder() {
        return new OrderController.Order(id, customer, amount, status, createdAt);
    }
}
