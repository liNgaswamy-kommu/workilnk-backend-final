package com.workilnk.payment;

import org.springframework.web.bind.annotation.*;

import com.workilnk.payment.dto.CreateOrderRequest;
import com.workilnk.payment.dto.CreateOrderResponse;
import com.workilnk.payment.dto.VerifyPaymentRequest;
import com.workilnk.util.SecurityUtil;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    // Poster calls this → gets Razorpay order
    @PostMapping("/create-order")
    public CreateOrderResponse createOrder(@RequestBody CreateOrderRequest request) {
        Long posterId = SecurityUtil.getLoggedInUserId();
        return paymentService.createOrder(posterId, request);
    }

    // Frontend calls after successful Razorpay payment
    @PostMapping("/verify")
    public String verifyPayment(@RequestBody VerifyPaymentRequest request) {
        Long posterId = SecurityUtil.getLoggedInUserId();
        paymentService.verifyPayment(posterId, request);
        return "Payment verified and task marked as PAID";
    }
}
