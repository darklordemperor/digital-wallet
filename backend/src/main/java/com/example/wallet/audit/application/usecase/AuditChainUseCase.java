package com.example.wallet.audit.application.usecase;

import com.example.wallet.audit.api.AuditChain;
import com.example.wallet.audit.api.AuditChainVerification;
import com.example.wallet.audit.application.port.out.AuditArchiveRepository;
import com.example.wallet.audit.application.port.out.AuditArchiveRepository.Sealed;
import com.example.wallet.audit.application.port.out.AuditChainHasher;
import com.example.wallet.audit.application.port.out.AuditChainRepository;
import com.example.wallet.audit.domain.model.AuditChainRow;
import com.example.wallet.audit.domain.model.ChainRange;
import com.example.wallet.shared.application.port.out.WalletMetrics;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Seals new audit rows into the HMAC hash chain and verifies the whole chain. */
@Service
public class AuditChainUseCase implements AuditChain {

    private static final Logger log = LoggerFactory.getLogger(AuditChainUseCase.class);
    static final int BATCH_SIZE = 500;

    private final AuditChainRepository repository;
    private final AuditChainHasher hasher;
    private final WalletMetrics walletMetrics;
    private final Clock clock;
    private final AuditArchiveRepository archives;
    private final ArchiveSeals archiveSeals;

    public AuditChainUseCase(
            AuditChainRepository repository,
            AuditChainHasher hasher,
            WalletMetrics walletMetrics,
            Clock clock,
            AuditArchiveRepository archives,
            ArchiveSeals archiveSeals) {
        this.archives = archives;
        this.archiveSeals = archiveSeals;
        this.repository = repository;
        this.hasher = hasher;
        this.walletMetrics = walletMetrics;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int sealPending(int maxRows) {
        if (!repository.tryLockSealer()) {
            return 0;
        }
        AuditChainRow head = repository.findHead().orElse(null);
        long seq = head == null ? 0 : head.chainSeq();
        byte[] prev = head == null ? null : head.rowHash();
        // The end of the chain can be in an archive, if nothing happened since.
        for (Sealed archive : archives.findAll()) {
            for (ChainRange range : archive.month().ranges()) {
                if (range.last() > seq) {
                    seq = range.last();
                    prev = HexFormat.of().parseHex(range.lastHash());
                }
            }
        }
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

    @Override
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AuditChainVerification verify() {
        long checked = 0;
        long expectedSeq = 1;
        byte[] prev = null;
        Long brokenAt = null;
        String reason = null;
        // Positions that were moved to object storage. Their hashes connect the rows around them; the files themselves
        // are
        // checked when somebody reads them.
        Map<Long, ChainRange> archived = new HashMap<>();
        for (Sealed archive : archives.findAll()) {
            if (!archiveSeals.isValid(archive)) {
                brokenAt = archive.month().ranges().getFirst().first();
                reason = "ARCHIVE_SEAL_MISMATCH";
            }
            archive.month().ranges().forEach(range -> archived.put(range.first(), range));
        }
        outer:
        while (brokenAt == null) {
            List<AuditChainRow> batch = repository.findSealedAfter(expectedSeq - 1, BATCH_SIZE);
            if (batch.isEmpty()) {
                break;
            }
            for (AuditChainRow row : batch) {
                ChainRange skipped;
                while (row.chainSeq() != expectedSeq && (skipped = archived.remove(expectedSeq)) != null) {
                    prev = HexFormat.of().parseHex(skipped.lastHash());
                    expectedSeq = skipped.last() + 1;
                }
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
        // No constraint keeps a position unique across the monthly partitions. A copy at the end of a batch is skipped
        // above, so compare the numbers.
        if (brokenAt == null && repository.countSealed() != checked) {
            brokenAt = expectedSeq - 1;
            reason = "DUPLICATE_SEQUENCE";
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
