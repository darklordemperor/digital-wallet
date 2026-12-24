# การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา

[English](../../en/concepts/personal-data.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การปกป้องและตรวจสอบความถูกต้องของข้อมูล

## ระบบค้นหาผู้รับได้อย่างไรโดยไม่เก็บเลขบัญชีที่อ่านได้โดยตรง?

อลิสมัดจำชำระเงินต้องการการดำเนินการสองครั้ง กระเป๋าเงินต้องแสดงค่าบางครั้งและต้องค้นหาอิลิสมัดจำที่มีอยู่ซึ่งตรงกัน ฐานข้อมูลเก็บสองการแทนค่าของอินพุตเดียวกันสำหรับวัตถุประสงค์เหล่านี้

```mermaid
flowchart TD
    N0["ชื่อเล่นที่ปรับให้เป็นมาตรฐาน"] --> N1["เข้ารหัสค่า"] --> N2["คอลัมน์ที่เข้ารหัสแล้ว"]
    N0 --> N3["คำนวณดัชนีที่มีคีย์"] --> N4["ค้นหาคอลัมน์"]
    N5["ค้นหาข้อมูลนำเข้า"] --> N3 --> N6["ค้นหาแถวที่ตรงกัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

ตอนเพิ่มแถว ระบบใส่ข้อมูลที่เข้ารหัสแล้วในคอลัมน์ค่า และใส่ค่าค้นหาที่คำนวณด้วยกุญแจในคอลัมน์ดัชนี เมื่อค้นหา [การค้นหาผู้รับ](../../../backend/src/main/java/com/example/wallet/recipient/adapter/out/persistence/JdbcPaymentAliasRepository.java#L72-L79) จะคำนวณดัชนีแบบเดียวกันจากคำค้น เพื่อให้ SQL เทียบกับดัชนีที่เก็บไว้ได้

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

ไซเฟอร์เปิดเผยการดำเนินการแยกต่างหากสำหรับการเข้ารหัส การถอดรหัส และการจัดทำดัชนี ใช้เฉพาะคอลัมน์ที่เข้ารหัสเพื่อกู้คืนค่าเดิม ค่าค้นหาสนับสนุนการเปรียบเทียบความเท่ากัน ค่าที่ตรงกันภายใต้คีย์ดัชนีเดียวกันจะผลิตดัชนีเดียวกัน

## วิธีตรวจสอบ

อ่าน [หมายเหตุการกำหนดค่าคีย์](../../../backend/src/main/java/com/example/wallet/shared/adapter/out/crypto/KeyedPersonalDataCipher.java#L14-L22) การเปลี่ยนกุญแจเข้ารหัสกับการเปลี่ยนกุญแจค้นหามีผลต่างกัน กุญแจค้นหามีผลต่อทั้งการค้นพบแถวเดิมและการตรวจค่าซ้ำ

---

ก่อนหน้า · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](cache-fallback.md) · ถัดไป · [การตรวจสอบความถูกต้องของบันทึก Audit](audit-chain.md)
