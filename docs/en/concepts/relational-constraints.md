# Primary keys, foreign keys and constraints

**English** · [ภาษาไทย](../../th/concepts/relational-constraints.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · PostgreSQL queries and connections

## What prevents a transfer from pointing to a missing wallet?

The database gives each wallet an identity and checks the relationships between rows. A payment has two references to the wallet table, one for the sender and one for the recipient. These checks remain in effect regardless of which application operation writes the data.

```mermaid
flowchart TD
    N0["User ID"] --> N1["Wallet with unique owner"]
    N2["Sender wallet"] --> N3["Transfer row"]
    N4["Recipient wallet"] --> N3
    N3 --> N5["Positive amount and distinct wallets"]
```

## How the wallet implements it

[V1__init.sql · L16–28](../../../backend/src/main/resources/db/migration/V1__init.sql#L16-L28)

```sql
CREATE TABLE wallets (
    id         UUID           PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID           NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    currency   CHAR(3)        NOT NULL DEFAULT 'THB',
    status     VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT wallets_user_id_unique UNIQUE (user_id),
    CONSTRAINT wallets_balance_non_negative_check CHECK (balance >= 0),
    CONSTRAINT wallets_currency_check CHECK (currency = 'THB'),
    CONSTRAINT wallets_status_check CHECK (status IN ('ACTIVE', 'FROZEN'))
);
```

The original migration uses PostgreSQL 18 uuidv7() for wallet IDs. The user reference is required and unique, so one user can own at most one such wallet. The balance and currency checks constrain values. V20 later moved this table into ledger.

[V1__init.sql · L56–70](../../../backend/src/main/resources/db/migration/V1__init.sql#L56-L70)

```sql
CREATE TABLE transfers (
    id              UUID           PRIMARY KEY DEFAULT uuidv7(),
    from_wallet_id  UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    to_wallet_id    UUID           NOT NULL REFERENCES wallets(id) ON DELETE RESTRICT,
    idempotency_key VARCHAR(128)   NOT NULL,
    request_hash    VARCHAR(64)    NOT NULL,
    amount          NUMERIC(19, 2) NOT NULL,
    note            VARCHAR(255),
    status          VARCHAR(20)    NOT NULL DEFAULT 'COMPLETED',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT transfers_from_wallet_idempotency_unique UNIQUE (from_wallet_id, idempotency_key),
    CONSTRAINT transfers_amount_positive_check CHECK (amount > 0),
    CONSTRAINT transfers_no_self_transfer_check CHECK (from_wallet_id <> to_wallet_id),
    CONSTRAINT transfers_status_check CHECK (status IN ('COMPLETED'))
);
```

Both wallet references restrict deletion while referenced. The sender and idempotency key form a unique pair. Separate checks require a positive amount and different wallets. This excerpt describes the original table, before later migrations extended it.

## What to check

Compare the key constraint with [idempotency](idempotency.md). Uniqueness prevents a second row with the same pair. The use case still needs to decide whether a repeated request should return the original result or a conflict.

---

Previous · [Schema compatibility during upgrades](migration-compatibility.md) · Next · [Composite indexes for transaction history](indexing.md)
