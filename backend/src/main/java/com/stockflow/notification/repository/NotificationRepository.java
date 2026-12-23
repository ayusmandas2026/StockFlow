package com.stockflow.notification.repository;

import com.stockflow.notification.entity.Notification;
import com.stockflow.notification.entity.NotificationType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByDedupKey(String dedupKey);

    Optional<Notification> findByIdAndRecipientUserId(Long id, Long recipientUserId);

    long countByRecipientUserIdAndReadFalse(Long recipientUserId);

    @Query("""
            SELECT n FROM Notification n
            WHERE n.recipientUserId = :recipientUserId
              AND (:type IS NULL OR n.notificationType = :type)
            """)
    Page<Notification> findForUser(
            @Param("recipientUserId") Long recipientUserId,
            @Param("type") NotificationType type,
            Pageable pageable
    );

    @Query("""
            SELECT n FROM Notification n
            WHERE n.recipientUserId = :recipientUserId
              AND n.read = FALSE
              AND (:type IS NULL OR n.notificationType = :type)
            """)
    Page<Notification> findUnreadForUser(
            @Param("recipientUserId") Long recipientUserId,
            @Param("type") NotificationType type,
            Pageable pageable
    );

    @Modifying
    @Query("""
            UPDATE Notification n
            SET n.read = TRUE, n.readAt = :readAt
            WHERE n.recipientUserId = :recipientUserId AND n.read = FALSE
            """)
    int markAllReadForUser(
            @Param("recipientUserId") Long recipientUserId,
            @Param("readAt") Instant readAt
    );
}
