package com.example.wallet.reporting.adapter.in.batch;

import com.example.wallet.shared.domain.exception.InvalidInputException;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Clock;
import java.time.YearMonth;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.launch.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.stereotype.Component;

/**
 * Starts the statement job for one month. The month is the only (identifying) job parameter, so each month
 * is one JobInstance: starting it again resumes a FAILED run from its checkpoint, is refused while it runs,
 * and is a no-op once COMPLETED.
 */
@Component
public class StatementJobRunner {

    private static final Logger log = LoggerFactory.getLogger(StatementJobRunner.class);

    private final JobOperator jobOperator;
    private final JobRepository jobRepository;
    private final Job monthlyStatementJob;
    private final Clock clock;

    public StatementJobRunner(
            JobOperator jobOperator, JobRepository jobRepository, Job monthlyStatementJob, Clock clock) {
        this.jobOperator = jobOperator;
        this.jobRepository = jobRepository;
        this.monthlyStatementJob = monthlyStatementJob;
        this.clock = clock;
    }

    public JobExecution run(YearMonth month) {
        if (!new BangkokMonth(month).isClosed(clock)) {
            throw new InvalidInputException("Statements are generated only for closed months");
        }
        JobParameters parameters = parameters(month);
        try {
            return jobOperator.start(monthlyStatementJob, parameters);
        } catch (JobInstanceAlreadyCompleteException ex) {
            log.info("Statements for {} were already generated", month);
            return jobRepository.getLastJobExecution(MonthlyStatementJobConfig.JOB_NAME, parameters);
        } catch (JobExecutionAlreadyRunningException ex) {
            throw new InvalidInputException("The statement job for " + month + " is already running");
        } catch (Exception ex) {
            throw new IllegalStateException("Could not start the statement job for " + month, ex);
        }
    }

    /** Latest run of each month, newest month first. */
    public List<JobExecution> recentRuns(int limit) {
        List<JobInstance> instances = jobRepository.getJobInstances(MonthlyStatementJobConfig.JOB_NAME, 0, limit);
        return instances.stream()
                .map(jobRepository::getLastJobExecution)
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    static JobParameters parameters(YearMonth month) {
        return new JobParametersBuilder()
                .addString(MonthlyStatementJobConfig.MONTH_PARAMETER, month.toString(), true)
                .toJobParameters();
    }
}
