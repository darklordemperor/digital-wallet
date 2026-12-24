# การป้องกัน Deadlock

[English](../../en/concepts/deadlocks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## ถ้ามะลิกับอรุณโอนเงินให้กันในเวลาเดียวกันจะเกิดอะไรขึ้น?

การติดขัด (deadlock) คือการรอคอยเป็นวงกลม หากแต่ละฝ่ายล็อกแถวของตัวเองก่อน ฝ่ายใดฝ่ายหนึ่งจะถือแถวที่อีกฝ่ายต้องการไว้ได้ กฎการเรียงลำดับร่วมกันจะลบวงจรนี้ออกสำหรับคู่นี้

```mermaid
flowchart TD
    subgraph unsafe["ผู้ส่งก่อนอาจนำไปสู่วัฏจักร"]
        A["A ล็อกกระเป๋าเงินของ Mali"] -->|waits for Arun's wallet| B["B ล็อกกระเป๋าเงินของ Arun"]
        B -->|waits for Mali's wallet| A
    end
    subgraph ordered["ทั้งสองทิศทางล็อก ID ที่ต่ำกว่าก่อน"]
        C["A ได้รับ ID ที่ต่ำกว่า"] --> D["A ได้รับ ID ที่สูงกว่า"] --> E["A commit"]
        F["B รอ ID ที่ต่ำกว่า"] --> G["B ได้รับทั้งสองในลำดับ"]
        E -->|releases locks| G
    end
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcWalletRepository.java · L82–86](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java#L82-L86)

```java
SELECT id, user_id, balance, currency, status, created_at, updated_at
FROM ledger.wallets
WHERE id IN (:firstId, :secondId)
ORDER BY id ASC
FOR NO KEY UPDATE
```

PostgreSQL เรียงลำดับ UUID ทั้งสองก่อนจะล็อกแถว ทั้งสองทิศทางใช้คำสั่งเดียวกัน เมื่อล็อก ID ต่ำกว่าไว้แล้ว อีกธุรกรรมจะรอจนกว่าจะถือ ID สูงกว่าในคู่นี้ได้

[TransferIntegrationTest.java · L271–276](../../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java#L271-L276)

```java
// Alice: 1000 - (5 * 50) + (5 * 30) = 900.00; Bob: 1000 + 250 - 150 = 1100.00
BigDecimal aliceFinal = walletBalance(alice.walletId());
BigDecimal bobFinal = walletBalance(bob.walletId());
assertThat(aliceFinal).isEqualByComparingTo("900.00");
assertThat(bobFinal).isEqualByComparingTo("1100.00");
assertThat(aliceFinal.add(bobFinal)).isEqualByComparingTo("2000.00");
```

การทดสอบการผสานรวมในทิศทางตรงกันข้ามเริ่มกระเป๋าเงินทั้งสองที่ 1,000 บาท โดยมีการชำระเงิน 5 ครั้งในทิศทางหนึ่งขนาด 50 บาท และ 5 ครั้งในทิศทางกลับกันขนาด 30 บาท การตรวจสอบยืนยันผลลัพธ์รายบุคคลและยอดรวม 2,000 บาท

## วิธีตรวจสอบ

แยกแยะระหว่างการรอจากวงจร หากธุรกรรมแรกช้าเกินไปอาจทำให้เกิดการหมดเวลาได้ การเรียงลำดับนี้จัดการเฉพาะผู้เรียกที่ล็อกแถวเหล่านี้สอดคล้องกัน ทรัพยากรอื่นอาจสร้างวงจรที่แตกต่างกัน

---

ก่อนหน้า · [การล็อกแถวก่อนแก้ไขข้อมูล](row-locks.md) · ถัดไป · [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md)
