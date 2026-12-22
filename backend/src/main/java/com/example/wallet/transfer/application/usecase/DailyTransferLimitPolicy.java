package com.example.wallet.transfer.application.usecase;

import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import com.example.wallet.transfer.domain.exception.DailyTransferLimitExceededException;
import com.example.wallet.transfer.domain.model.DailyLimitStatus;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Caps the sum of a wallet's outgoing transfers per calendar day in the business time zone. The check must run while
 * the sender wallet row is locked so concurrent transfers cannot both pass against the same remaining budget.
 */
@Service
public class DailyTransferLimitPolicy {

    private final TransferRepository transferRepository;
    private final WalletRepository walletRepository;
    private final Clock clock;
    private final BigDecimal defaultLimit;
    private final ZoneId zone;

    public DailyTransferLimitPolicy(
            TransferRepository transferRepository,
            WalletRepository walletRepository,
            Clock clock,
            @Value("${wallet.transfer.daily-limit:50000.00}") BigDecimal defaultLimit,
            @Value("${wallet.transfer.business-zone:Asia/Bangkok}") String zone) {
        if (defaultLimit.signum() <= 0) {
            throw new IllegalStateException("wallet.transfer.daily-limit must be positive");
        }
        this.transferRepository = transferRepository;
        this.walletRepository = walletRepository;
        this.clock = clock;
        this.defaultLimit = defaultLimit.setScale(2, RoundingMode.UNNECESSARY);
        this.zone = ZoneId.of(zone);
    }

    public DailyLimitStatus status(UUID walletId) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        Instant dayStart = today.atStartOfDay(zone).toInstant();
        Instant resetsAt = today.plusDays(1).atStartOfDay(zone).toInstant();

        Optional<BigDecimal> custom = walletRepository.findDailyTransferLimit(walletId);
        BigDecimal limit = custom.orElse(defaultLimit);
        BigDecimal used = transferRepository.sumOutgoingSince(walletId, dayStart);
        BigDecimal remaining = limit.subtract(used).max(BigDecimal.ZERO).setScale(2, RoundingMode.UNNECESSARY);
        return new DailyLimitStatus(
                limit, custom.isPresent(), used.setScale(2, RoundingMode.UNNECESSARY), remaining, resetsAt);
    }

    /** Call with the sender wallet locked ({@code FOR UPDATE}). */
    public void check(UUID walletId, BigDecimal amount) {
        DailyLimitStatus status = status(walletId);
        if (!status.allows(amount)) {
            throw new DailyTransferLimitExceededException(status.dailyLimit(), status.remainingToday());
        }
    }
}
