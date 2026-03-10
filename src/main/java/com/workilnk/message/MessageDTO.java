package com.workilnk.message;

import java.time.LocalDateTime;
import lombok.*;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MessageDTO {
    private Long id;
    private Long taskId;
    private Long senderId;
    private String senderName;
    private String content;
    private boolean read;
    private LocalDateTime sentAt;

    public static MessageDTO from(Message m) {
        return new MessageDTO(
            m.getId(),
            m.getTask().getId(),
            m.getSender().getId(),
            m.getSender().getName(),
            m.getContent(),
            m.isRead(),
            m.getSentAt()
        );
    }
}