# การจำลอง Repository ด้วย Mockito

[English](../../en/concepts/mockito.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## จะทดสอบการลงบัญชีโดยไม่ต้องเชื่อมฐานข้อมูลได้อย่างไร?

Mock แทนที่ผู้ร่วมทำงานและบันทึกวิธีการที่บริการใช้มัน ที่นี่ตรรกะการโพสต์งบจริงคำนวณยอดคงเหลือ การทดสอบควบคุมวิธีการที่ repository ตอบสนองและตรวจสอบการเขียนที่ร้องขอ

```mermaid
flowchart TD
    N0["การทดสอบอินพุต"] --> N1["LedgerPostingService จริง"]
    N1 --> N2["Mock wallet repository"] --> N3["ส่งคืน Wallet ที่อัปเดตแล้ว"]
    N1 --> N4["Mock entry repository"] --> N5["บันทึกการโทร"]
    N5 --> N6["ตรวจสอบลำดับและจำนวนเงิน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[LedgerPostingServiceTest.java · L31–40](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java#L31-L40)

```java
private final WalletRepository wallets = mock(WalletRepository.class);
private final LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
private final LedgerPostingService service = new LedgerPostingService(wallets, entries);

@BeforeEach
void setUp() {
    given(wallets.updateBalance(any(), any()))
            .willAnswer(inv -> wallet(
                    inv.getArgument(0), inv.<BigDecimal>getArgument(1).toPlainString()));
}
```

การทดสอบสร้างบริการด้วย mock สองตัว Stub ของกระเป๋าเงินคืนกระเป๋าเงินที่มียอดคงเหลือที่บริการขอให้บันทึก การคำนวณยังคงอยู่ในบริการจริง

[LedgerPostingServiceTest.java · L77–87](../../../backend/src/test/java/com/example/wallet/ledger/application/usecase/LedgerPostingServiceTest.java#L77-L87)

```java
private void assertMoved(Posted posted, String type) {
    BigDecimal fromAfter = new BigDecimal("70.00");
    BigDecimal toAfter = new BigDecimal("35.00");
    assertThat(posted.from().balance()).isEqualByComparingTo(fromAfter);
    assertThat(posted.to().balance()).isEqualByComparingTo(toAfter);
    InOrder order = inOrder(wallets, entries);
    order.verify(wallets).updateBalance(FROM, fromAfter);
    order.verify(wallets).updateBalance(TO, toAfter);
    order.verify(entries).insert(FROM, TO, type + "_OUT", "DEBIT", AMOUNT, fromAfter, type, REFERENCE);
    order.verify(entries).insert(TO, FROM, type + "_IN", "CREDIT", AMOUNT, toAfter, type, REFERENCE);
    verifyNoMoreInteractions(wallets, entries);
```

การทดสอบตรวจสอบยอดคงเหลือที่ส่งกลับ แล้วตรวจสอบการอัปเดตทั้งสองครั้งและการตัดเงินและการโอนเข้าตามลำดับ การตรวจสอบลำดับยังหมายถึงการเปลี่ยนแปลงลำดับการเขียนโดยเจตนาต้องทบทวน

## วิธีตรวจสอบ

การทดสอบ mock ที่ผ่านไม่สามารถบอกได้ว่าคอลัมน์ SQL มีอยู่หรือไม่ หรือการโอนกลับเกิดขึ้นหรือไม่ ให้ทำตาม [การทดสอบ Spring Boot ด้วย MockMvc](mockmvc.md) สำหรับการตรวจสอบแถวที่เก็บไว้

---

ก่อนหน้า · [JUnit และการทดสอบค่าขอบเขต](junit.md) · ถัดไป · [Testcontainers และการเชื่อมบริการเข้ากับ Spring](testcontainers.md)
