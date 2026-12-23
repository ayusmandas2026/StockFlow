package com.stockflow.notification.dto;

import com.stockflow.notification.entity.Notification;
import com.stockflow.notification.entity.NotificationType;
import java.time.Instant;

public record NotificationResponse(
        Long id,
        NotificationType notificationType,
        String title,
        String message,
        String relatedEntityType,
        String relatedEntityId,
        boolean read,
        Instant createdAt,
        Instant readAt
) {

    public static NotificationResponse from(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getNotificationType(),
                n.getTitle(),
                n.getMessage(),
                n.getRelatedEntityType(),
                n.getRelatedEntityId(),
                n.isRead(),
                n.getCreatedAt(),
                n.getReadAt()
        );
    }
}
