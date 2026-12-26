# Audit trail verification

**English** · [ภาษาไทย](../../th/concepts/audit-chain.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Data protection and integrity

## How could an operator notice that an earlier audit entry changed?

A normal log records individual actions. This wallet also seals audit rows in order. Each sealed row includes a sequence number and a link to the previous row so a later check can detect inconsistencies.

```mermaid
flowchart TD
    N0["Unsealed audit rows"] --> N1["Assign sequence"] --> N2["Combine row with previous hash"] --> N3["Store seal"] --> N4["Next row"]
    N5["Verification"] --> N6["Check link and row hash"] --> N7["Report first mismatch"]
```

## How the wallet implements it

[AuditChainUseCase.java · L73–83](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditChainUseCase.java#L73-L83)

```java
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
```

The sealing process reads a bounded batch. For each row it increments the sequence, computes a keyed hash from the prior value and a consistent representation of the current row, and saves the resulting link. A newly written row can await sealing.

[AuditChainUseCase.java · L124–135](../../../backend/src/main/java/com/example/wallet/audit/application/usecase/AuditChainUseCase.java#L124-L135)

```java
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
```

Verification checks the previous link and independently recomputes the current row’s expected value. The failure reason and sequence tell an operator where to start investigating. Verification reports a problem without rewriting history.

## What to check

Compare [AuditChainBroken](../../observability/runbook.md#auditchainbroken) with [AuditChainSealingStalled](../../observability/runbook.md#auditchainsealingstalled). An invalid link and a backlog of unsealed rows require different investigations.

---

Previous · [Encrypted personal data and lookup indexes](personal-data.md) · Next · [Ledger reconciliation and snapshots](reconciliation.md)
