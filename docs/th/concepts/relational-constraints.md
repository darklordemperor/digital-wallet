# คีย์หลัก คีย์นอก และข้อกำหนดของตาราง

[English](../../en/concepts/relational-constraints.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#database-and-infrastructure) · [สารบัญ](../concepts.md#database-and-infrastructure) · การค้นหาและการเชื่อมต่อ PostgreSQL

## อะไรป้องกันรายการโอนที่อ้างถึงกระเป๋าเงินซึ่งไม่มีอยู่จริง?

ฐานข้อมูลให้เอกลักษณ์แก่กระเป๋าเงินแต่ละใบและตรวจสอบความสัมพันธ์ระหว่างแถว การชำระเงินมีสองการอ้างอิงไปยังตารางกระเป๋าเงิน หนึ่งสำหรับผู้ส่งและหนึ่งสำหรับผู้รับ การตรวจสอบเหล่านี้ยังคงมีผลอยู่ไม่ว่าการดำเนินการแอปพลิเคชันใดจะเขียนข้อมูล

```mermaid
flowchart TD
    N0["รหัสผู้ใช้"] --> N1["กระเป๋าเงินที่มีเจ้าของเฉพาะ"]
    N2["กระเป๋าเงินผู้ส่ง"] --> N3["แถวการโอน"]
    N4["กระเป๋าเงินผู้รับ"] --> N3
    N3 --> N5["จำนวนที่เป็นบวกและกระเป๋าเงินที่แตกต่างกัน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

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

การย้ายถิ่นฐานเดิมใช้ PostgreSQL 18 uuidv7() สำหรับ ID กระเป๋าเงิน การอ้างอิงผู้ใช้เป็นสิ่งที่จำเป็นและเป็นเอกลักษณ์ ดังนั้นผู้ใช้หนึ่งคนจึงสามารถเป็นเจ้าของกระเป๋าเงินดังกล่าวได้มากที่สุดหนึ่งใบ การตรวจสอบยอดเงินและสกุลเงินจำกัดค่า V20 ในภายหลังย้ายตารางนี้ไปอยู่ใน ledger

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

การอ้างอิงกระเป๋าเงินทั้งสองจำกัดการลบในขณะที่มีการอ้างอิง ผู้ส่งและคีย์ idempotency สร้างคู่ที่เป็นเอกลักษณ์ การตรวจสอบแยกต่างหากต้องการจำนวนที่เป็นบวกและกระเป๋าเงินที่แตกต่างกัน ส่วนนี้บรรยายตารางเดิม ก่อนการย้ายถิ่นฐานในภายหลังขยายมัน

## วิธีตรวจสอบ

เปรียบเทียบข้อจำกัดคีย์กับ [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](idempotency.md) ความเอกลักษณ์ป้องกันแถวที่สองที่มีคู่เดียวกัน กรณีการใช้งานยังคงต้องตัดสินใจว่าคำขอที่ซ้ำกันควรส่งผลลัพธ์เดิมหรือความขัดแย้ง

---

ก่อนหน้า · [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](migration-compatibility.md) · ถัดไป · [ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม](indexing.md)
