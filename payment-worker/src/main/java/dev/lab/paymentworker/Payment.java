package dev.lab.paymentworker;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

/** A charged order, in payment-worker's own database (MySQL). Schema: db/migration. */
@Entity
@Table(name = "payments")
class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_id", nullable = false)
    private long orderId;

    @Column(nullable = false)
    private String customer;

    @Column(nullable = false)
    private BigDecimal amount;

    @Column(name = "paid_at", nullable = false)
    private Instant paidAt;

    protected Payment() {}

    Payment(long orderId, String customer, BigDecimal amount, Instant paidAt) {
        this.orderId = orderId;
        this.customer = customer;
        this.amount = amount;
        this.paidAt = paidAt;
    }

    Long id() {
        return id;
    }

    long orderId() {
        return orderId;
    }

    BigDecimal amount() {
        return amount;
    }
}
