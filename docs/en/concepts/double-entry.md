# Paired ledger entries

**English** · [ภาษาไทย](../../th/concepts/double-entry.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## How can we explain where the 70 THB went?

Suppose Mali starts with 100 THB and Arun with 20 THB. After the transfer they hold 30 and 90 THB. The total remains 120 THB. A ledger adds a history of why each balance changed.

```mermaid
flowchart TD
    N0["Transfer ID T"] --> N1["DEBIT 70 from Mali"] --> N2["Mali balance 30"]
    N0 --> N3["CREDIT 70 to Arun"] --> N4["Arun balance 90"]
```

## How the wallet implements it

[LedgerPostingService.java · L90–98](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L90-L98)

```java
ledgerEntryRepository.insert(
        from.id(),
        to.id(),
        referenceType + "_OUT",
        "DEBIT",
        amount,
        updatedFrom.balance(),
        referenceType,
        referenceId);
```

The first entry names the source wallet, counterparty, outgoing type, amount and resulting balance. The direction gives the amount its meaning. The stored amount is positive.

[LedgerPostingService.java · L99–107](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L99-L107)

```java
ledgerEntryRepository.insert(
        to.id(),
        from.id(),
        referenceType + "_IN",
        "CREDIT",
        amount,
        updatedTo.balance(),
        referenceType,
        referenceId);
```

The second entry reverses the wallet roles and records the recipient’s balance. The shared reference ID lets a reviewer pair the rows. This paired example describes wallet-to-wallet transfers. A simulated top-up follows a different posting path.

## What to check

For one transfer, match both reference IDs and amounts, then check each resulting balance. Conservation alone cannot catch a duplicated transfer because each duplicate could still have a matching credit.

---

Previous · [Database transactions](transactions.md) · Next · [Concurrency and race conditions](concurrency.md)
