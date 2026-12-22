package com.example.wallet.notification.adapter.in.web;

import com.example.wallet.notification.application.usecase.NotificationsUseCase;
import com.example.wallet.notification.domain.model.Notification;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "In-app inbox and real-time notifications via SSE")
public class NotificationController {

    private final SseNotificationHub notificationHub;
    private final NotificationsUseCase notificationsUseCase;

    public NotificationController(SseNotificationHub notificationHub, NotificationsUseCase notificationsUseCase) {
        this.notificationHub = notificationHub;
        this.notificationsUseCase = notificationsUseCase;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to live transfer notifications for the authenticated user")
    public SseEmitter stream(@AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return notificationHub.register(authenticatedUser.userId());
    }

    @GetMapping
    @Operation(summary = "Most recent notifications, newest first (max 50)")
    public List<NotificationResponse> list(
            @AuthenticationPrincipal AuthenticatedUser user, @RequestParam(defaultValue = "20") int limit) {
        return notificationsUseCase.recent(user.userId(), limit).stream()
                .map(NotificationResponse::from)
                .toList();
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Number of unread notifications")
    public UnreadCountResponse unreadCount(@AuthenticationPrincipal AuthenticatedUser user) {
        return new UnreadCountResponse(notificationsUseCase.unreadCount(user.userId()));
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark one notification as read (idempotent)")
    public void markRead(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        notificationsUseCase.markRead(user.userId(), id);
    }

    @PostMapping("/read-all")
    @Operation(summary = "Mark every notification as read")
    public MarkAllReadResponse markAllRead(@AuthenticationPrincipal AuthenticatedUser user) {
        return new MarkAllReadResponse(notificationsUseCase.markAllRead(user.userId()));
    }

    public record NotificationResponse(
            UUID id, String type, String title, String body, UUID referenceId, boolean read, Instant createdAt) {

        static NotificationResponse from(Notification n) {
            return new NotificationResponse(
                    n.id(), n.type(), n.title(), n.body(), n.referenceId(), n.isRead(), n.createdAt());
        }
    }

    public record UnreadCountResponse(long unread) {}

    public record MarkAllReadResponse(int updated) {}
}
