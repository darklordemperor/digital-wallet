package com.example.wallet.notification.adapter.in.web;

import com.example.wallet.notification.application.port.out.MockMailboxRepository;
import com.example.wallet.notification.domain.model.MockEmail;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mock mailbox: emails the app "sent" to the signed-in user (no real email is sent). Lets the user read transfer
 * codes in this simulation; a real deployment would deliver them out of band instead.
 */
@RestController
@RequestMapping("/api/v1/mailbox")
@Tag(name = "Mock mailbox", description = "Simulated emails sent to the signed-in user")
public class MailboxController {

    private final MockMailboxRepository mailbox;

    public MailboxController(MockMailboxRepository mailbox) {
        this.mailbox = mailbox;
    }

    @GetMapping
    @Operation(summary = "Latest simulated emails for me, newest first (max 50)")
    public List<MailResponse> list(
            @AuthenticationPrincipal AuthenticatedUser user, @RequestParam(defaultValue = "20") int limit) {
        return mailbox.findRecent(user.userId(), Math.clamp(limit, 1, 50)).stream()
                .map(MailResponse::from)
                .toList();
    }

    public record MailResponse(UUID id, String to, String subject, String body, Instant sentAt) {

        static MailResponse from(MockEmail email) {
            return new MailResponse(email.id(), email.toEmail(), email.subject(), email.body(), email.createdAt());
        }
    }
}
