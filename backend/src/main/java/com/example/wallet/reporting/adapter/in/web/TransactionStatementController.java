package com.example.wallet.reporting.adapter.in.web;

import com.example.wallet.ledger.application.usecase.GetTransactionHistoryUseCase;
import com.example.wallet.ledger.domain.model.TransactionItem;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Statement PDF rendered on request. Keeps its original URL under transactions; stored statements are served by
 * {@link StatementController}.
 */
@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Wallet transaction history with filtering and pagination")
public class TransactionStatementController {

    private final GetTransactionHistoryUseCase getTransactionHistoryUseCase;

    public TransactionStatementController(GetTransactionHistoryUseCase getTransactionHistoryUseCase) {
        this.getTransactionHistoryUseCase = getTransactionHistoryUseCase;
    }

    @GetMapping("/statement.pdf")
    @Operation(summary = "Download a monthly account statement as PDF (YYYY-MM, Asia/Bangkok)")
    public ResponseEntity<byte[]> exportStatementPdf(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) String month) {
        ZoneId bangkok = ZoneId.of("Asia/Bangkok");
        YearMonth targetMonth;
        if (month == null || month.isBlank()) {
            targetMonth = YearMonth.now(bangkok);
        } else {
            try {
                targetMonth = YearMonth.parse(month.trim());
            } catch (DateTimeParseException ex) {
                throw new InvalidInputException("Month must be formatted as YYYY-MM.");
            }
        }
        Instant from = targetMonth.atDay(1).atStartOfDay(bangkok).toInstant();
        Instant to = targetMonth
                .atEndOfMonth()
                .plusDays(1)
                .atStartOfDay(bangkok)
                .toInstant()
                .minusNanos(1);

        List<TransactionItem> rows = new ArrayList<>();
        getTransactionHistoryUseCase.export(authenticatedUser.userId(), from, to, null, rows::add);
        byte[] pdf = StatementPdfWriter.generate(authenticatedUser.email(), targetMonth, rows);

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("statement-" + targetMonth + ".pdf", StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(pdf);
    }
}
