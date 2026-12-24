# การจัดรูปแบบและตรวจโค้ดแบบสถิต

[English](../../en/concepts/style-checks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#testing-and-continuous-integration) · [สารบัญ](../concepts.md#testing-and-continuous-integration) · คุณภาพและความครอบคลุมของชุดทดสอบ

## ทำไม CI จึงปฏิเสธโค้ดที่ผ่านการทดสอบทุกข้อแล้ว?

การจัดรูปแบบและการตรวจสอบแบบคงที่บังคับใช้ข้อตกลงของคลังข้อมูลโดยไม่ดำเนินการไหลของเงิน Spotless ตรวจสอบวิธีการเขียนไฟล์ Java Checkstyle ประเมินกฎแหล่งที่มาที่กำหนดไว้ Angular มี ESLint และ Prettier ของตัวเอง

```mermaid
flowchart TD
    N0["การเปลี่ยนแปลงของ Java"] --> N1["ตรวจสอบ Spotless"] --> N2["Checkstyle"] --> N3["การทดสอบ Java"]
    N4["การเปลี่ยนแปลงของ Angular"] --> N5["ESLint"] --> N6["ตรวจสอบ Prettier"] --> N7["ทดสอบสัญญาและหน่วย"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[pom.xml · L241–251](../../../backend/pom.xml#L241-L251)

```xml
<groupId>com.diffplug.spotless</groupId>
<artifactId>spotless-maven-plugin</artifactId>
<version>${spotless.version}</version>
<configuration>
	<java>
		<palantirJavaFormat/>
		<removeUnusedImports/>
		<trimTrailingWhitespace/>
		<endWithNewline/>
	</java>
</configuration>
```

เครื่องมือจัดรูปแบบ Java ใช้การจัดรูปแบบของ Palantir ลบการนำเข้าที่ไม่ได้ใช้และทำให้ช่องว่างเป็นมาตรฐาน CI ใช้เป้าหมายการตรวจสอบ การนำไปใช้เครื่องมือจัดรูปแบบในท้องถิ่นจะเปลี่ยนไฟล์ ดังนั้นจึงต้องทบทวนผลลัพธ์แยกต่างหากจากการเปลี่ยนแปลงทางฟังก์ชัน

[checkstyle.xml · L17–24](../../../backend/config/checkstyle/checkstyle.xml#L17-L24)

```xml
<module name="LineLength">
    <property name="max" value="120"/>
    <property name="ignorePattern" value="^package.*|^import.*|a href|href|http://|https://|ftp://"/>
</module>

<module name="TreeWalker">
    <module name="AvoidStarImport"/>
    <module name="UnusedImports"/>
```

การกำหนดค่า Checkstyle กำหนดกฎความยาวบรรทัดพร้อมข้อยกเว้นและตรวจสอบการนำเข้าผ่านต้นไม้ไวยากรณ์ คอมไพเลอร์สามารถยอมรับไฟล์ที่ละเมิดข้อตกลงเหล่านี้ได้

## วิธีตรวจสอบ

ดู [การตรวจสอบ backend](../../../.github/workflows/backend-ci.yml#L35-L39) และ [การตรวจสอบ frontend](../../../.github/workflows/frontend-ci.yml#L36-L42) จากไดเรกทอรีที่สอดคล้องกันให้รัน `.\mvnw.cmd spotless:check checkstyle:check` หรือ `npm run lint` และ `npm run format:check`

---

ก่อนหน้า · [การทดสอบโหลดด้วย k6](k6.md) · ถัดไป · [การวัดความครอบคลุมด้วย JaCoCo และ LCOV](coverage.md)
