package com.example.wallet.reporting.adapter.in.web;

import com.example.wallet.audit.application.port.out.AuditLogRepository;
import com.example.wallet.audit.domain.model.AuditLog;
import com.example.wallet.reporting.adapter.in.batch.MonthlyStatementJobConfig;
import com.example.wallet.reporting.adapter.in.batch.StatementJobRunner;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.model.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Job history and manual run / retry of the monthly statement job (ADMIN only via /api/v1/admin/**). */
@RestController
@RequestMapping("/api/v1/admin/statement-jobs")
@Tag(name = "Admin", description = "Wallet freeze/unfreeze and audit log browsing (ADMIN role only)")
public class StatementJobAdminController {

    private final StatementJobRunner runner;
    private final AuditLogRepository auditLogRepository;

    public StatementJobAdminController(StatementJobRunner runner, AuditLogRepository auditLogRepository) {
        this.runner = runner;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    @Operation(summary = "Latest run of the monthly statement job per month")
    public List<StatementJobResponse> history() {
        return runner.recentRuns(24).stream().map(StatementJobResponse::from).toList();
    }

    @PostMapping
    @Operation(
            summary = "Run the statement job for a closed month, or resume it from its checkpoint after a failure",
            description = "Runs synchronously. A month that already completed is not run again.")
    public StatementJobResponse run(@AuthenticationPrincipal AuthenticatedUser admin, @RequestParam YearMonth month) {
        auditLogRepository.insert(new AuditLog(
                admin.userId(),
                "STATEMENT_JOB_RUN",
                "STATEMENT_JOB",
                UUID.nameUUIDFromBytes(("statement-job:" + month).getBytes(StandardCharsets.UTF_8)),
                MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY),
                "{\"month\":\"" + month + "\"}"));
        return StatementJobResponse.from(runner.run(month));
    }

    public record StatementJobResponse(
            long executionId,
            String month,
            String status,
            LocalDateTime startTime,
            LocalDateTime endTime,
            long statementsWritten,
            String exitDescription) {

        static StatementJobResponse from(JobExecution execution) {
            String description = execution.getExitStatus().getExitDescription();
            return new StatementJobResponse(
                    execution.getId(),
                    execution.getJobParameters().getString(MonthlyStatementJobConfig.MONTH_PARAMETER),
                    execution.getStatus().name(),
                    execution.getStartTime(),
                    execution.getEndTime(),
                    execution.getStepExecutions().stream()
                            .mapToLong(StepExecution::getWriteCount)
                            .sum(),
                    // First line only: no stack traces in the API.
                    description == null || description.isBlank()
                            ? null
                            : description.lines().findFirst().orElse(null));
        }
    }
}
