package com.example.wallet.reporting.adapter.in.scheduling;

import com.example.wallet.reporting.adapter.in.batch.StatementJobRunner;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 02:00 Bangkok time on the 1st: statements for the month that just closed. */
@Component
@ConditionalOnProperty(name = "wallet.statements.enabled", havingValue = "true", matchIfMissing = true)
public class MonthlyStatementSchedule {

    private final StatementJobRunner runner;
    private final Clock clock;

    public MonthlyStatementSchedule(StatementJobRunner runner, Clock clock) {
        this.runner = runner;
        this.clock = clock;
    }

    @Scheduled(cron = "${wallet.statements.cron:0 0 2 1 * *}", zone = "Asia/Bangkok")
    public void run() {
        runner.run(BangkokMonth.previous(clock).month());
    }
}
