package com.example.wallet.application.port.out;

import java.time.Instant;

/** Batched deletes of short-lived security rows and simulated email. Each call removes at most {@code limit} rows. */
public interface ExpiredDataRepository {

    /** Transfer email OTP challenges whose {@code expires_at} is before {@code cutoff} (consumed or not). */
    int deleteTransferOtpChallengesExpiredBefore(Instant cutoff, int limit);

    /** Login MFA challenges whose {@code expires_at} is before {@code cutoff} (consumed or not). */
    int deleteMfaChallengesExpiredBefore(Instant cutoff, int limit);

    /** Mock mailbox emails created before {@code cutoff}. */
    int deleteMockEmailsCreatedBefore(Instant cutoff, int limit);
}
