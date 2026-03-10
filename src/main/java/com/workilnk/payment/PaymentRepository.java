package com.workilnk.payment;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByTaskId(Long taskId);
    Optional<Payment> findByRazorpayOrderId(String orderId);
}
