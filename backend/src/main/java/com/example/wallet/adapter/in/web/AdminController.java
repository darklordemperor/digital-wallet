package com.example.wallet.adapter.in.web;

import com.example.wallet.application.usecase.AdminQueryUseCase;
import com.example.wallet.application.usecase.ChangeWalletStatusUseCase;
import com.example.wallet.config.RequestIdFilter;
import com.example.wallet.domain.model.AdminWalletView;
import com.example.wallet.domain.model.AuditLogView;
import com.example.wallet.domain.model.AuthenticatedUser;
import com.example.wallet.domain.model.PagedResult;
import com.example.wallet.domain.model.Wallet;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Admin console API. Access is restricted to {@code ROLE_ADMIN} in {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/v1/admin")
@Validated
@Tag(name = "Admin", description = "Wallet freeze/unfreeze and audit log browsing (ADMIN role only)")
public class AdminController {

    private final AdminQueryUseCase adminQueryUseCase;
    private final ChangeWalletStatusUseCase changeWalletStatusUseCase;

    public AdminController(AdminQueryUseCase adminQueryUseCase, ChangeWalletStatusUseCase changeWalletStatusUseCase) {
        this.adminQueryUseCase = adminQueryUseCase;
        this.changeWalletStatusUseCase = changeWalletStatusUseCase;
    }

    @GetMapping("/wallets")
    @Operation(summary = "List wallets with owner, filtered by email substring and status")
    public PageResponse<AdminWalletResponse> listWallets(
            @RequestParam(required = false) @Size(max = 255) String email,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagedResult<AdminWalletView> result = adminQueryUseCase.listWallets(email, status, page, size);
        return PageResponse.of(result, AdminWalletResponse::from);
    }

    @PatchMapping("/wallets/{walletId}/status")
    @Operation(summary = "Freeze or unfreeze a wallet (idempotent); writes WALLET_FROZEN / WALLET_UNFROZEN audit")
    public WalletStatusResponse changeStatus(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID walletId,
            @Valid @RequestBody ChangeStatusRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        Wallet wallet = changeWalletStatusUseCase.execute(
                admin.userId(), walletId, request.status(), request.reason().trim(), requestId);
        return new WalletStatusResponse(wallet.id(), wallet.status(), wallet.updatedAt());
    }

    @GetMapping("/audit-logs")
    @Operation(summary = "Browse audit logs newest first, filtered by action, entity id, and time range")
    public PageResponse<AuditLogResponse> listAuditLogs(
            @RequestParam(required = false) @Size(max = 50) String action,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagedResult<AuditLogView> result = adminQueryUseCase.listAuditLogs(action, entityId, from, to, page, size);
        return PageResponse.of(result, AuditLogResponse::from);
    }

    public record ChangeStatusRequest(
            @NotBlank @Pattern(regexp = "ACTIVE|FROZEN", message = "must be ACTIVE or FROZEN")
            String status,

            @NotBlank @Size(max = 255) String reason) {}

    public record WalletStatusResponse(UUID walletId, String status, Instant updatedAt) {}

    public record AdminWalletResponse(
            UUID walletId,
            UUID userId,
            String email,
            String fullName,
            String role,
            BigDecimal balance,
            String currency,
            String status,
            Instant updatedAt) {

        static AdminWalletResponse from(AdminWalletView v) {
            return new AdminWalletResponse(
                    v.walletId(),
                    v.userId(),
                    v.email(),
                    v.fullName(),
                    v.role(),
                    v.balance(),
                    v.currency(),
                    v.status(),
                    v.updatedAt());
        }
    }

    public record AuditLogResponse(
            UUID id,
            UUID actorUserId,
            String actorEmail,
            String action,
            String entityType,
            UUID entityId,
            String requestId,
            @JsonRawValue String metadata,
            Instant createdAt) {

        static AuditLogResponse from(AuditLogView v) {
            return new AuditLogResponse(
                    v.id(),
                    v.actorUserId(),
                    v.actorEmail(),
                    v.action(),
                    v.entityType(),
                    v.entityId(),
                    v.requestId(),
                    v.metadataJson(),
                    v.createdAt());
        }
    }

    public record PageResponse<T>(List<T> items, int page, int size, long totalElements, int totalPages) {

        static <S, T> PageResponse<T> of(PagedResult<S> result, java.util.function.Function<S, T> mapper) {
            return new PageResponse<>(
                    result.items().stream().map(mapper).toList(),
                    result.page(),
                    result.size(),
                    result.totalElements(),
                    result.totalPages());
        }
    }
}
