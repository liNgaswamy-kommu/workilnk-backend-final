package com.workilnk.notification;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.workilnk.util.SecurityUtil;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @GetMapping
    public List<NotificationDTO> getNotifications() {
        Long userId = SecurityUtil.getLoggedInUserId();
        return notificationService.getNotifications(userId);
    }

    @GetMapping("/unread-count")
    public Map<String, Integer> getUnreadCount() {
        Long userId = SecurityUtil.getLoggedInUserId();
        return Map.of("count", notificationService.getUnreadCount(userId));
    }

    @PostMapping("/mark-read")
    public Map<String, String> markAllRead() {
        Long userId = SecurityUtil.getLoggedInUserId();
        notificationService.markAllRead(userId);
        return Map.of("status", "ok");
    }
}