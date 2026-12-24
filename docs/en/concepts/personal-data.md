# Encrypted personal data and lookup indexes

**English** · [ภาษาไทย](../../th/concepts/personal-data.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Data protection and integrity

## How can the wallet find a recipient without storing a readable account number?

A payment alias needs two operations. The wallet must sometimes display the value and must also find an existing matching alias. The repository stores two representations of the same input for these different purposes.

```mermaid
flowchart TD
    N0["Normalized alias"] --> N1["Encrypt value"] --> N2["Encrypted column"]
    N0 --> N3["Compute keyed index"] --> N4["Lookup column"]
    N5["Search input"] --> N3 --> N6["Find matching row"]
```

## How the wallet implements it

[JdbcPaymentAliasRepository.java · L35–45](../../../backend/src/main/java/com/example/wallet/recipient/adapter/out/persistence/JdbcPaymentAliasRepository.java#L35-L45)

```java
return jdbcClient
        .sql("INSERT INTO recipient.payment_aliases"
                + " (wallet_id, alias_type, bank_code, alias_value, alias_value_index)"
                + " VALUES (:walletId, :type, :bankCode, :value, :index) RETURNING " + COLUMNS)
        .param("walletId", walletId)
        .param("type", ref.type().name())
        .param("bankCode", ref.bankCode(), Types.CHAR)
        .param("value", cipher.encrypt(ref.value()))
        .param("index", cipher.index(ref.value()))
        .query(this::map)
        .single();
```

The insert binds encrypted data to the value column and a keyed lookup value to the index column. A [recipient lookup](../../../backend/src/main/java/com/example/wallet/recipient/adapter/out/persistence/JdbcPaymentAliasRepository.java#L72-L79) computes the same index for the search input, so SQL can compare it with stored indexes.

[KeyedPersonalDataCipher.java · L59–71](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/crypto/KeyedPersonalDataCipher.java#L59-L71)

```java
public String encrypt(String value) {
    return value == null ? null : aesGcm.encrypt(value.getBytes(StandardCharsets.UTF_8));
}

@Override
public String decrypt(String stored) {
    return stored == null ? null : new String(aesGcm.decrypt(stored), StandardCharsets.UTF_8);
}

@Override
public String index(String value) {
    return HexFormat.of().formatHex(hmac(indexKey, value));
}
```

The cipher exposes separate operations for encryption, decryption and indexing. Only the encrypted column is used to recover the original value. The lookup value supports equality comparisons. Matching values under the same index key produce the same index.

## What to check

Read [the key configuration notes](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/crypto/KeyedPersonalDataCipher.java#L14-L22). Changing the encryption key and changing the lookup key have different effects. The latter affects which existing rows can be found and how uniqueness is enforced.

---

Previous · [Cache failures and database fallback](cache-fallback.md) · Next · [Audit trail verification](audit-chain.md)
