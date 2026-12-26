package com.example.wallet.admin.adapter.in.web;

import com.example.wallet.admin.application.usecase.AdminQueryUseCase;
import com.example.wallet.admin.domain.model.AdminTransactionView;
import com.example.wallet.admin.domain.model.AdminWalletView;
import com.example.wallet.admin.domain.model.AuditLogView;
import com.example.wallet.audit.api.AuditArchive;
import com.example.wallet.audit.api.AuditChain;
import com.example.wallet.audit.api.AuditChainVerification;
import com.example.wallet.ledger.api.LedgerReconciliation;
import com.example.wallet.ledger.api.ReconciliationReport;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.api.WalletStatusControl;
import com.example.wallet.payment.api.WebhookDeliveries;
import com.example.wallet.payment.api.WebhookDelivery;
import com.example.wallet.reporting.api.MonthlySummaryEviction;
import com.example.wallet.risk.api.RiskAlert;
import com.example.wallet.risk.api.RiskAlerts;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.shared.domain.model.PagedResult;
import com.example.wallet.transfer.api.DailyLimitResponse;
import com.example.wallet.transfer.api.DailyLimits;
import com.example.wallet.transfer.api.TransferReversal;
import com.example.wallet.transfer.api.TransferReversals;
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
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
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
    private final WalletStatusControl walletStatusControl;

    private final DailyLimits dailyLimits;
    private final LedgerReconciliation ledgerReconciliation;
    private final TransferReversals transferReversals;
    private final WebhookDeliveries webhookDeliveries;
    private final RiskAlerts riskAlerts;
    private final AuditChain auditChain;
    private final AuditArchive auditArchive;
    private final MonthlySummaryEviction monthlySummaryEviction;

    public AdminController(
            AdminQueryUseCase adminQueryUseCase,
            WalletStatusControl walletStatusControl,
            DailyLimits dailyLimits,
            LedgerReconciliation ledgerReconciliation,
            TransferReversals transferReversals,
            WebhookDeliveries webhookDeliveries,
            RiskAlerts riskAlerts,
            AuditChain auditChain,
            AuditArchive auditArchive,
            MonthlySummaryEviction monthlySummaryEviction) {
        this.transferReversals = transferReversals;
        this.ledgerReconciliation = ledgerReconciliation;
        this.adminQueryUseCase = adminQueryUseCase;
        this.walletStatusControl = walletStatusControl;
        this.dailyLimits = dailyLimits;
        this.webhookDeliveries = webhookDeliveries;
        this.riskAlerts = riskAlerts;
        this.auditChain = auditChain;
        this.auditArchive = auditArchive;
        this.monthlySummaryEviction = monthlySummaryEviction;
    }

    @DeleteMapping("/caches/monthly-summary")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Drop all cached monthly summaries (e.g. after a database restore)")
    public void evictMonthlySummaries() {
        monthlySummaryEviction.evictAll();
    }

    @PostMapping("/transfers/{transferId}/reversal")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reverse a completed transfer with compensating ledger entries (idempotent per key)")
    public ReversalResponse reverseTransfer(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID transferId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 128) String idempotencyKey,
            @Valid @RequestBody ReversalRequest request) {
        TransferReversal reversal = transferReversals.reverse(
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
        return ledgerReconciliation.run();
    }

    @PutMapping("/wallets/{walletId}/daily-limit")
    @Operation(summary = "Set (or clear with null) a wallet's daily transfer limit; writes WALLET_DAILY_LIMIT_CHANGED")
    public DailyLimitResponse changeDailyLimit(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable UUID walletId,
            @Valid @RequestBody ChangeDailyLimitRequest request) {
        String requestId = MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY);
        return DailyLimitResponse.from(dailyLimits.set(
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
        Wallet wallet = walletStatusControl.changeStatus(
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
        return PageResponse.of(webhookDeliveries.listWebhookDeliveries(page, size), item -> item);
    }

    @PostMapping("/webhooks/{deliveryId}/retry")
    @Operation(summary = "Re-sign and idempotently replay a webhook delivery")
    public WebhookDelivery retryWebhookDelivery(@PathVariable UUID deliveryId) {
        return webhookDeliveries.retryWebhookDelivery(deliveryId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @GetMapping("/risk-alerts")
    @Operation(summary = "List fraud and velocity risk alerts (filter by OPEN, DISMISSED, ACTIONED)")
    public PageResponse<RiskAlert> listRiskAlerts(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(riskAlerts.list(status, page, size), item -> item);
    }

    @PostMapping("/risk-alerts/{alertId}/dismiss")
    @Operation(summary = "Dismiss an open risk alert")
    public RiskAlert dismissRiskAlert(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable UUID alertId) {
        return riskAlerts.dismiss(admin.userId(), alertId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @PostMapping("/risk-alerts/{alertId}/freeze")
    @Operation(summary = "Freeze the flagged wallet directly from a risk alert")
    public RiskAlert freezeFromRiskAlert(@AuthenticationPrincipal AuthenticatedUser admin, @PathVariable UUID alertId) {
        return riskAlerts.freezeFromAlert(admin.userId(), alertId, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }

    @PostMapping("/audit-chain/verify")
    @Operation(
            summary = "Seal pending audit rows, then verify the tamper-evident audit hash chain",
            description = "Walks every sealed row in one snapshot and reports the first broken link, if any.")
    public AuditChainVerification verifyAuditChain() {
        auditChain.sealPending(Integer.MAX_VALUE);
        return auditChain.verify();
    }

    @GetMapping("/audit-archives")
    @Operation(summary = "Months of the audit log that were moved to object storage")
    public List<AuditArchive.ArchiveMonth> listAuditArchives() {
        return auditArchive.months();
    }

    @GetMapping("/audit-archives/{month}")
    @Operation(
            summary = "Read an archived month (yyyy-MM), newest rows first",
            description = "Checks the whole file and every row's hash first. If anything was changed, intact is false.")
    public AuditArchive.ArchiveContent readAuditArchive(
            @PathVariable YearMonth month,
            @RequestParam(required = false) UUID entityId,
            @RequestParam(defaultValue = "100") @Min(1) @Max(1000) int limit)
            throws IOException {
        return auditArchive.read(month, entityId, limit);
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
