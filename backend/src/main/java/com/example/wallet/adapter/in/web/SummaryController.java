package com.example.wallet.adapter.in.web;

import com.example.wallet.application.usecase.GetDailySummaryUseCase;
import com.example.wallet.domain.model.AuthenticatedUser;
import com.example.wallet.domain.model.DailySummaryPoint;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/summaries")
@Validated
@Tag(name = "Summaries", description = "Daily in/out transfer summaries powered by Kafka consumers")
public class SummaryController {

    private final GetDailySummaryUseCase getDailySummaryUseCase;

    public SummaryController(GetDailySummaryUseCase getDailySummaryUseCase) {
        this.getDailySummaryUseCase = getDailySummaryUseCase;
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
