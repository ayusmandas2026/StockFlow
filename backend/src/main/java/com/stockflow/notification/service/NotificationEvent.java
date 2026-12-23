package com.stockflow.notification.service;

import com.stockflow.notification.entity.NotificationType;

public record NotificationEvent(
        Long recipientUserId,
        NotificationType notificationType,
        String title,
        String message,
        String relatedEntityType,
        String relatedEntityId,
        String dedupKey
) {
}
