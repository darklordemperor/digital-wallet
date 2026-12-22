package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.application.port.out.AuditChainHasher;
import com.example.wallet.audit.application.port.out.AuditChainRepository;
import com.example.wallet.audit.domain.model.AuditChainRow;
import com.example.wallet.audit.domain.model.AuditChainVerification;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Seals new audit rows into the HMAC hash chain and verifies the whole chain. */
@Service
public class AuditChainUseCase {

    private static final Logger log = LoggerFactory.getLogger(AuditChainUseCase.class);
    static final int BATCH_SIZE = 500;

    private final AuditChainRepository repository;
    private final AuditChainHasher hasher;
    private final WalletMetrics walletMetrics;
    private final Clock clock;

    public AuditChainUseCase(
            AuditChainRepository repository, AuditChainHasher hasher, WalletMetrics walletMetrics, Clock clock) {
        this.repository = repository;
        this.hasher = hasher;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    /**
     * Links up to {@code maxRows} unsealed rows after the current head. Returns how many were sealed
     * (0 when another instance holds the sealer lock).
     */
    @Transactional
    public int sealPending(int maxRows) {
        if (!repository.tryLockSealer()) {
            return 0;
        }
        AuditChainRow head = repository.findHead().orElse(null);
        long seq = head == null ? 0 : head.chainSeq();
        byte[] prev = head == null ? null : head.rowHash();
        int sealed = 0;
        while (sealed < maxRows) {
            List<AuditChainRow> batch = repository.findUnsealed(Math.min(BATCH_SIZE, maxRows - sealed));
            if (batch.isEmpty()) {
                break;
            }
            for (AuditChainRow row : batch) {
                seq++;
                byte[] hash = hasher.hash(prev, row.canonical(seq));
                repository.seal(row, seq, prev, hash);
                prev = hash;
                sealed++;
            }
        }
        return sealed;
    }

    /** Walks the chain from position 1 in one snapshot; stops at the first broken link. */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AuditChainVerification verify() {
        long checked = 0;
        long expectedSeq = 1;
        byte[] prev = null;
        Long brokenAt = null;
        String reason = null;
        outer:
        while (true) {
            List<AuditChainRow> batch = repository.findSealedAfter(expectedSeq - 1, BATCH_SIZE);
            if (batch.isEmpty()) {
                break;
            }
            for (AuditChainRow row : batch) {
                if (row.chainSeq() != expectedSeq) {
                    brokenAt = expectedSeq;
                    reason = "SEQUENCE_GAP";
                    break outer;
                }
                if (!MessageDigest.isEqual(prev, row.prevHash())) {
                    brokenAt = expectedSeq;
                    reason = "PREV_HASH_MISMATCH";
                    break outer;
                }
                byte[] expected = hasher.hash(prev, row.canonical(expectedSeq));
                if (!MessageDigest.isEqual(expected, row.rowHash())) {
                    brokenAt = expectedSeq;
                    reason = "HASH_MISMATCH";
                    break outer;
                }
                prev = row.rowHash();
                checked++;
                expectedSeq++;
            }
        }
        AuditChainVerification result =
                new AuditChainVerification(checked, repository.countUnsealed(), brokenAt, reason, clock.instant());
        if (!result.intact()) {
            log.error("Audit hash chain broken at seq {} ({}) after {} valid rows", brokenAt, reason, checked);
        }
        walletMetrics.auditChainVerified(result.intact(), result.unsealedRows(), result.checkedAt());
        return result;
    }
}
