package com.workilnk.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.workilnk.task.Task;
import com.workilnk.user.User;

import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "payments")
@Data
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "task_id")
    private Task task;

    @ManyToOne
    @JoinColumn(name = "payer_id")
    private User payer;   // poster

    @ManyToOne
    @JoinColumn(name = "payee_id")
    private User payee;   // worker

    private BigDecimal amount;

    // Razorpay IDs
    private String razorpayOrderId;
    private String razorpayPaymentId;
    private String razorpaySignature;

    @Enumerated(EnumType.STRING)
    private PaymentStatus status = PaymentStatus.LOCKED;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime paidAt;
}
