package com.example.wallet.admin.adapter.in.web;

import com.example.wallet.admin.application.usecase.AdminQueryUseCase;
import com.example.wallet.admin.domain.model.AdminTransactionView;
import com.example.wallet.admin.domain.model.AdminWalletView;
import com.example.wallet.audit.application.usecase.AuditChainUseCase;
import com.example.wallet.audit.domain.model.AuditChainVerification;
import com.example.wallet.audit.domain.model.AuditLogView;
import com.example.wallet.ledger.application.usecase.ChangeWalletStatusUseCase;
import com.example.wallet.ledger.application.usecase.ReconcileLedgerUseCase;
import com.example.wallet.ledger.domain.model.ReconciliationReport;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.payment.application.usecase.CardTopupUseCase;
import com.example.wallet.payment.domain.model.WebhookDelivery;
import com.example.wallet.reporting.application.usecase.MonthlySummaryCache;
import com.example.wallet.risk.application.usecase.RiskAlertUseCase;
import com.example.wallet.risk.domain.model.RiskAlert;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.shared.domain.model.PagedResult;
import com.example.wallet.transfer.adapter.in.web.DailyLimitResponse;
import com.example.wallet.transfer.application.usecase.DailyLimitUseCase;
import com.example.wallet.transfer.application.usecase.ReverseTransferUseCase;
import com.example.wallet.transfer.domain.model.TransferReversal;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin console API. Access is restricted to {@code ROLE_ADMIN} in {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/v1/admin")
@Validated
@Tag(name = "Admin", description = "Wallet freeze/unfreeze and audit log browsing (ADMIN role only)")
public class AdminController {

    private final AdminQueryUseCase adminQueryUseCase;
    private final ChangeWalletStatusUseCase changeWalletStatusUseCase;

    private final DailyLimitUseCase dailyLimitUseCase;
    private final ReconcileLedgerUseCase reconcileLedgerUseCase;
    private final ReverseTransferUseCase reverseTransferUseCase;
    private final CardTopupUseCase cardTopupUseCase;
    private final RiskAlertUseCase riskAlertUseCase;
    private final AuditChainUseCase auditChainUseCase;
    private final MonthlySummaryCache monthlySummaryCache;

    public AdminController(
            AdminQueryUseCase adminQueryUseCase,
            ChangeWalletStatusUseCase changeWalletStatusUseCase,
            DailyLimitUseCase dailyLimitUseCase,
            ReconcileLedgerUseCase reconcileLedgerUseCase,
            ReverseTransferUseCase reverseTransferUseCase,
            CardTopupUseCase cardTopupUseCase,
            RiskAlertUseCase riskAlertUseCase,
            AuditChainUseCase auditChainUseCase,
            MonthlySummaryCache monthlySummaryCache) {
        this.reverseTransferUseCase = reverseTransferUseCase;
        this.reconcileLedgerUseCase = reconcileLedgerUseCase;
        this.adminQueryUseCase = adminQueryUseCase;
        this.changeWalletStatusUseCase = changeWalletStatusUseCase;
        this.dailyLimitUseCase = dailyLimitUseCase;
        this.cardTopupUseCase = cardTopupUseCase;
        this.riskAlertUseCase = riskAlertUseCase;
        this.auditChainUseCase = auditChainUseCase;
        this.monthlySummaryCache = monthlySummaryCache;
    }

    @DeleteMapping("/caches/monthly-summary")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Drop all cached monthly summaries (e.g. after a database restore)")
    public void evictMonthlySummaries() {
        monthlySummaryCache.evictAll();
    }

    @PostMapping("/transfers/{transferId}/reversal")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reverse a completed transfer with compensating ledger entries (idempotent per key)")
    public ReversalResponse reverseTransfer(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID transferId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody ReversalRequest request) {
        TransferReversal reversal = reverseTransferUseCase.execute(
                admin.userId(),
                transferId,
                request.reason(),
                idempotencyKey,
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
        return new ReversalResponse(
                reversal.id(), reversal.transferId(), reversal.amount(), reversal.reason(), reversal.createdAt());
    }

    public record ReversalRequest(@NotBlank @Size(max = 255) String reason) {}

    public record ReversalResponse(
            UUID reversalId, UUID transferId, BigDecimal amount, String reason, Instant createdAt) {}

    @PostMapping("/reconciliation")
    @Operation(summary = "Run the ledger reconciliation now (read-only) and return the report")
    public ReconciliationReport runReconciliation() {
        return reconcileLedgerUseCase.run();
    }

    @PutMapping("/wallets/{walletId}/daily-limit")
    @Operation(summary = "Set (or clear with null) a wallet's daily transfer limit; writes WALLET_DAILY_LIMIT_CHANGED")
    public DailyLimitResponse changeDailyLimit(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID walletId,
            @Valid @RequestBody ChangeDailyLimitRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        return DailyLimitResponse.from(dailyLimitUseCase.set(
                admin.userId(), walletId, request.dailyLimit(), request.reason().trim(), requestId));
    }

    public record ChangeDailyLimitRequest(
            @DecimalMin("0.01") @Digits(integer = 17, fraction = 2)
            BigDecimal dailyLimit,

            @NotBlank @Size(max = 255) String reason) {}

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

    @GetMapping("/transactions")
    @Operation(summary = "Monitor all customer transactions across the platform, newest first")
    public PageResponse<AdminTransactionView> listTransactions(
            @RequestParam(required = false) @Size(max = 255) String email,
            @RequestParam(required = false) @Size(max = 30) String type,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagedResult<AdminTransactionView> result = adminQueryUseCase.listTransactions(email, type, page, size);
        return PageResponse.of(result, item -> item);
    }

    @GetMapping("/webhooks")
    @Operation(summary = "List recent payment gateway webhook deliveries")
    public PageResponse<WebhookDelivery> listWebhookDeliveries(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(cardTopupUseCase.listWebhookDeliveries(page, size), item -> item);
    }

    @PostMapping("/webhooks/{deliveryId}/retry")
    @Operation(summary = "Re-sign and idempotently replay a webhook delivery")
    public WebhookDelivery retryWebhookDelivery(@PathVariable UUID deliveryId) {
        return cardTopupUseCase.retryWebhookDelivery(deliveryId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @GetMapping("/risk-alerts")
    @Operation(summary = "List fraud and velocity risk alerts (filter by OPEN, DISMISSED, ACTIONED)")
    public PageResponse<RiskAlert> listRiskAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(riskAlertUseCase.list(status, page, size), item -> item);
    }

    @PostMapping("/risk-alerts/{alertId}/dismiss")
    @Operation(summary = "Dismiss an open risk alert")
    public RiskAlert dismissRiskAlert(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable UUID alertId) {
        return riskAlertUseCase.dismiss(admin.userId(), alertId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @PostMapping("/risk-alerts/{alertId}/freeze")
    @Operation(summary = "Freeze the flagged wallet directly from a risk alert")
    public RiskAlert freezeFromRiskAlert(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable UUID alertId) {
        return riskAlertUseCase.freezeFromAlert(admin.userId(), alertId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @PostMapping("/audit-chain/verify")
    @Operation(
            summary = "Seal pending audit rows, then verify the tamper-evident audit hash chain",
            description = "Walks every sealed row in one snapshot and reports the first broken link, if any.")
    public AuditChainVerification verifyAuditChain() {
        auditChainUseCase.sealPending(Integer.MAX_VALUE);
        return auditChainUseCase.verify();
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
            BigDecimal dailyTransferLimit,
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
                    v.dailyTransferLimit(),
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
            // Raw JSON is written as a nested object, so document it as one (not as a string).
            @Schema(
                    types = {"object"},
                    description = "Action-specific metadata (JSON object)")
            @JsonRawValue
            String metadata,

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
