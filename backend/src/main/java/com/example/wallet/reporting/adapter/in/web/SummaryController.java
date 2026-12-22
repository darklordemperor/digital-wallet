package com.example.wallet.reporting.adapter.in.web;

import com.example.wallet.reporting.application.usecase.GetDailySummaryUseCase;
import com.example.wallet.reporting.application.usecase.MonthlySummaryUseCase;
import com.example.wallet.reporting.domain.model.DailySummaryPoint;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/summaries")
@Validated
@Tag(name = "Summaries", description = "Daily in/out transfer summaries powered by Kafka consumers")
public class SummaryController {

    private final GetDailySummaryUseCase getDailySummaryUseCase;
    private final MonthlySummaryUseCase monthlySummaryUseCase;

    public SummaryController(
            GetDailySummaryUseCase getDailySummaryUseCase, MonthlySummaryUseCase monthlySummaryUseCase) {
        this.getDailySummaryUseCase = getDailySummaryUseCase;
        this.monthlySummaryUseCase = monthlySummaryUseCase;
    }

    @GetMapping("/monthly")
    @Operation(
            summary = "Ledger totals of one closed Bangkok month (cached report)",
            description = "month=yyyy-MM, before the current month in Asia/Bangkok. A report only: balances and "
                    + "transfer limits are always read live.")
    public MonthlySummary getMonthlySummary(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser, @RequestParam YearMonth month) {
        return monthlySummaryUseCase.get(authenticatedUser.userId(), month);
    }

    @PostMapping("/monthly/refresh")
    @Operation(summary = "Recompute one closed month's summary from the ledger and replace the cached copy")
    public MonthlySummary refreshMonthlySummary(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser, @RequestParam YearMonth month) {
        return monthlySummaryUseCase.refresh(authenticatedUser.userId(), month);
    }

    @GetMapping("/daily")
    @Operation(summary = "Get daily transfer in/out totals for the last N days")
    public DailySummaryResponse getDailySummary(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(defaultValue = "7") @Min(1) @Max(30) int days) {
        List<DailySummaryItem> items = getDailySummaryUseCase.execute(authenticatedUser.userId(), days).stream()
                .map(DailySummaryItem::from)
                .toList();
        return new DailySummaryResponse(days, items);
    }

    public record DailySummaryItem(LocalDate date, BigDecimal totalIn, BigDecimal totalOut, int transferCount) {

        static DailySummaryItem from(DailySummaryPoint point) {
            return new DailySummaryItem(point.date(), point.totalIn(), point.totalOut(), point.transferCount());
        }
    }

    public record DailySummaryResponse(int days, List<DailySummaryItem> items) {}
}
