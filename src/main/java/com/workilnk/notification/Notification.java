package com.workilnk.notification;

import java.time.LocalDateTime;

import com.workilnk.user.User;
import jakarta.persistence.*;
import lombok.Data;

@Entity
@Table(name = "notifications")
@Data
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    private String type;       // TASK_POSTED, APPLIED, ASSIGNED, REJECTED, COMPLETED, DEADLINE_ALERT etc.
    private String title;
    private String message;
    private Long relatedTaskId;
    @Column(name = "is_read")
    private boolean read = false;
    private LocalDateTime createdAt = LocalDateTime.now();
}