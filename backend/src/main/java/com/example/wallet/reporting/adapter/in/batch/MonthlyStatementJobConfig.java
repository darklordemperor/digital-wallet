package com.example.wallet.reporting.adapter.in.batch;

import com.example.wallet.reporting.adapter.in.web.StatementPdfWriter;
import com.example.wallet.reporting.application.usecase.MonthlyStatementService;
import com.example.wallet.reporting.domain.model.MonthlyStatement;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * MonthlyStatementJob: ItemReader (wallet ids in a fixed order) -> ItemProcessor (ledger totals + PDF) ->
 * ItemWriter (statement + notification), committed every {@value #CHUNK_SIZE} wallets. The reader saves its
 * position in the step's ExecutionContext at each commit, so a failed run restarts after the last committed
 * chunk; already written statements are also skipped by the processor (unique wallet + month).
 */
@Configuration(proxyBeanMethods = false)
public class MonthlyStatementJobConfig {

    public static final String JOB_NAME = "monthlyStatementJob";
    public static final String MONTH_PARAMETER = "month";
    static final int CHUNK_SIZE = 20;

    @Bean
    Job monthlyStatementJob(JobRepository jobRepository, Step monthlyStatementStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(monthlyStatementStep)
                .build();
    }

    @Bean
    Step monthlyStatementStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            JdbcPagingItemReader<UUID> statementWalletReader,
            ItemProcessor<UUID, MonthlyStatement> statementProcessor,
            ItemWriter<MonthlyStatement> statementWriter) {
        return new StepBuilder("monthlyStatementStep", jobRepository)
                .<UUID, MonthlyStatement>chunk(CHUNK_SIZE)
                .transactionManager(transactionManager)
                .reader(statementWalletReader)
                .processor(statementProcessor)
                .writer(statementWriter)
                // Only transient database errors (lock / statement timeout, deadlock) are retried, a few times.
                .faultTolerant()
                .retry(TransientDataAccessException.class)
                .retryLimit(3)
                .build();
    }

    @Bean
    @StepScope
    JdbcPagingItemReader<UUID> statementWalletReader(DataSource dataSource) throws Exception {
        return new JdbcPagingItemReaderBuilder<UUID>()
                .name("statementWalletReader")
                .dataSource(dataSource)
                .selectClause("SELECT id")
                .fromClause("FROM wallets")
                .sortKeys(Map.of("id", Order.ASCENDING))
                .rowMapper((rs, rowNum) -> rs.getObject("id", UUID.class))
                .pageSize(CHUNK_SIZE)
                .saveState(true)
                .build();
    }

    @Bean
    @StepScope
    ItemProcessor<UUID, MonthlyStatement> statementProcessor(
            MonthlyStatementService service,
            @Value("#{jobParameters['" + MONTH_PARAMETER + "']}") String month,
            @Value("#{stepExecution.jobExecution.id}") Long jobExecutionId) {
        BangkokMonth period = new BangkokMonth(YearMonth.parse(month));
        // Returning null filters the wallet out (already has a statement, or no entries that month).
        return walletId -> service.prepare(walletId, period)
                .map(draft -> new MonthlyStatement(
                        null,
                        draft.walletId(),
                        draft.userId(),
                        period.month(),
                        draft.summary().totalIn(),
                        draft.summary().totalOut(),
                        draft.summary().entryCount(),
                        StatementPdfWriter.generate(draft.ownerEmail(), period.month(), draft.items()),
                        jobExecutionId,
                        null))
                .orElse(null);
    }

    @Bean
    ItemWriter<MonthlyStatement> statementWriter(MonthlyStatementService service) {
        return chunk -> service.store(java.util.List.copyOf(chunk.getItems()));
    }
}
