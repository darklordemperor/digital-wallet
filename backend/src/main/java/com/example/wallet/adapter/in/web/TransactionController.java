package com.example.wallet.adapter.in.web;

import com.example.wallet.application.usecase.GetTransactionHistoryUseCase;
import com.example.wallet.domain.model.TransactionItem;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import com.example.wallet.shared.domain.model.CursorPage;
import com.example.wallet.shared.domain.model.PagedResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
        List<TransactionItemResponse> items =
                result.items().stream().map(TransactionController::toResponse).toList();
        return new TransactionPageResponse(
                items, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @GetMapping("/feed")
    @Operation(
            summary = "Keyset (cursor) page of wallet transactions, newest first",
            description = "Pass nextCursor from the previous response to get older rows. Unlike page/size, "
                    + "pages do not shift or repeat rows when new transactions arrive, and cost the same at any depth.")
    public TransactionFeedResponse feed(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        CursorPage<TransactionItem> page =
                getTransactionHistoryUseCase.feed(authenticatedUser.userId(), from, to, type, cursor, limit);
        return new TransactionFeedResponse(
                page.items().stream().map(TransactionController::toResponse).toList(),
                page.nextCursor(),
                page.hasMore());
    }

    private static TransactionItemResponse toResponse(TransactionItem item) {
        return new TransactionItemResponse(
                item.id(),
                item.entryType(),
                item.direction(),
                item.amount(),
                item.balanceAfter(),
                item.counterpartyEmail(),
                item.referenceId(),
                item.note(),
                item.createdAt());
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

    @GetMapping("/export.csv")
    @Operation(
            summary = "Download transactions as CSV (same filters as the list, all pages, newest first, max "
                    + GetTransactionHistoryUseCase.MAX_EXPORT_ROWS + " rows)")
    public void exportCsv(
            @AuthenticationPrincipal AuthenticatedUser authenticatedUser,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(required = false) String type,
            HttpServletResponse response)
            throws IOException {
        CsvResponse csv = new CsvResponse(response);
        getTransactionHistoryUseCase.export(authenticatedUser.userId(), from, to, type, csv);
        // No rows: still return a valid file with just the header.
        csv.start();
        response.flushBuffer();
    }

    /**
     * Commits CSV headers only when the first row arrives, so validation errors raised before streaming
     * still produce a normal ProblemDetail response.
     */
    private static final class CsvResponse implements Consumer<TransactionItem> {
        private final HttpServletResponse response;
        private TransactionCsvWriter writer;

        CsvResponse(HttpServletResponse response) {
            this.response = response;
        }

        void start() {
            if (writer != null) {
                return;
            }
            response.setStatus(HttpServletResponse.SC_OK);
            response.setContentType("text/csv");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            String filename = "transactions-" + LocalDate.now(ZoneOffset.UTC) + ".csv";
            response.setHeader(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.attachment().filename(filename).build().toString());
            try {
                PrintWriter out = response.getWriter();
                out.write('﻿'); // UTF-8 BOM so Excel shows Thai text correctly.
                writer = new TransactionCsvWriter(out);
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
            writer.writeHeader();
        }

        @Override
        public void accept(TransactionItem item) {
            start();
            writer.accept(item);
        }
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

    public record TransactionFeedResponse(List<TransactionItemResponse> items, String nextCursor, boolean hasMore) {}
}
