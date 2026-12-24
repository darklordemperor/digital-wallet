# การสร้างและกำหนดค่า Spring Bean

[English](../../en/concepts/spring-beans.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#spring-boot-backend) · [สารบัญ](../concepts.md#spring-boot-backend) · การเริ่มระบบและเชื่อมส่วนประกอบ

## Spring จัดเตรียม Clock จากไลบรารีมาตรฐาน Java ได้อย่างไร?

Error responses ต้องการ timestamps แทนที่จะให้แต่ละ handler เลือกแหล่งเวลาเอง application จะลงทะเบียน Clock ซึ่งยังให้วิธีทดสอบโดยจ่ายเวลาที่ทำนายได้

```mermaid
flowchart TD
    N0["การกำหนดค่านาฬิกา"] --> N1["Bean นาฬิกา UTC"] --> N2["ตัวจัดการข้อยกเว้น"]
    N3["นาฬิกาแบบทดสอบ"] --> N4["Handler ในหน่วยทดสอบ"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[ClockConfig.java · L7–14](../../../backend/src/main/java/com/example/wallet/config/ClockConfig.java#L7-L14)

```java
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
```

`@Configuration` จัดกลุ่ม bean definitions `@Bean` ลงทะเบียนค่า return ของ method นี้ ด้วย default singleton scope Consumer ใน application context นี้จะแชร์ managed clock UTC เลือก zone และ clock ยังคงเดินต่อ

[GlobalExceptionHandler.java · L68–72](../../../backend/src/main/java/com/example/wallet/config/web/GlobalExceptionHandler.java#L68-L72)

```java
private final Clock clock;

public GlobalExceptionHandler(Clock clock) {
    this.clock = clock;
}
```

Exception handler ประกาศ Clock dependency ไม่ต้องรู้ configuration class หรือเรียก factory method ของมัน มีประโยชน์สำหรับ library types ที่ไม่สามารถ annotate ใน repository นี้

## วิธีตรวจสอบ

หา clock ใน [การทดสอบตัวจัดการ](../../../backend/src/test/java/com/example/wallet/config/web/GlobalExceptionHandlerTest.java) แล้วเปรียบเทียบกับ Clock.systemUTC() การทดสอบนี้จ่าย advancing UTC clock เดียวกันโดยตรง การทดสอบที่ต้องการ instant เฉพาะสามารถจ่าย fixed clock แทน

---

ก่อนหน้า · [การฉีด Dependency ผ่าน Constructor ใน Spring](spring-dependency-injection.md) · ถัดไป · [วงจรชีวิต Bean และการหยุดระบบ](bean-lifecycle.md)
