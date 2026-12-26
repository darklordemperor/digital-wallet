# การทดสอบคุณภาพชุดทดสอบด้วย PIT

[English](../../en/concepts/mutation-testing.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · คุณภาพและความครอบคลุมของชุดทดสอบ

## ถ้ากฎธุรกิจเปลี่ยนไป ชุดทดสอบจะตรวจพบไหม?

PIT สร้างเวอร์ชันที่เปลี่ยนแปลงของคลาสที่คอมไพล์ที่เลือกและรันการทดสอบที่เกี่ยวข้องกับพวกมัน Mutation ถูกฆ่าเมื่อการทดสอบตรวจจับการเปลี่ยนแปลง ผู้รอดชีวิตสมควรได้รับการตรวจสอบเพราะพฤติกรรมที่เปลี่ยนแปลงอาจไม่ได้รับการทดสอบหรือเทียบเท่าสำหรับอินพุตที่ถูกต้อง

```mermaid
flowchart TD
    N0["คลาส Java ที่เลือก"] --> N1["สร้าง Mutation ขนาดเล็ก"] --> N2["รันการทดสอบที่เกี่ยวข้อง"]
    N2 --> N3["การทดสอบตรวจจับการเปลี่ยนแปลง"] --> N4["Killed"]
    N2 --> N5["การทดสอบยังคงผ่าน"] --> N6["ทบทวนผู้รอดชีวิต"]
    N2 --> N7["ไม่มีเทสที่ครอบคลุม"] --> N8["ช่องว่างของการครอบคลุม"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[pom.xml · L352–365](../../../backend/pom.xml#L352-L365)

```xml
<targetClasses>
	<param>com.example.wallet.shared.application.usecase.RequestHashUtil</param>
	<param>com.example.wallet.payment.application.usecase.TopupUseCase</param>
	<param>com.example.wallet.ledger.application.usecase.LedgerPostingService</param>
	<param>com.example.wallet.transfer.application.usecase.DailyTransferLimitPolicy</param>
	<param>com.example.wallet.identity.application.usecase.StepUpPolicy</param>
	<param>com.example.wallet.risk.application.usecase.RiskAlertUseCase</param>
	<param>com.example.wallet.identity.application.usecase.RefreshTokenUseCase</param>
	<param>com.example.wallet.identity.domain.model.IdleLimit</param>
	<param>com.example.wallet.interbank.application.usecase.SettleBankTransfersUseCase</param>
	<param>com.example.wallet.shared.application.usecase.BatchDelete</param>
	<param>com.example.wallet.transfer.application.usecase.PurgeTransferOtpUseCase</param>
	<param>com.example.wallet.identity.application.usecase.PurgeMfaChallengesUseCase</param>
	<param>com.example.wallet.transfer.api.DailyLimitStatus</param>
```

รายการเป้าหมายรวมถึงการบันทึกในบัญชีแยกประเภท (ledger posting), งบประมาณรายวัน และตรรกะการรีเฟรช [การเลือกการทดสอบ](../../../backend/pom.xml#L371-L383) มุ่งเน้นไปที่แพ็กเกจการทดสอบหน่วย คะแนนที่นี่ใช้กับโค้ดที่เลือกและไม่สามารถอ่านเป็นความครอบคลุมของ monorepo ทั้งระบบ

[backend-ci.yml · L41–52](../../../.github/workflows/backend-ci.yml#L41-L52)

```yaml
# Mutation testing of money / security logic (unit tests only; fails below pitest.mutationThreshold).
- name: Mutation testing (PIT)
  run: ./mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage

- name: Upload PIT report
  if: always()
  uses: actions/upload-artifact@v4
  with:
    name: pit-report
    path: backend/target/pit-reports
    retention-days: 7
    if-no-files-found: ignore
```

Backend CI เรียกใช้โปรไฟล์ Mutation แยกต่างหากและเก็บรายงานไว้เจ็ดวันเมื่อมีอยู่ [ขอบเขตที่กำหนดค่าไว้](../../../backend/pom.xml#L43-L44) คือ 85% [ปลั๊กอิน PIT](../../../backend/pom.xml#L411-L417) ส่งออก HTML และ XML และใช้เกณฑ์นั้น

## วิธีตรวจสอบ

พิจารณาการเปลี่ยนการเปรียบเทียบเพื่อปฏิเสธขีดจำกัดที่เหลืออยู่อย่างแม่นยำ [การทดสอบขอบเขตหนึ่งสตางค์](../../../backend/src/test/java/com/example/wallet/transfer/application/usecase/DailyTransferLimitPolicyTest.java#L64-L74) ควรตรวจจับมัน รัน `.\mvnw.cmd -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage` ใน `backend/` และเปิด `target/pit-reports/index.html`

---

ก่อนหน้า · [การวัดความครอบคลุมด้วย JaCoCo และ LCOV](coverage.md) · ถัดไป · [SonarQube Cloud และเกณฑ์คุณภาพ](sonarqube.md)
