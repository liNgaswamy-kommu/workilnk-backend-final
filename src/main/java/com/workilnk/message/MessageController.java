package com.workilnk.message;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.workilnk.util.SecurityUtil;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    // Send a message
    @PostMapping("/tasks/{taskId}")
    public MessageDTO sendMessage(@PathVariable Long taskId, @RequestBody Map<String, String> body) {
        Long userId = SecurityUtil.getLoggedInUserId();
        return messageService.sendMessage(taskId, userId, body.get("content"));
    }

    // Get chat history for a task
    @GetMapping("/tasks/{taskId}")
    public List<MessageDTO> getMessages(@PathVariable Long taskId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        return messageService.getMessages(taskId, userId);
    }

    // Unread message count for a task
    @GetMapping("/tasks/{taskId}/unread")
    public Map<String, Integer> getUnread(@PathVariable Long taskId) {
        Long userId = SecurityUtil.getLoggedInUserId();
        return Map.of("count", messageService.getUnreadCount(taskId, userId));
    }
}