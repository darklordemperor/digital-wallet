package com.example.wallet.reporting.application.usecase;

import com.example.wallet.ledger.api.LedgerTotals;
import com.example.wallet.reporting.api.MonthlySummaryEviction;
import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Clock;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.CachePut;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cached reads of closed-month summaries, keyed by wallet id and month. A separate bean from the use case
 * because Spring Cache works through a proxy: a call from inside the same class would skip the cache.
 * Callers must have resolved the wallet from the authenticated user first (ownership before cache).
 */
@Component
public class MonthlySummaryCache implements MonthlySummaryEviction {

    private final LedgerTotals ledgerTotals;
    private final Clock clock;

    public MonthlySummaryCache(LedgerTotals ledgerTotals, Clock clock) {
        this.ledgerTotals = ledgerTotals;
        this.clock = clock;
    }

    @Cacheable(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
    @Transactional(readOnly = true)
    public MonthlySummary get(UUID walletId, BangkokMonth month) {
        return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
    }

    /** Recomputes from the ledger and overwrites the cached entry. */
    @CachePut(cacheNames = CACHE, key = "#walletId + ':' + #month.month()")
    @Transactional(readOnly = true)
    public MonthlySummary refresh(UUID walletId, BangkokMonth month) {
        return MonthlySummary.of(walletId, month, ledgerTotals, clock.instant());
    }

    @Override
    // beforeInvocation: Spring then calls Cache.invalidate() (immediate) instead of clear(), which may be deferred.
    @CacheEvict(cacheNames = CACHE, allEntries = true, beforeInvocation = true)
    public void evictAll() {
        // annotation-only
    }
}
