package com.example.wallet.adapter.in.web;

import com.example.wallet.application.usecase.GetTransactionHistoryUseCase;
import com.example.wallet.domain.model.AuthenticatedUser;
import com.example.wallet.domain.model.PagedResult;
import com.example.wallet.domain.model.TransactionItem;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
@Validated
@Tag(name = "Transactions", description = "Wallet transaction history with filtering and pagination")
public class TransactionController {

    private final GetTransactionHistoryUseCase getTransactionHistoryUseCase;

    public TransactionController(GetTransactionHistoryUseCase getTransactionHistoryUseCase) {
        this.getTransactionHistoryUseCase = getTransactionHistoryUseCase;
    }

    @GetMapping
    @Operation(summary = "List wallet transactions with optional date range, type filter, and pagination")
    public TransactionPageResponse listTransactions(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String type,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PagedResult<TransactionItem> result =
                getTransactionHistoryUseCase.execute(authenticatedUser.userId(), from, to, type, page, size);
        List<TransactionItemResponse> items = result.items().stream()
                .map(item -> new TransactionItemResponse(
                        item.id(),
                        item.entryType(),
                        item.direction(),
                        item.amount(),
                        item.balanceAfter(),
                        item.counterpartyEmail(),
                        item.referenceId(),
                        item.note(),
                        item.createdAt()))
                .toList();
        return new TransactionPageResponse(
                items, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    public record TransactionItemResponse(
            UUID id,
            String entryType,
            String direction,
            BigDecimal amount,
            BigDecimal balanceAfter,
            String counterpartyEmail,
            UUID referenceId,
            String note,
            Instant createdAt) {}

    public record TransactionPageResponse(
            List<TransactionItemResponse> items, int page, int size, long totalElements, int totalPages) {}
}
