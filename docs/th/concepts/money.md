# จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL

[English](../../en/concepts/money.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## อะไรช่วยป้องกันยอดเงินติดลบ?

กระเป๋าถือเงินบาทไทยจำลองสองทศนิยม การโอน 0.10 บาทจาก 1.00 บาทเหลือ 0.90 บาท โค้ดต้องการเลขคณิตทศนิยมที่คาดการณ์ได้และการตรวจสอบฐานข้อมูลสุดท้ายสำหรับทุกตัวเขียน

```mermaid
flowchart TD
    N0["จำนวนทศนิยม"] --> N1["การลบ BigDecimal"] --> N2["ยอดคงเหลือที่เสนอ"]
    N2 --> N3["ค่าที่ไม่เป็นลบ"] --> N4["เก็บไว้ในกระเป๋าเงิน"]
    N2 --> N5["ค่าลบ"] --> N6["ปฏิเสธการเขียน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LedgerPostingService.java · L86–89](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/LedgerPostingService.java#L86-L89)

```java
private Posted move(Wallet from, Wallet to, BigDecimal amount, String referenceType, UUID referenceId) {
    Wallet updatedFrom =
            walletRepository.updateBalance(from.id(), from.balance().subtract(amount));
    Wallet updatedTo = walletRepository.updateBalance(to.id(), to.balance().add(amount));
```

ฟังก์ชันการเคลื่อนไหวรับ BigDecimal ทั้งสองการคำนวณใช้จำนวนเดียวกัน แต่ละการดำเนินการเลขคณิตคืนค่าใหม่และ repository เขียนลงกระเป๋าที่สอดคล้องกัน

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

การย้ายกระเป๋าเดิมใช้ NUMERIC 19 หลักรวมและสองทศนิยม การตรวจสอบยอดเงินตัดค่าลบและข้อจำกัดสกุลเงินกำหนด THB การปรับขนาดการเก็บข้อมูลเพียงอย่างเดียวไม่ตรวจสอบเจตนาของการชำระเงิน

## วิธีตรวจสอบ

เปรียบเทียบข้อจำกัดกระเป๋ากับการตรวจสอบจำนวนบวกในการโอนในการย้ายเดียวกัน ยอดเงินศูนย์เป็นกฎหมาย ในขณะที่การโอนศูนย์เป็นโมฆะ

---

ก่อนหน้า · [การใช้ ID เพื่อติดตามแถวในรายการ](list-tracking.md) · ถัดไป · [ธุรกรรมในฐานข้อมูล](transactions.md)
