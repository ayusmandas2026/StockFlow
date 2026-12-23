package com.stockflow.notification.service;

import com.stockflow.common.exception.ResourceNotFoundException;
import com.stockflow.notification.dto.NotificationResponse;
import com.stockflow.notification.dto.UnreadCountResponse;
import com.stockflow.notification.entity.Notification;
import com.stockflow.notification.entity.NotificationType;
import com.stockflow.notification.repository.NotificationRepository;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listForUser(Long userId, NotificationType type, Pageable pageable) {
        return notificationRepository.findForUser(userId, type, pageable).map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponse> listUnreadForUser(Long userId, NotificationType type, Pageable pageable) {
        return notificationRepository.findUnreadForUser(userId, type, pageable).map(NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(Long userId) {
        return new UnreadCountResponse(notificationRepository.countByRecipientUserIdAndReadFalse(userId));
    }

    @Transactional(readOnly = true)
    public NotificationResponse getForUser(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findByIdAndRecipientUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", notificationId));
        return NotificationResponse.from(notification);
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findByIdAndRecipientUserId(notificationId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification", notificationId));
        notification.markRead();
        return NotificationResponse.from(notificationRepository.save(notification));
    }

    @Transactional
    public int markAllRead(Long userId) {
        return notificationRepository.markAllReadForUser(userId, Instant.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createIfNotDuplicate(NotificationEvent event) {
        if (event.recipientUserId() == null) {
            return;
        }
        if (event.dedupKey() != null && notificationRepository.existsByDedupKey(event.dedupKey())) {
            return;
        }
        notificationRepository.save(new Notification(
                event.recipientUserId(),
                event.notificationType(),
                event.title(),
                event.message(),
                event.relatedEntityType(),
                event.relatedEntityId(),
                event.dedupKey()
        ));
    }
}
