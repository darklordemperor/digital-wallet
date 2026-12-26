# JUnit และการทดสอบค่าขอบเขต

[English](../../en/concepts/junit.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · การทดสอบ Java

## ลูกค้าใช้วงเงินรายวันจนถึงสตางค์สุดท้ายได้ไหม?

เราทดสอบกฎธุรกิจโดยกำหนดเวลาและข้อมูลบัญชีเองได้ จึงตรวจเงื่อนไขตรงจุดเปลี่ยนได้ทันทีโดยไม่ต้องสร้างลูกค้า รอเที่ยงคืน หรือเปิดเซิร์ฟเวอร์

```mermaid
flowchart TD
    N0["วันที่คงที่และกระเป๋าเงิน"] --> N1["ขีดจำกัดรายวัน 5000"] --> N2["ส่งไปแล้ว 4000"]
    N2 --> N3["Send 1000"] --> N4["Allowed"]
    N2 --> N5["Send 1000.01"] --> N6["Rejected"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[DailyTransferLimitPolicyTest.java · L33–35](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L33-L35)

```java
private final TransferRepository transferRepository = mock(TransferRepository.class);
private final WalletAccounts walletAccounts = mock(WalletAccounts.class);
private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
```

นาฬิกาที่คงที่ทำให้ผลลัพธ์เป็นอิสระจากวันที่ปัจจุบันของเครื่อง นโยบายได้รับนาฬิกาเป็นความขึ้นอยู่กับนี้ยังให้ทดสอบอื่นตรวจสอบว่าวันธุรกิจของกรุงเทพฯ รีเซ็ตเมื่อใด

[DailyTransferLimitPolicyTest.java · L64–74](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L64-L74)

```java
void checkShouldAllowExactlyTheRemainingAmount() {
    given(walletAccounts.findDailyTransferLimit(WALLET_ID)).willReturn(Optional.empty());
    given(transferRepository.sumOutgoingSince(eq(WALLET_ID), any())).willReturn(new BigDecimal("4000.00"));
    DailyTransferLimitPolicy policy = policy("5000.00");

    assertThatCode(() -> policy.check(WALLET_ID, new BigDecimal("1000.00"))).doesNotThrowAnyException();
    assertThatThrownBy(() -> policy.check(WALLET_ID, new BigDecimal("1000.01")))
            .isInstanceOf(DailyTransferLimitExceededException.class)
            .extracting(ex -> ((DomainException) ex).getCode())
            .isEqualTo("DAILY_LIMIT_EXCEEDED");
}
```

ขั้นตอน arrange จัดหาจำนวนที่ใช้ไปแล้ว การเรียกสองครั้งใช้ค่าที่ห่างกันหนึ่งซาตัง AssertJ ตรวจสอบทั้งประเภทข้อยกเว้นและรหัสข้อผิดพลาดของแอปพลิเคชัน ดังนั้นข้อยกเว้นที่ไม่เกี่ยวข้องจึงไม่สามารถทำให้การทดสอบสำเร็จได้

## วิธีตรวจสอบ

อ่าน [นโยบาย](../../../backend/src/main/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicy.java#L52-L73) ควบคู่กับคำประกาศเหล่านี้ หากใครโดยบังเอิญไม่อนุญาตจำนวนที่เหลือพอดี คำประกาศใดล้มเหลว? ความพร้อมใช้งานของการอัปเดตฐานข้อมูลจริงได้รับการครอบคลุมแยกกันโดย [การทดสอบคำขอที่เกิดพร้อมกัน](concurrency-tests.md)

---

ก่อนหน้า · [การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker](scheduled-transfers.md) · ถัดไป · [การจำลอง Repository ด้วย Mockito](mockito.md)
