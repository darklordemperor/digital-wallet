package com.example.wallet.adapter.in.web;

import com.example.wallet.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications", description = "Real-time transfer notifications via SSE")
public class NotificationController {

    private final SseNotificationHub notificationHub;

    public NotificationController(SseNotificationHub notificationHub) {
        this.notificationHub = notificationHub;
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "Subscribe to live transfer notifications for the authenticated user")
    public SseEmitter stream(@AuthenticationPrincipal AuthenticatedUser authenticatedUser) {
        return notificationHub.register(authenticatedUser.userId());
    }
}
