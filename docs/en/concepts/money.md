# Decimal money and PostgreSQL constraints

**English** · [ภาษาไทย](../../th/concepts/money.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Payments and PostgreSQL

## What stops a wallet from going below zero?

A wallet holds simulated Thai baht with two decimal places. Transferring 0.10 THB from 1.00 THB leaves 0.90 THB. The code needs predictable decimal arithmetic and a final database check for every writer.

```mermaid
flowchart TD
    N0["Decimal amount"] --> N1["BigDecimal subtraction"] --> N2["Proposed balance"]
    N2 --> N3["Nonnegative value"] --> N4["Store in wallet"]
    N2 --> N5["Negative value"] --> N6["Reject write"]
```

## How the wallet implements it

[LedgerPostingService.java · L86–89](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L86-L89)

```java
private Posted move(Wallet from, Wallet to, BigDecimal amount, String referenceType, UUID referenceId) {
    Wallet updatedFrom =
            walletRepository.updateBalance(from.id(), from.balance().subtract(amount));
    Wallet updatedTo = walletRepository.updateBalance(to.id(), to.balance().add(amount));
```

The movement function takes a BigDecimal. Both calculations use the same amount. Each arithmetic operation returns a new value and the repository writes it to the corresponding wallet.

[V1__init.sql · L19–26](../../../backend/src/main/resources/db/migration/V1__init.sql#L19-L26)

```sql
balance    NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
currency   CHAR(3)        NOT NULL DEFAULT 'THB',
status     VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
CONSTRAINT wallets_user_id_unique UNIQUE (user_id),
CONSTRAINT wallets_balance_non_negative_check CHECK (balance >= 0),
CONSTRAINT wallets_currency_check CHECK (currency = 'THB'),
```

The original wallet migration uses NUMERIC with 19 total digits and two decimal places. The balance check excludes negative values and the currency constraint fixes THB. A storage scale alone does not validate the intent of a payment.

## What to check

Compare the wallet constraint with the positive amount check on transfers in the same migration. A zero balance is legal, while a zero transfer is invalid.

---

Previous · [List rendering and stable IDs](list-tracking.md) · Next · [Database transactions](transactions.md)
