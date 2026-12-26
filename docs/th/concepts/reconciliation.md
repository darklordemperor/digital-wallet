# การกระทบยอดบัญชีและ Snapshot

[English](../../en/concepts/reconciliation.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การปกป้องและตรวจสอบความถูกต้องของข้อมูล

## หลังโอนเงินหลายครั้งจะตรวจสอบยอดคงเหลือได้อย่างไร?

ยอดเงินในกระเป๋าเงินตอบว่าตอนนี้มีเท่าไหร่ สมุดบัญชีอธิบายว่าจำนวนนั้นเกิดขึ้นอย่างไร การปรับบัญชีคำนวณสุทธิของรายการที่บันทึกไว้แยกกันและเปรียบเทียบกับยอดเงินที่เก็บไว้ ตัวอย่างเช่น เครดิต 100 บาทและตัด 70 บาทควรเหลือ 30 บาท

```mermaid
flowchart TD
    N0["รายการใน ledger"] --> N1["เครดิตลบด้วยเดบิต"] --> N2["เปรียบเทียบยอดรวม"]
    N3["ยอดเงินในกระเป๋าเงินที่บันทึกไว้"] --> N2
    N2 --> N4["Mismatch"] --> N5["นับและสุ่มตัวอย่าง"]
    N2 --> N6["Match"] --> N7["ดำเนินการตรวจสอบต่อไป"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JdbcReconciliationRepository.java · L21–30](../../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcReconciliationRepository.java#L21-L30)

```java
private static final String MISMATCH_FROM = """
         FROM ledger.wallets w
        LEFT JOIN (
            SELECT wallet_id,
                   SUM(CASE WHEN direction = 'CREDIT' THEN amount ELSE -amount END) AS net
            FROM ledger.ledger_entries
            GROUP BY wallet_id
        ) l ON l.wallet_id = w.id
        WHERE w.balance <> COALESCE(l.net, 0)
        """;
```

คำขอจัดกลุ่มรายการตามกระเป๋าเงิน เครดิตเพิ่มสุทธิและตัดหัก ส่วนต่อประสานแบบ left join รักษากระเป๋าเงินที่ไม่มีรายการโดยใช้ศูนย์สำหรับสุทธิ ดังนั้นกระเป๋าเงินที่มียอดเงินที่ไม่เป็นศูนย์และไม่มีรายการจึงมองเห็นได้ในการตรวจสอบ

[ReconcileLedgerUseCase.java · L54–62](../../../backend/src/main/java/com/example/wallet/ledger/application/usecase/ReconcileLedgerUseCase.java#L54-L62)

```java
// REPEATABLE READ: every count, page and sample comes from one snapshot, so they agree with each other.
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public ReconciliationReport run() {
    Instant now = Instant.now(clock);
    long wallets = reconciliationRepository.countWallets();
    long mismatchCount = reconciliationRepository.countMismatches();
    List<ReconciliationReport.Mismatch> sample =
            mismatchCount == 0 ? List.of() : reconciliationRepository.findMismatches(SAMPLE_LIMIT);
    BigDecimal totalBalance = reconciliationRepository.sumWalletBalances();
```

REPEATABLE_READ ให้รายงาน snapshot ของฐานข้อมูลหนึ่งชุด หากการชำระเงิน commit ครึ่งทาง จำนวนและตัวอย่างยังคงอธิบายมุมมองเดียวกัน รายงานจะสุ่มตัวอย่างจำกัดเมื่อพบความไม่ตรงกัน

## วิธีตรวจสอบ

เปรียบเทียบ [คู่มือการปรับบัญชี](../../observability/runbook.md#ledgerreconciliationmismatch) กับ [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](double-entry.md) ยอดคงเหลือสุทธิที่ตรงกันเพียงอย่างเดียวไม่สามารถพิสูจน์ว่าทุกการโอนมีคู่แถวที่คาดหวัง

---

ก่อนหน้า · [การตรวจสอบความถูกต้องของบันทึก Audit](audit-chain.md) · ถัดไป · [วงเงินโอนรายวัน](daily-limits.md)
