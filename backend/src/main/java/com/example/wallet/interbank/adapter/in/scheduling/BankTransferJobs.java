package com.example.wallet.interbank.adapter.in.scheduling;

import com.example.wallet.interbank.application.port.out.OtherBank.NoAnswerException;
import com.example.wallet.interbank.application.usecase.ReconcileOtherBankUseCase;
import com.example.wallet.interbank.application.usecase.SettleBankTransfersUseCase;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Safe to run on several instances: due transfers are claimed with SKIP LOCKED, and the comparison only reads. */
@Component
@ConditionalOnExpression("${wallet.other-bank.enabled:true} and !'${wallet.other-bank.url:}'.isBlank()")
class BankTransferJobs {

    private static final Logger log = LoggerFactory.getLogger(BankTransferJobs.class);

    private final SettleBankTransfersUseCase settle;
    private final ReconcileOtherBankUseCase reconcile;
    private final Clock clock;
    private final ZoneId zone;

    BankTransferJobs(
            SettleBankTransfersUseCase settle,
            ReconcileOtherBankUseCase reconcile,
            Clock clock,
            @Value("${wallet.transfer.business-zone:Asia/Bangkok}") String zone) {
        this.settle = settle;
        this.reconcile = reconcile;
        this.clock = clock;
        this.zone = ZoneId.of(zone);
    }

    @Scheduled(fixedDelayString = "${wallet.other-bank.poll-delay-ms:1000}")
    void settleDue() {
        settle.runDue();
    }

    /** Compares yesterday. Every hour, so an outage of the other bank in the night does not matter. */
    @Scheduled(cron = "${wallet.other-bank.reconciliation-cron:0 20 * * * *}")
    void compareYesterday() {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        try {
            reconcile.run(
                    today.minusDays(1).atStartOfDay(zone).toInstant(),
                    today.atStartOfDay(zone).toInstant());
        } catch (NoAnswerException ex) {
            log.warn("The other bank gave no list of payments; next try in an hour: {}", ex.getMessage());
        }
    }
}
