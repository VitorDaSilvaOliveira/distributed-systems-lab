package dev.lab.paymentworker;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByOrderId(long orderId);

    boolean existsByOrderId(long orderId);
}
