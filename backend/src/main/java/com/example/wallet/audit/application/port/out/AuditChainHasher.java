package com.example.wallet.audit.application.port.out;

/** Keyed hash for the audit chain; someone with database access but without the key cannot re-seal rows. */
public interface AuditChainHasher {

    byte[] hash(byte[] prevHash, byte[] canonicalRow);
}
