package com.example.wallet.application.usecase;

import com.example.wallet.application.port.out.ExpiredDataRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Deletes expired OTP / MFA challenges and old mock emails in small batches. No money or audit data is touched;
 * each batch commits on its own (no surrounding transaction), so a long purge never holds locks for long.
 */
@Service
public class PurgeExpiredDataUseCase {

    static final int BATCH_SIZE = 1000;

    private static final Logger log = LoggerFactory.getLogger(PurgeExpiredDataUseCase.class);

    private final ExpiredDataRepository expiredDataRepository;
    private final Clock clock;
    private final Duration challengeGrace;
    private final Duration mockEmailRetention;

    public PurgeExpiredDataUseCase(
            ExpiredDataRepository expiredDataRepository,
            Clock clock,
            @Value("${wallet.cleanup.challenge-grace:PT24H}") Duration challengeGrace,
            @Value("${wallet.cleanup.mock-email-retention:P30D}") Duration mockEmailRetention) {
        if (challengeGrace.isNegative()) {
            throw new IllegalStateException("wallet.cleanup.challenge-grace must not be negative");
        }
        if (mockEmailRetention.compareTo(Duration.ofDays(1)) < 0) {
            throw new IllegalStateException("wallet.cleanup.mock-email-retention must be at least 1 day");
        }
        this.expiredDataRepository = expiredDataRepository;
        this.clock = clock;
        this.challengeGrace = challengeGrace;
        this.mockEmailRetention = mockEmailRetention;
    }

    public PurgeReport run() {
        Instant now = Instant.now(clock);
        // The grace period keeps recently expired challenges around for support / debugging.
        Instant challengeCutoff = now.minus(challengeGrace);
        int otp = deleteInBatches(challengeCutoff, expiredDataRepository::deleteTransferOtpChallengesExpiredBefore);
        int mfa = deleteInBatches(challengeCutoff, expiredDataRepository::deleteMfaChallengesExpiredBefore);
        int emails =
                deleteInBatches(now.minus(mockEmailRetention), expiredDataRepository::deleteMockEmailsCreatedBefore);
        PurgeReport report = new PurgeReport(otp, mfa, emails);
        if (report.total() > 0) {
            log.info("Purged {} transfer OTP challenges, {} MFA challenges and {} mock emails", otp, mfa, emails);
        }
        return report;
    }

    private static int deleteInBatches(Instant cutoff, BatchDelete delete) {
        int total = 0;
        int deleted;
        do {
            deleted = delete.apply(cutoff, BATCH_SIZE);
            total += deleted;
        } while (deleted == BATCH_SIZE);
        return total;
    }

    @FunctionalInterface
    private interface BatchDelete {
        int apply(Instant cutoff, int limit);
    }

    public record PurgeReport(int transferOtpChallenges, int mfaChallenges, int mockEmails) {

        public int total() {
            return transferOtpChallenges + mfaChallenges + mockEmails;
        }
    }
}
