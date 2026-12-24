package com.example.wallet.audit.application.port.out;

import com.example.wallet.audit.domain.model.AuditChainRow;
import java.util.List;
import java.util.Optional;

public interface AuditChainRepository {

    /** Transaction-scoped advisory lock so only one instance seals at a time; false if another holds it. */
    boolean tryLockSealer();

    /** Last sealed row (highest chain_seq). */
    Optional<AuditChainRow> findHead();

    /** Unsealed rows, oldest first. */
    List<AuditChainRow> findUnsealed(int limit);

    void seal(AuditChainRow row, long chainSeq, byte[] prevHash, byte[] rowHash);

    /** Sealed rows with chain_seq greater than {@code afterSeq}, in chain order. */
    List<AuditChainRow> findSealedAfter(long afterSeq, int limit);

    long countSealed();

    long countUnsealed();
}
