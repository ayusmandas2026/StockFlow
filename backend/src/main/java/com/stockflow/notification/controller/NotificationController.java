package com.stockflow.notification.controller;

import com.stockflow.common.api.ApiResponse;
import com.stockflow.common.api.PageResponse;
import com.stockflow.notification.dto.NotificationResponse;
import com.stockflow.notification.dto.UnreadCountResponse;
import com.stockflow.notification.entity.NotificationType;
import com.stockflow.notification.service.NotificationService;
import com.stockflow.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "Private per-user internal notifications")
@SecurityRequirement(name = "bearerAuth")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "List notifications for the currently authenticated user")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> listNotifications(
            @RequestParam(required = false) NotificationType type,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                PageResponse.from(notificationService.listForUser(principal.getId(), type, pageable))
        ));
    }

    @GetMapping("/unread")
    @Operation(summary = "List unread notifications for the currently authenticated user")
    public ResponseEntity<ApiResponse<PageResponse<NotificationResponse>>> listUnread(
            @RequestParam(required = false) NotificationType type,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                PageResponse.from(notificationService.listUnreadForUser(principal.getId(), type, pageable))
        ));
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Get unread notification count for the currently authenticated user")
    public ResponseEntity<ApiResponse<UnreadCountResponse>> unreadCount(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(notificationService.unreadCount(principal.getId())));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a notification by ID (scoped strictly to current user)")
    public ResponseEntity<ApiResponse<NotificationResponse>> getNotification(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(notificationService.getForUser(id, principal.getId())));
    }

    @PatchMapping("/{id}/read")
    @Operation(summary = "Mark a notification as read (scoped strictly to current user)")
    public ResponseEntity<ApiResponse<NotificationResponse>> markRead(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(
                ApiResponse.ok("Notification marked as read", notificationService.markRead(id, principal.getId()))
        );
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark all notifications as read for the currently authenticated user")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> markAllRead(
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        int updated = notificationService.markAllRead(principal.getId());
        return ResponseEntity.ok(ApiResponse.ok("Notifications marked as read", Map.of("updated", updated)));
    }
}
