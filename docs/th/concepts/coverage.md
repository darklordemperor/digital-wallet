# การวัดความครอบคลุมด้วย JaCoCo และ LCOV

[English](../../en/concepts/coverage.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · คุณภาพและความครอบคลุมของชุดทดสอบ

## ชุดทดสอบได้รันโค้ดส่วนใดของระบบบ้าง?

การครอบคลุมบันทึกการดำเนินการ เช่น การทดสอบอาจคำนวณขีดจำกัดโดยไม่ตรวจสอบผลลัพธ์ การครอบคลุมช่วยระบุตรรกะที่ไม่ได้เยี่ยมชม ในขณะที่การประกาศตัดสินใจว่าผลลัพธ์ถูกต้องหรือไม่

```mermaid
flowchart TD
    N0["การทดสอบ Java"] --> N1["ตัวแทน JaCoCo"] --> N2["รายงาน XML"]
    N3["การทดสอบ Angular"] --> N4["V8 coverage"] --> N5["รายงาน LCOV"]
    N2 --> N6["การวิเคราะห์ Sonar"]
    N5 --> N6
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[pom.xml · L308–325](../../../backend/pom.xml#L308-L325)

```xml
<groupId>org.jacoco</groupId>
<artifactId>jacoco-maven-plugin</artifactId>
<version>${jacoco.version}</version>
<executions>
	<execution>
		<id>prepare-agent</id>
		<goals>
			<goal>prepare-agent</goal>
		</goals>
	</execution>
	<execution>
		<id>report</id>
		<phase>test</phase>
		<goals>
			<goal>report</goal>
		</goals>
	</execution>
</executions>
```

Maven ติดตั้ง JaCoCo agent และสร้างรายงานในขั้น test เมื่อรัน Sonar workflow แอป Spring ทั้งสองจะสร้างรายงานแยกกัน หากเลือกทดสอบเพียงบางส่วน รายงานจะแสดงเฉพาะข้อมูลจากการรันครั้งนั้น

[sonar-project.properties · L12–16](../../../sonar-project.properties#L12-L16)

```properties
sonar.java.binaries=backend/target/classes,notification-service/target/classes
sonar.java.source=21
sonar.coverage.jacoco.xmlReportPaths=backend/target/site/jacoco/jacoco.xml,notification-service/target/site/jacoco/jacoco.xml
# Written by `npm run test:coverage` in frontend/.
sonar.javascript.lcov.reportPaths=frontend/coverage/frontend/lcov.info
```

Sonar รับเส้นทาง XML JaCoCo สองเส้นทางและเส้นทาง Angular LCOV [คำสั่งครอบคลุม frontend](../../../frontend/package.json#L9-L10) เขียน LCOV และพิมพ์สรุป บรรทัดหนึ่งอาจทำงานได้ ในขณะที่สาขาบนบรรทัดนั้นยังคงไม่ได้รับการทดสอบ

## วิธีตรวจสอบ

เปิดรายงาน HTML Java ภายใต้ `target/site/jacoco/` หลังจาก verify เต็มรูปแบบ หรือรัน `npm run test:coverage` ใน `frontend/` การตั้งค่ารายงานเหล่านี้ไม่ได้กำหนดเปอร์เซ็นต์การผ่านครอบคลุมโดยรวม ให้เปรียบเทียบ [การทดสอบคุณภาพชุดทดสอบด้วย PIT](mutation-testing.md)

---

ก่อนหน้า · [การจัดรูปแบบและตรวจโค้ดแบบสถิต](style-checks.md) · ถัดไป · [การทดสอบคุณภาพชุดทดสอบด้วย PIT](mutation-testing.md)
