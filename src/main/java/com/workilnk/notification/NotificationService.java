package com.workilnk.notification;

import java.util.List;

import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.workilnk.user.User;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final JavaMailSender mailSender;

    /* ── Create & push a notification to one user ── */
    public void notify(User user, String type, String title, String message, Long taskId) {
        Notification n = new Notification();
        n.setUser(user);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setRelatedTaskId(taskId);
        notificationRepository.save(n);

        // Push via WebSocket to the specific user
        messagingTemplate.convertAndSendToUser(
            user.getId().toString(),
            "/queue/notifications",
            NotificationDTO.from(n)
        );
    }

    /* ── Convenience wrappers for each event ── */

    public void notifyTaskPosted(User poster, Long taskId, String taskTitle) {
        notify(poster, "TASK_POSTED", "Task Posted! 🚀",
            "Your task \"" + taskTitle + "\" is now live.", taskId);
    }

    public void notifyApplied(User poster, User worker, Long taskId, String taskTitle) {
        notify(poster, "NEW_APPLICATION", "New Application 👥",
            worker.getName() + " applied for \"" + taskTitle + "\".", taskId);
    }

    public void notifyAssigned(User worker, Long taskId, String taskTitle, String endTime) {
        String timeMsg = (endTime != null && !endTime.isBlank())
            ? " Complete it by " + endTime + "."
            : "";
        notify(worker, "TASK_ASSIGNED", "Task Assigned! ✅",
            "You've been assigned \"" + taskTitle + "\"." + timeMsg, taskId);
    }

    public void notifyRejected(User worker, Long taskId, String taskTitle) {
        notify(worker, "APPLICATION_REJECTED", "Application Rejected",
            "Your application for \"" + taskTitle + "\" was not selected.", taskId);
    }

    public void notifyWithdrawn(User poster, User worker, Long taskId, String taskTitle) {
        notify(poster, "APPLICATION_WITHDRAWN", "Application Withdrawn",
            worker.getName() + " withdrew their application for \"" + taskTitle + "\".", taskId);
    }

    public void notifyTaskCompleted(User poster, Long taskId, String taskTitle) {
        notify(poster, "TASK_COMPLETED", "Task Completed! 🎉",
            "\"" + taskTitle + "\" has been marked as completed. Please process payment.", taskId);
    }

    public void notifyDeadlineAlert(User poster, Long taskId, String taskTitle) {
        notify(poster, "DEADLINE_ALERT", "⚠ Deadline Alert",
            "\"" + taskTitle + "\" deadline is near but has no applicants. Consider re-posting.", taskId);
    }

    public void notifyWorkerBackedOut(User poster, User worker, Long taskId, String taskTitle) {
        notify(poster, "WORKER_BACKED_OUT", "Worker Backed Out",
            worker.getName() + " backed out of \"" + taskTitle + "\". Task is open again.", taskId);
    }

    public void notifyPaymentReleased(User worker, Long taskId, String taskTitle) {
        notify(worker, "PAYMENT_RELEASED", "Payment Released 💰",
            "Payment for \"" + taskTitle + "\" has been released. Check your account.", taskId);
    }

    /* ── REST: fetch notifications ── */
    public List<NotificationDTO> getNotifications(Long userId) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(userId)
            .stream().map(NotificationDTO::from).toList();
    }

    public int getUnreadCount(Long userId) {
        return notificationRepository.countUnread(userId);
    }

    @Transactional
    public void markAllRead(Long userId) {
        notificationRepository.markAllRead(userId);
    }

    /* ── Email notifications ── */
    public void sendDeadlineEmail(User user, String taskTitle, String deadline) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(user.getEmail());
            msg.setSubject("⚠️ WorkiLnk – Task Deadline Alert: " + taskTitle);
            msg.setText(
                "Hi " + user.getName() + ",\n\n" +
                "Your task \"" + taskTitle + "\" has no applicants yet and its deadline is " + deadline + ".\n\n" +
                "Consider re-posting or adjusting the budget to attract workers.\n\n" +
                "— WorkiLnk Team"
            );
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("Failed to send deadline email to {}: {}", user.getEmail(), e.getMessage());
        }
    }

    public void sendAssignedEmail(User worker, String taskTitle, String endTime) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(worker.getEmail());
            msg.setSubject("✅ WorkiLnk – You've been assigned: " + taskTitle);
            msg.setText(
                "Hi " + worker.getName() + ",\n\n" +
                "Great news! You've been assigned to the task: \"" + taskTitle + "\".\n" +
                (endTime != null && !endTime.isBlank() ? "Complete it by: " + endTime + ".\n" : "") +
                "\nLog in to WorkiLnk to start the task.\n\n" +
                "— WorkiLnk Team"
            );
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("Failed to send assigned email to {}: {}", worker.getEmail(), e.getMessage());
        }
    }
}