# Schema compatibility during upgrades

**English** · [ภาษาไทย](../../th/concepts/migration-compatibility.md) · [Languages](../../../README.md)

[README](../../../README.en.md#database-and-infrastructure) · [Guide](../concepts.md#database-and-infrastructure) · Schema and migrations

## Can old and new application versions read the same rows?

During a rolling update, both versions may serve requests. A database that accepts two formats only solves part of the problem. Both application versions must be able to read the records the other one writes.

```mermaid
flowchart TD
    N0["Earlier format"] --> N1["V24 constraint accepts both"]
    N2["Keyed format"] --> N1
    N1 --> N3["Check application readers"]
    N3 --> N4["Old reader cannot read new format"] --> N5["Coordinated upgrade"]
```

## How the wallet implements it

[V24__encrypted_values_with_key_id.sql · L1–13](../../../backend/src/main/resources/db/migration/V24__encrypted_values_with_key_id.sql#L1-L13)

```sql
-- V24__encrypted_values_with_key_id.sql
-- Encrypted values now name their key: v2:<key id>:<data>. Older ones (v1:<data>) stay valid until the key is replaced.
-- Plain text is still refused.

ALTER TABLE recipient.payment_aliases
    DROP CONSTRAINT payment_aliases_encrypted_check,
    ADD CONSTRAINT payment_aliases_encrypted_check CHECK (alias_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE recipient.saved_recipients
    DROP CONSTRAINT saved_recipients_encrypted_check,
    ADD CONSTRAINT saved_recipients_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
ALTER TABLE transfer.favorite_transfers
    DROP CONSTRAINT favorite_transfers_encrypted_check,
    ADD CONSTRAINT favorite_transfers_encrypted_check CHECK (recipient_value ~ '^v(1|2:[0-9a-f]{8}):');
```

V24 widens checks on encrypted fields to allow the earlier v1 prefix or a v2 prefix containing a key ID. The check enforces a stored format. It cannot give older application code a new decoder.

[EncryptRecipientNumbersMigration.java · L34–38](../../../backend/src/main/java/com/example/wallet/config/EncryptRecipientNumbersMigration.java#L34-L38)

```java
/** The format of that time, without a key id: V19 only allows that one, and V24 allows both. */
private String encrypt(String value) {
    String sealed = cipher.encrypt(value);
    return AesGcm.LEGACY_PREFIX + sealed.substring(sealed.lastIndexOf(':') + 1);
}
```

The older migration deliberately writes the legacy representation so it can run at its place in the history. This illustrates why compatibility depends on the version at which a row is produced.

## What to check

The [operations notes](../../../README.en.md#operations) call out the V24 transition as an exception to ordinary rolling updates. Distinguish upgrading to a new data format from later [rolling replacements](rolling-updates.md) of already compatible binaries.

---

Previous · [Separate notification database](database-per-service.md) · Next · [Primary keys, foreign keys and constraints](relational-constraints.md)
