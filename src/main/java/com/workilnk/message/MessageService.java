package com.workilnk.message;

import java.util.List;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import com.workilnk.exception.BadRequestException;
import com.workilnk.exception.ResourceNotFoundException;
import com.workilnk.exception.UnauthorizedException;
import com.workilnk.task.Task;
import com.workilnk.task.TaskRepository;
import com.workilnk.task.TaskStatus;
import com.workilnk.user.User;
import com.workilnk.user.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final MessageRepository messageRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /* ── SEND MESSAGE ── */
    @Transactional
    public MessageDTO sendMessage(Long taskId, Long senderId, String content) {
        if (content == null || content.isBlank())
            throw new BadRequestException("Message cannot be empty");

        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        User sender = userRepository.findById(senderId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Only poster and assigned worker can chat
        boolean isPoster = task.getPostedBy().getId().equals(senderId);
        boolean isWorker = task.getAssignedTo() != null && task.getAssignedTo().getId().equals(senderId);

        if (!isPoster && !isWorker)
            throw new UnauthorizedException("Only the task poster and assigned worker can message");

        // Task must be ASSIGNED, IN_PROGRESS or COMPLETED
        if (task.getStatus() == TaskStatus.POSTED || task.getStatus() == TaskStatus.CANCELLED)
            throw new BadRequestException("Chat is only available after task is assigned");

        Message msg = new Message();
        msg.setTask(task);
        msg.setSender(sender);
        msg.setContent(content.trim());
        Message saved = messageRepository.save(msg);

        MessageDTO dto = MessageDTO.from(saved);

        // Push via WebSocket to the other party
        Long recipientId = isPoster ? task.getAssignedTo().getId() : task.getPostedBy().getId();
        messagingTemplate.convertAndSendToUser(
            recipientId.toString(),
            "/queue/messages",
            dto
        );

        return dto;
    }

    /* ── GET CHAT HISTORY ── */
    @Transactional
    public List<MessageDTO> getMessages(Long taskId, Long userId) {
        Task task = taskRepository.findById(taskId)
            .orElseThrow(() -> new ResourceNotFoundException("Task not found"));

        boolean isPoster = task.getPostedBy().getId().equals(userId);
        boolean isWorker = task.getAssignedTo() != null && task.getAssignedTo().getId().equals(userId);

        if (!isPoster && !isWorker)
            throw new UnauthorizedException("Access denied");

        // Mark other party's messages as read
        messageRepository.markReadForUser(taskId, userId);

        return messageRepository.findByTaskIdOrderBySentAtAsc(taskId)
            .stream().map(MessageDTO::from).toList();
    }

    /* ── UNREAD COUNT ── */
    public int getUnreadCount(Long taskId, Long userId) {
        return messageRepository.countUnreadForUser(taskId, userId);
    }
}