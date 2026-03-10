package com.workilnk.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.razorpay.Order;
import com.razorpay.RazorpayClient;
import com.workilnk.application.Application;
import com.workilnk.application.ApplicationRepository;
import com.workilnk.application.ApplicationStatus;
import com.workilnk.exception.BadRequestException;
import com.workilnk.exception.ResourceNotFoundException;
import com.workilnk.payment.dto.CreateOrderRequest;
import com.workilnk.payment.dto.CreateOrderResponse;
import com.workilnk.payment.dto.VerifyPaymentRequest;
import com.workilnk.task.Task;
import com.workilnk.task.TaskRepository;
import com.workilnk.task.TaskStatus;
import com.workilnk.user.User;
import com.workilnk.user.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

import org.json.JSONObject;

@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;

    @Value("${razorpay.key.id}")
    private String razorpayKeyId;

    @Value("${razorpay.key.secret}")
    private String razorpayKeySecret;

    /* ── CREATE ORDER ── */
    public CreateOrderResponse createOrder(Long posterId, CreateOrderRequest request) {

        Task task = taskRepository.findById(request.getTaskId())
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        if (!task.getPostedBy().getId().equals(posterId))
            throw new BadRequestException("Only task poster can initiate payment");

        if (task.getStatus() != TaskStatus.COMPLETED)
            throw new BadRequestException("Task must be COMPLETED before payment");

        if (task.getAssignedTo() == null)
            throw new BadRequestException("No worker assigned to this task");

        // Check if already paid
        paymentRepository.findByTaskId(task.getId()).ifPresent(p -> {
            if (p.getStatus() == PaymentStatus.RELEASED)
                throw new BadRequestException("Payment already completed for this task");
        });

        // Get actual accepted bid amount
        BigDecimal amount = applicationRepository.findByTaskId(task.getId())
                .stream()
                .filter(a -> a.getStatus() == ApplicationStatus.ACCEPTED)
                .findFirst()
                .map(Application::getBidAmount)
                .orElse(task.getMaxBudget());

        try {
            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);

            JSONObject orderRequest = new JSONObject();
            orderRequest.put("amount", amount.multiply(BigDecimal.valueOf(100)).intValue()); // paise
            orderRequest.put("currency", "INR");
            orderRequest.put("receipt", "task_" + task.getId());

            Order order = client.orders.create(orderRequest);

            Payment payment = new Payment();
            payment.setTask(task);
            payment.setPayer(task.getPostedBy());
            payment.setPayee(task.getAssignedTo());
            payment.setAmount(amount);
            payment.setRazorpayOrderId(order.get("id"));
            payment.setStatus(PaymentStatus.LOCKED);
            paymentRepository.save(payment);

            CreateOrderResponse response = new CreateOrderResponse();
            response.setOrderId(order.get("id"));
            response.setAmount(amount);
            response.setCurrency("INR");
            response.setKeyId(razorpayKeyId);
            return response;

        } catch (Exception e) {
            throw new BadRequestException("Failed to create payment order: " + e.getMessage());
        }
    }

    /* ── VERIFY PAYMENT ── */
    @Transactional
    public void verifyPayment(Long posterId, VerifyPaymentRequest request) {

        // 1. Verify Razorpay signature
        String generated = generateSignature(
                request.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                razorpayKeySecret
        );

        if (!generated.equals(request.getRazorpaySignature()))
            throw new BadRequestException("Payment verification failed — invalid signature");

        // 2. Update payment
        Payment payment = paymentRepository.findByRazorpayOrderId(request.getRazorpayOrderId())
                .orElseThrow(() -> new ResourceNotFoundException("Payment record not found"));

        payment.setRazorpayPaymentId(request.getRazorpayPaymentId());
        payment.setRazorpaySignature(request.getRazorpaySignature());
        payment.setStatus(PaymentStatus.RELEASED);
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);

        // 3. Task → PAID
        Task task = payment.getTask();
        task.setStatus(TaskStatus.PAID);
        taskRepository.save(task);
    }

    /* ── HMAC SHA256 ── */
    private String generateSignature(String orderId, String paymentId, String secret) {
        try {
            String data = orderId + "|" + paymentId;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(), "HmacSHA256"));
            byte[] hash = mac.doFinal(data.getBytes());
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) hex.append(String.format("%02x", b));
            return hex.toString();
        } catch (Exception e) {
            throw new BadRequestException("Signature generation failed");
        }
    }
}
