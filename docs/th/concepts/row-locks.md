# การล็อกแถวก่อนแก้ไขข้อมูล

[English](../../en/concepts/row-locks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การโอนเงินและ PostgreSQL

## ทำไมบางรายการต้องรอ ทั้งที่เซิร์ฟเวอร์ทำงานปกติ?

การล็อกแถวสำรองสิทธิ์ในการเปลี่ยนแปลงกระเป๋าเงินเฉพาะในช่วงธุรกรรม การอัปเดตที่แข่งขันกันรอจนกว่าผู้ถือจะ commit หรือ rollback กระเป๋าเงินที่ไม่เกี่ยวข้องยังสามารถประมวลผลพร้อมกันได้

```mermaid
sequenceDiagram
    participant A as Payment A
    participant DB as PostgreSQL
    participant B as Payment B
    participant C as Payment C
    A->>DB: Lock wallets 1 and 2
    DB-->>A: Return locked rows
    B->>DB: Request wallets 2 and 5
    Note over DB,B: B waits for wallet 2
    C->>DB: Lock wallets 3 and 4
    DB-->>C: Independent rows available
    A->>DB: Commit and release locks
    DB-->>B: Return rows with current balances
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcWalletRepository.java · L79–92](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java#L79-L92)

```java
private List<Wallet> lockWallets(UUID firstWalletId, UUID secondWalletId) {
    return jdbcClient
            .sql("""
                    SELECT id, user_id, balance, currency, status, created_at, updated_at
                    FROM ledger.wallets
                    WHERE id IN (:firstId, :secondId)
                    ORDER BY id ASC
                    FOR NO KEY UPDATE
                    """)
            .param("firstId", firstWalletId)
            .param("secondId", secondWalletId)
            .query(this::mapWallet)
            .list();
}
```

`FOR NO KEY UPDATE` จัดการการอัปเดตยอดเงินที่แข่งขันกันในขณะที่อนุญาตให้ธุรกรรมอื่นอ้างอิง ID กระเป๋าเงินเดียวกันผ่าน foreign key ฐานข้อมูลเก็บพวกมันเกินกว่าวิธี Java นี้จนกว่าธุรกรรมรอบข้างจะสิ้นสุด อนุประโยค WHERE จำกัดแถวที่เลือกสำหรับการล็อก

[TransferUseCase.java · L155–158](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java#L155-L158)

```java
// Lock both wallets in ascending UUID order inside PostgreSQL to prevent deadlocks
List<Wallet> lockedWallets = walletAccounts.lockPair(senderWalletRef.id(), resolved.walletId());
Wallet senderWallet = findWalletById(lockedWallets, senderWalletRef.id());
Wallet recipientWallet = findWalletById(lockedWallets, resolved.walletId());
```

use case หาผู้ส่งและผู้รับจาก ID ในผลลัพธ์ที่ล็อก ตำแหน่งศูนย์อาจเป็นของบุคคลใดก็ได้เพราะการสอบถามเรียงตาม ID กระเป๋าเงิน การสันนิษฐานว่าแถวแรกเป็นผู้ส่งจะหักยอดจากกระเป๋าเงินที่ผิดสำหรับคู่บางคู่

## วิธีตรวจสอบ

คลังข้อมูลห่อหุ้มการเรียก lock ใน observation `wallet.db.lock` หากกระเป๋าเงินที่ยุ่งช้าตรวจสอบระยะเวลาควบคู่กับกิจกรรมฐานข้อมูล มันวัดการเรียกทั้งหมดรวมถึงการดำเนินการสอบถาม

---

ก่อนหน้า · [คำขอพร้อมกันและ Race Condition](concurrency.md) · ถัดไป · [การป้องกัน Deadlock](deadlocks.md)
