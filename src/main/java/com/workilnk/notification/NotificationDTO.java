package com.workilnk.notification;

import java.time.LocalDateTime;
import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class NotificationDTO {
    private Long id;
    private String type;
    private String title;
    private String message;
    private Long relatedTaskId;
    private boolean read;
    private LocalDateTime createdAt;

    public static NotificationDTO from(Notification n) {
        return new NotificationDTO(
            n.getId(), n.getType(), n.getTitle(), n.getMessage(),
            n.getRelatedTaskId(), n.isRead(), n.getCreatedAt()
        );
    }
}