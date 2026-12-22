package com.example.wallet.audit.api;

/** The tamper-evident hash chain over the audit log. */
public interface AuditChain {

    /**
     * Links up to {@code maxRows} unsealed rows after the current head. Returns how many were sealed
     * (0 when another instance holds the sealer lock).
     */
    int sealPending(int maxRows);

    /** Walks the chain from position 1 in one snapshot; stops at the first broken link. */
    AuditChainVerification verify();
}
