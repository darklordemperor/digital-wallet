<a id="how-the-wallet-works"></a>

# ระบบกระเป๋าเงินทำงานอย่างไร

[English](../en/concepts.md) · **ภาษาไทย** · [เลือกภาษา](../../README.md)

[กลับไปที่ README](../../README.th.md) · [ภาพรวมระบบ](../architecture/system-overview.svg) · [แผนภาพฐานข้อมูล](../architecture/postgresql-erd.svg)

[Redis](#redis-and-caching) · [Kafka](#after-the-payment) · [การติดตามและวิเคราะห์การทำงานของระบบ](#finding-a-delay) · [ระบบหลังบ้านด้วย Spring Boot](#spring-boot-backend) · [ส่วนติดต่อผู้ใช้ด้วย Angular](#angular-frontend) · [ฐานข้อมูลและโครงสร้างพื้นฐาน](#database-and-infrastructure) · [ทางเลือกในการกู้คืนระบบ](#recovery-choices)

[การทดสอบและ Continuous Integration](#testing-and-continuous-integration) · [เปรียบเทียบ Workflow](#which-workflow-should-i-look-for)

มะลิมีเงินจำลอง **100 บาท** ในกระเป๋า เธอโอน **70 บาท** ให้อรุณ หน้าจอค้างจึงกดโอนอีกครั้ง ส่วนอรุณได้รับแจ้งเตือนช้า ตกลงมะลิจ่ายเงินไปกี่ครั้ง?

**ครั้งเดียว หากส่งรายละเอียดเดิมพร้อม key เดิม** การบันทึกยอดลงฐานข้อมูล การที่เบราว์เซอร์ของมะลิได้รับผล และการที่เบราว์เซอร์ของอรุณแสดงข้อความแจ้งเตือน เกิดขึ้นคนละเวลาได้ เมื่อขั้นตอนใดล่าช้า เราจึงยังสรุปผลของอีกสองขั้นตอนจากความล่าช้านั้นไม่ได้

อ่านเรื่องราวและดูภาพเพื่อเข้าใจหลักการ หากต้องการตามโค้ด ให้เปิดไฟล์ที่ลิงก์ไว้ตามลำดับ ยอดเงินในตัวอย่างใช้เพื่ออธิบาย โดยสมมติว่ากระเป๋าทั้งสองใช้งานได้และผ่านการอนุมัติที่จำเป็นแล้ว

<a id="sign-in-safeguards-and-background-work"></a>

## การเข้าสู่ระบบ การป้องกันความผิดพลาด และงานเบื้องหลัง

ก่อนมะลิโอนเงิน ระบบตรวจตัวตนและสิทธิ์ของเธอ ระหว่างโอนจะตรวจยอดเงินที่ใช้ได้และวงเงินรายวัน หลังจากนั้นงานออกรายงานและงานตรวจสอบจึงอ่านข้อมูลที่ commit แล้วได้ เลือกอ่านคู่มือแต่ละช่วงเพื่อตามขั้นตอนหรือหาสาเหตุเมื่อเกิดปัญหา

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การยืนยันตัวตนและสิทธิ์ | [การแฮชรหัสผ่านด้วย BCrypt](concepts/passwords.md) · [การล็อกบัญชีชั่วคราว](concepts/account-lockout.md) · [การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย](concepts/mfa.md) · [รหัส TOTP และรหัสกู้คืนบัญชี](concepts/totp.md) · [การใช้ JWT เป็น Access Token](concepts/jwt.md) · [JWKS และการหมุนเวียนกุญแจลงนาม](concepts/jwks.md) · [การกำหนดสิทธิ์ตามบทบาท](concepts/rbac.md) · [OTP สำหรับอนุมัติการโอนเงิน](concepts/transfer-otp.md) · [การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล](concepts/email-links.md) · [Passkey (WebAuthn)](concepts/passkeys.md) |
| เซสชันในเบราว์เซอร์ | [การหมุนเวียน Refresh Token](concepts/refresh-tokens.md) · [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](concepts/refresh-reuse.md) · [คุกกี้ HttpOnly และการป้องกัน CSRF](concepts/csrf.md) · [Interceptor สำหรับการยืนยันตัวตนใน Angular](concepts/auth-interceptor.md) · [การประสานคำขอ Refresh ระหว่างแท็บ](concepts/refresh-coordination.md) · [เซสชันที่ไม่มีการใช้งานและอุปกรณ์ที่ลงชื่อเข้าใช้](concepts/server-sessions.md) |
| การรับมือเมื่อ API ขัดข้อง | [การจำกัดคำขอและ HTTP 429](concepts/rate-limiting.md) · [Token Bucket และการใช้โควตาร่วมกัน](concepts/token-bucket.md) · [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](concepts/circuit-breaker.md) · [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](concepts/http-retries.md) · [Problem Details และรหัสคำขอ](concepts/problem-details.md) · [การลองใหม่และ Dead Letter Topic ใน Kafka](concepts/dead-letter.md) |
| การแคชข้อมูล | [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](concepts/caching.md) · [การคำนวณใหม่ การล้างแคช และการหมดอายุ](concepts/cache-invalidation.md) · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](concepts/cache-fallback.md) |
| การปกป้องและตรวจสอบความถูกต้องของข้อมูล | [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](concepts/personal-data.md) · [การตรวจสอบความถูกต้องของบันทึก Audit](concepts/audit-chain.md) · [การกระทบยอดบัญชีและ Snapshot](concepts/reconciliation.md) · [การย้าย audit log เก่าไป object storage](concepts/cold-storage.md) |
| เงื่อนไขการโอนและงานอัตโนมัติ | [วงเงินโอนรายวัน](concepts/daily-limits.md) · [การแจ้งเตือนความเสี่ยงหลังโอนเงิน](concepts/risk-alerts.md) · [การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker](concepts/scheduled-transfers.md) · [Saga: การโอนไปธนาคารอื่น](concepts/saga.md) |

<a id="from-click-to-receipt"></a>

## จากการกดยืนยันถึงใบเสร็จ

**ดูโค้ดที่เกี่ยวข้อง** · [Clean Architecture กับการโอนเงิน](concepts/clean-architecture.md) · [Dependency Injection ใน Angular](concepts/dependency-injection.md) · [การแบ่งโมดูลใน Modular Monolith](concepts/modular-monolith.md)

**ใครตัดสินว่าโอนสำเร็จ?** Angular รับคำสั่งจากมะลิ Backend ระบุตัวเธอจาก token ที่ลงลายเซ็นไว้ตอนเข้าสู่ระบบและตรวจเงื่อนไขต่าง ๆ เมื่อ PostgreSQL บันทึกการเปลี่ยนแปลงทั้งหมดด้วยการ commit ครั้งเดียวแล้ว ระบบจึงส่งผลสำเร็จกลับไปยืนยันกับเบราว์เซอร์ได้

![ชั้นการทำงานใน Angular และ Spring Boot ก่อนบันทึกลง PostgreSQL](../architecture/clean-architecture.svg)

ลูกศรแสดงว่าใครเรียกใคร interface ระบุสิ่งที่ผู้เรียกต้องการ ส่วน adapter จัดการรายละเอียด เช่น การส่ง HTTP request หรือการเรียก SQL วิธีนี้ช่วยให้ทดสอบหน้าจอด้วยผลตอบกลับจำลองจาก API ได้ และช่วยให้ Backend รวมกฎเรื่องยอดเงินไว้ที่เดียว

| ขั้นตอน | ความรับผิดชอบ | เปิดการนำไปใช้ |
| --- | --- | --- |
| 1. ยืนยัน | หน้าจอยังคงแบบฟอร์มคีย์การชำระเงินที่รออยู่และสถานะการส่งมอบ ฟาซาดให้หน้าจอมีที่เดียวในการเรียกดำเนินการโอน | [TransferComponent](../../frontend/src/app/features/transfer/transfer.component.ts) → [TransferFacade](../../frontend/src/app/features/transfer/data-access/transfer.facade.ts) |
| 2. ส่ง | กรณีการใช้งานเรียกสัญญาคลัง Angular เลือกการนำไปใช้ผ่านตัวให้บริการของ Angular แอดปเตอร์เรียกตัวจัดการ HTTP และแปลผลลัพธ์เป็นความสำเร็จหรือความล้มเหลว | [SendTransferUseCase](../../frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts) → [contract](../../frontend/src/app/domain/repositories/transfer.repository.ts) → [implementation](../../frontend/src/app/data/repositories/transfer.repository.impl.ts) → [WalletApiService](../../frontend/src/app/core/api/wallet-api.service.ts) |
| 3. อนุมัติ | `POST /api/v1/transfers` รับผู้รับจำนวนเงินและคีย์การลองใหม่ หลักการที่ผ่านการรับรองจัดหาผู้ส่ง | [TransferController](../../backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java) → [TransferUseCase](../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) |
| 4. บันทึก | โมดูลโอนประสานงานการดำเนินการ โมดูลบัญชีแยกประเภทเป็นเจ้าของยอดเงินในกระเป๋าและบันทึกการตัดและเพิ่มที่ตรงกัน | [LedgerPosting](../../backend/src/main/java/com/example/wallet/ledger/api/LedgerPosting.java) · [transfer storage](../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java) |

**ควรแก้โค้ดที่ไหน?** หากเปลี่ยนหน้าตาของหน้าจอยืนยัน ให้แก้ใน Angular ส่วนกฎที่ทุก client ต้องทำตาม ให้ตรวจบนเซิร์ฟเวอร์ เช่น การซ่อนปุ่มโอนช่วยลดการกดซ้ำ แต่มะลิยังส่งคำขอจากเบราว์เซอร์อีกตัวได้

Backend ใช้ **modular monolith** ทุกโมดูลทำงานในแอปเดียวกันและใช้ transaction ร่วมกันได้ แต่ละโมดูลดูแลตารางของตัวเองและเปิดให้เรียกผ่าน API ส่วนบริการแจ้งเตือนทำงานแยกต่างหาก ดู [แผนที่แหล่งที่มาของ Angular](../architecture/angular.svg), [ธรรมเนียมปฏิบัติด้านหน้า](../frontend-architecture.md), [แผนที่โมดูล Spring](../architecture/spring-boot.svg) และ [การทดสอบขอบเขตโมดูล](../../backend/src/test/java/com/example/wallet/ModuleArchitectureTest.java)

<a id="two-payments-one-balance"></a>

## การโอนสองรายการจากยอดเงินก้อนเดียว

**ดูโค้ดที่เกี่ยวข้อง** · [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](concepts/money.md) · [ธุรกรรมในฐานข้อมูล](concepts/transactions.md) · [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](concepts/double-entry.md) · [คำขอพร้อมกันและ Race Condition](concepts/concurrency.md) · [การล็อกแถวก่อนแก้ไขข้อมูล](concepts/row-locks.md) · [การป้องกัน Deadlock](concepts/deadlocks.md) · [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](concepts/idempotency.md)

**ถ้ามะลิโอนอีก 50 บาทจากอีกแท็บพร้อมกันล่ะ?** เงิน 100 บาทพอสำหรับแต่ละรายการเมื่อคิดแยกกัน แต่รวมแล้วต้องใช้ 120 บาท หากทั้งสองคำขอตรวจยอดเดิมแยกกันก็อาจผ่านทั้งคู่

ฐานข้อมูลให้ transaction หนึ่งล็อกแถวกระเป๋าเงินเพื่อแก้ไข อีก transaction ต้องรอ ถ้ารายการ 70 บาท commit ก่อน รายการถัดไปจะเห็นยอดคงเหลือ 30 บาทและโอน 50 บาทไม่ได้ หากรายการ 50 บาทสำเร็จก่อน รายการ 70 บาทจะถูกปฏิเสธแทน

<a id="why-the-order-of-locks-matters"></a>

### ทำไมลำดับการล็อกจึงสำคัญ

ลองนึกภาพมะลิกับอรุณโอนเงินให้กันพร้อมกัน หากต่างฝ่ายต่างล็อกแถวที่อีกฝ่ายต้องใช้แล้วรอกันจนไม่มีใครไปต่อได้ จะเกิด **deadlock** แผนภาพนี้สมมติว่าเมื่อเรียงตาม ID กระเป๋าของมะลิมาก่อน

```mermaid
flowchart TB
    subgraph risk["หากแต่ละคำขอล็อกผู้ส่งก่อน"]
        A["Mali ไป Arun ถือ Mali"] -->|waits for Arun| B["Arun ไป Mali ถือ Arun"]
        B -->|waits for Mali| A
    end
    subgraph ordered["รหัส Wallet ใช้ลำดับ ID เดียวกันทั้งสองทิศทาง"]
        C["คำขอแรกล็อก Mali"] --> D["ล็อก Arun และเสร็จสิ้น"]
        E["คำขอที่สองรอ Mali"] --> F["ล็อก Mali แล้ว Arun"]
        D -->|releases both| F
    end
```

[JdbcWalletRepository.lockWallets](../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java) ใช้คำสั่งนี้ทั้งสองทิศทาง โดยส่ง ID ของกระเป๋าทั้งสองผ่านพารามิเตอร์แบบมีชื่อ

```sql
SELECT id, user_id, balance, currency, status, created_at, updated_at
FROM ledger.wallets
WHERE id IN (:firstId, :secondId)
ORDER BY id ASC
FOR NO KEY UPDATE
```

การเรียงตาม ID ตัดวงจรการรอของรายการที่โอนสวนทางกัน แต่คำขอยังอาจรอแถวที่ถูกใช้งานอยู่ และการล็อกในรูปแบบอื่นยังเกิด deadlock ได้ ข้อแลกเปลี่ยนคือรายการที่ใช้กระเป๋าเดียวกันต้องผลัดกันทำงาน

<a id="what-if-the-reply-disappears"></a>

### ถ้าคำตอบจากเซิร์ฟเวอร์หายไประหว่างทาง

การล็อกกำหนดว่า **ใครทำก่อน** ส่วน idempotency key บอกว่า **นี่คือการโอนรายการไหน** แม้ระบบจะทำทีละคำขออย่างเคร่งครัด ก็ยังตัดเงินซ้ำได้หากถือว่าการลองใหม่เป็นการโอนครั้งใหม่

เมื่อล็อกแล้ว [TransferUseCase.execute](../../backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) จะค้นหาจากกระเป๋าของผู้โอนและ key จากนั้นจึงเทียบค่าที่คำนวณจากรายละเอียดการโอน

| คำขอ | ผลลัพธ์ |
| --- | --- |
| คีย์ใหม่ 70 บาทไปให้อรุณ | ตรวจสอบสถานะกระเป๋าเงิน เงินที่มีอยู่ ระยะเวลา และอนุมัติใดๆ ที่จำเป็น บันทึกการชำระเงินหากได้รับอนุญาต |
| คีย์เดียวกัน รายละเอียดเดียวกันหลังสำเร็จ | ส่งคืนผลลัพธ์เดิม มะลิยังมีเงิน 30 บาท |
| คีย์เดียวกัน จำนวนหรือผู้รับเปลี่ยน | ส่งคืน HTTP 409 เพราะคีย์ระบุคำสั่งอื่นแล้ว |
| คีย์ใหม่ รายละเอียดเดียวกัน | จัดการเป็นเงินโอนใหม่ภายใต้การตรวจสอบทั้งหมด ในตัวอย่างนี้ 30 บาทไม่พอจ่ายเพิ่ม 70 บาท |

[หน้าจอการโอนย้าย](../../frontend/src/app/features/transfer/transfer.component.ts) เก็บ key ไว้กับรายการที่รอผล สังเกต `outcomeUnknown` และ `idempotencyKey` หากผลตอบกลับสูญหาย เบราว์เซอร์จะยังไม่รู้ผลแม้ฐานข้อมูลจะ commit แล้ว

**ระบบบันทึกอะไรพร้อมกันบ้าง?** ใน transaction เดียว ระบบปรับยอดทั้งสองกระเป๋า บันทึกรายการโอน ลงบัญชีเดบิต 70 บาทและเครดิต 70 บาท เก็บประวัติสำหรับตรวจสอบ และเก็บเหตุการณ์ไว้ส่งภายหลัง หาก rollback การเปลี่ยนแปลงทั้งหมดจะถูกยกเลิก ยอดรวมทั้งสองกระเป๋าจึงคงเดิม Java ใช้ `BigDecimal` ส่วน PostgreSQL ใช้ `NUMERIC(19,2)` เก็บจำนวนเงิน

[TransferIntegrationTest](../../backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) ทดสอบทั้งการแย่งใช้ยอดจากกระเป๋าเดียวกัน การโอนสวนทาง การส่งคำขอซ้ำพร้อมกัน และข้อมูลใน ledger, audit และบันทึกเหตุการณ์ การตรวจเฉพาะยอดรวมอาจมองข้ามกรณีที่ตัดเงินและเพิ่มเงินซ้ำทั้งสองฝั่ง

<a id="state-and-rendering"></a>

## การจัดการสถานะและการแสดงผล

**ดูโค้ดที่เกี่ยวข้อง** · [การจัดการสถานะด้วย Angular Signals](concepts/signals.md) · [การคำนวณค่าจาก Signals ด้วย computed](concepts/computed.md) · [NgRx Store และ Reducer](concepts/ngrx-store.md) · [งานเบื้องหลังด้วย NgRx Effects และ RxJS](concepts/ngrx-effects.md) · [การจัดเก็บข้อมูลด้วย NgRx Entity](concepts/ngrx-entity.md) · [การเรนเดอร์แบบ OnPush](concepts/onpush.md) · [การใช้ ID เพื่อติดตามแถวในรายการ](concepts/list-tracking.md)

**มะลิเปิดประวัติแล้วรีบเปลี่ยนช่วงวันที่ ควรเห็นผลชุดไหน?** ควรเห็นผลการค้นหาล่าสุด แม้คำขอแรกจะใช้เวลานานกว่า ส่วนการกด **โหลดเพิ่ม** สองครั้งเป็นการขอหน้าถัดไปหน้าเดียวกัน จึงส่งคำขอครั้งเดียวก็พอ

![หน้าจอ Angular, state, use case และ HTTP adapter](../architecture/angular.svg)

**State** คือข้อมูลที่แอปจำไว้ Signal เก็บค่าที่ Angular ติดตามการเปลี่ยนแปลงได้ ส่วน NgRx รวมค่าที่เกี่ยวข้องและประสานการอัปเดตผ่าน action ต่าง ๆ หน้าประวัติใช้ทั้งสองแบบ

| สิ่งที่ผู้ใช้เห็น | ที่ไหนที่มันอยู่ | ทำไม |
| --- | --- | --- |
| การส่งออกที่กำลังดำเนินการหรือเดือนงบที่เลือก | สัญญาณท้องถิ่นใน [HistoryComponent](../../frontend/src/app/features/history/history.component.ts) | เฉพาะหน้าจอนี้ต้องการค่าเหล่านี้ |
| แถว ตัวกรอง สถานะการโหลด ข้อผิดพลาด และตัวทำเครื่องหมายหน้าถัดไป | [Reducer ประวัติ NgRx](../../frontend/src/app/features/history/data-access/history.reducer.ts) | สถานที่เดียวกำหนดว่าเมื่อไหร่จะแทนที่ รวม หรือล้างแถว |
| ว่ามีแถวเพิ่มเติมหรือไม่ | [HistoryFacade](../../frontend/src/app/features/history/data-access/history.facade.ts) เปิดเผยค่า `selectSignal` | เทมเพลตสามารถอ่านข้อมูลจาก Store โดยไม่ต้องเก็บสำเนาที่สอง |
| รายการผู้รับธนาคารที่บันทึกไว้แบบกรองแล้ว | [TransferFormComponent](../../frontend/src/app/features/transfer/ui/transfer-form.component.ts) ใช้ `computed` | Angular นำค่าที่ได้กลับมาใช้ใหม่จนกว่าสัญญาณที่อ่านจะเปลี่ยน |

<a id="follow-a-filter-change"></a>

### เมื่อผู้ใช้เปลี่ยนตัวกรอง

1. [facade](../../frontend/src/app/features/history/data-access/history.facade.ts) ส่งคำสั่งอธิบายตัวกรองใหม่
2. [effect](../../frontend/src/app/features/history/data-access/history.effects.ts) ดำเนินการแบบอะซิงโครนัส สำหรับหน้าแรก `switchMap` หยุดรับฟังคำขอเก่าเมื่อมีคำขอใหม่เริ่มขึ้น ซึ่งไม่ได้การันตีว่าเซิร์ฟเวอร์หยุดทำงาน สำหรับหน้าอื่น `exhaustMap` จะเพิกเฉยต่อการคลิกซ้ำๆ ในขณะที่คำขออยู่ระหว่างดำเนินการ
3. [reducer](../../frontend/src/app/features/history/data-access/history.reducer.ts) ตรวจสอบผู้ใช้และคีย์ตัวกรองบนการตอบสนอง การสลับบัญชีจะล้างคอลเลกชันก่อนหน้า NgRx Entity เก็บแถวตาม ID `setAll` แทนที่หน้าแรก และ `upsertMany` อัปเดตแถวที่รู้จักหรือเพิ่มรายการใหม่บนหน้าถัดไป
4. หน้าจออ่านการเลือกใหม่ คำขอที่ล้มเหลวจะสร้างสถานะข้อผิดพลาดเพื่อให้ผู้ใช้สามารถลองใหม่ได้

<a id="when-can-angular-reuse-a-row"></a>

### Angular ใช้แถวเดิมซ้ำได้เมื่อใด

[เทมเพลตประวัติ](../../frontend/src/app/features/history/history.component.ts) ใช้ `OnPush` และ `@for (tx of items(); track tx.id)` เมื่อสัญญาณที่เทมเพลตอ่านเปลี่ยน Angular สามารถตรวจสอบคอมโพเนนต์โดยข้ามต้นไม้สะอาดที่ไม่เกี่ยวข้อง การติดตามด้วย Transaction ID ช่วยให้สามารถนำองค์ประกอบบนหน้าจอกลับมาใช้ใหม่สำหรับธุรกรรมที่มีอยู่ แม้ว่าจะมีการเปลี่ยนแปลงอาร์เรย์ก็ตาม

**Entity IDs** รักษาบันทึกให้แยกกันในหน่วยความจำ **Tracking IDs** ช่วยให้ Angular จับคู่องค์ประกอบในขณะที่ลูปยังคงอยู่บนหน้าจอ ระหว่าง **Load more** ที่ช้า [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](concepts/template-control-flow.md) จะแทนที่รายการทั้งสองด้วยตัวแทนที่ รายการก่อนหน้านี้ยังคงอยู่ใน Store แต่ Angular สร้างองค์ประกอบใหม่สำหรับพวกมันเมื่อการตอบสนองมาถึง การแบ่งหน้าจำกัดขนาดของคำขอแต่ละครั้ง ในขณะที่คอลเลกชันที่แสดงยังคงเติบโต

ดู [การทดสอบร้านค้า](../../frontend/src/app/features/history/data-access/history.store.spec.ts) สำหรับการคลิกอย่างรวดเร็ว การเปลี่ยนแปลงตัวกรอง การสลับบัญชี และการลองใหม่ เพื่อตรวจสอบการเรนเดอร์แยกกัน ให้บันทึก **Load more** ในเครื่องมือประสิทธิภาพของเบราว์เซอร์และตรวจสอบแถวแรกใน Elements การทดสอบตรวจสอบพฤติกรรม ไม่ใช่เวลาเฟรม

<a id="loading-history-in-batches"></a>

## การโหลดประวัติเป็นชุด

**ดูโค้ดที่เกี่ยวข้อง** · [ปัญหา N+1 และการโหลดข้อมูลเป็นชุด](concepts/n-plus-one.md) · [การแบ่งหน้าด้วย Cursor](concepts/cursor-pagination.md)

**ทำไมแสดงรายการโอนสิบรายการจึงอาจต้องเรียกฐานข้อมูลถึงสิบเอ็ดครั้ง?** สมมติว่าเซิร์ฟเวอร์โหลดสิบรายการในคำสั่งเดียว แล้วค้นหาชื่อคู่โอนแยกทีละแถว รวมเป็นคำสั่งแรกบวกอีก N คำสั่ง หรือ **N+1** หากค้นหาบันทึกช่วยจำทีละรายการด้วย ก็ต้องเพิ่มอีกสิบคำสั่ง

[GetTransactionHistoryUseCase](../../backend/src/main/java/com/example/wallet/ledger/application/usecase/GetTransactionHistoryUseCase.java) ขอข้อมูลเกินขนาดหน้าหนึ่งแถวเพื่อดูว่ายังมีหน้าถัดไปหรือไม่ ส่วน [การสอบถามบัญชีแยกประเภท](../../backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcLedgerEntryRepository.java) เรียงจากใหม่ไปเก่าตามเวลาที่สร้างแล้วตามด้วย ID ตัว cursor จดทั้งสองค่านี้ไว้ จึงแยกรายการที่สร้างพร้อมกันได้

```mermaid
flowchart TD
    P["หน้าประวัติเดียว"] --> S["รวบรวม ID ที่ไม่ซ้ำกัน"]
    S --> U["ค้นหาข้อมูลคนทั้งหมดในคำสั่งเดียว"]
    S --> N["ค้นหาบันทึกการโอนเงินทั้งหมดในคำสั่งเดียว"]
    U --> M["จับคู่ตาม ID ในหน่วยความจำ"]
    N --> M
    M --> R["ส่งคืนแถวตามลำดับในบัญชีแยกประเภท"]
```

[TransactionDescriber.describe](../../backend/src/main/java/com/example/wallet/ledger/application/usecase/TransactionDescriber.java) รวบรวมเซตของ ID สองชุดก่อนจัดรูปแบบแถวใดๆ เซตที่ไม่ใช่ค่าว่างแต่ละชุดจะกระตุ้นการค้นหาแบบแบทช์หนึ่งครั้ง ลูกศรแสดงการพึ่งพาด้านข้อมูล โดยไม่จำเป็นต้องมีการทำงานแบบขนาน

| สำหรับการโอนสิบรายการพร้อมผู้คนและบันทึก | ตัวอย่างตามแถว | การนำไปใช้ของกระเป๋าเงิน |
| --- | ---: | ---: |
| อ่านหน้าเว็บ | 1 | 1 |
| ค้นหาผู้คน | 10 | [การสอบถามผู้ใช้ 1](../../backend/src/main/java/com/example/wallet/identity/adapter/out/persistence/JdbcUserRepository.java) |
| ค้นหารายละเอียดการโอน | 10 | [การสอบถามการโอนย้าย 1](../../backend/src/main/java/com/example/wallet/transfer/adapter/out/persistence/JdbcTransferRepository.java) |
| รวมสำหรับการทำงานทั้งสามนี้ | 21 | **3** |

จำนวนเหล่านี้บรรยายโครงสร้างการสอบถาม โดยไม่รวมการตรวจสอบสิทธิ์ การค้นหากระเป๋าเงิน และงานอื่นๆ เซต ID ที่ว่างจะข้ามการค้นหาของพวกมัน แถวเพิ่มเติมยังคงหมายถึงข้อมูลที่ต้องอ่านและจัดรูปแบบมากขึ้น เพื่อตรวจสอบการถดถอย ให้เปรียบเทียบจำนวนคำสั่ง SQL สำหรับการโอนหนึ่งและสิบรายการพร้อมทั้งประเภทของข้อมูล การค้นหาที่ซ้ำกันภายในลูปแถวเป็นสัญญาณเตือน ดู [การทดสอบผสานรวมประวัติ](../../backend/src/test/java/com/example/wallet/TransactionHistoryIntegrationTest.java) สำหรับพฤติกรรมของเอนดพอยต์

<a id="redis-and-caching"></a>

## Redis และการแคช

มะลิเปิดใบแจ้งยอดย้อนหลัง ขณะที่อรุณรอการแจ้งเตือน หากติดต่อ Redis ไม่ได้ ทั้งสองหน้าจออาจได้รับผลต่างกัน ลองดู [บทบาทของ Redis ในสองบริการ](concepts/redis-roles.md) ก่อน

| ฟีเจอร์ | เมื่อเปิดใช้ Redis และเชื่อมต่อได้ | เมื่อ Redis ขัดข้อง |
| --- | --- | --- |
| รายงานปิดเดือน | อินสแตนซ์นำรายงานเดียวกันกลับมาใช้ใหม่สำหรับกระเป๋าเงินและเดือน | การค้นหาที่ล้มเหลวจะกระตุ้นการอ่านจากบัญชีแยกประเภท การเขียนที่ล้มเหลวอาจทำให้คำขอในภายหลังต้องทำการทำงานนั้นซ้ำ |
| ขีดจำกัดคำขอกระเป๋าเงิน | อินสแตนซ์ใช้โทเค็นจากถังร่วมกัน | การเรียกที่ล้มเหลวใช้ถังท้องถิ่น หลังจากความล้มเหลวสามครั้งติดต่อกันตามค่าเริ่มต้น อินสแตนซ์นั้นจะหยุดการเรียก Redis เป็นเวลา 30 วินาทีก่อนการตรวจสอบ |
| ข้อจำกัดคำขอการแจ้งเตือน | การเชื่อมต่อสตรีมและการร้องขออื่นๆ ใช้งบประมาณร่วมกันแยกกัน | ความล้มเหลวของร้านค้าครั้งแรกเริ่มการหยุดเป็นเวลานาน 30 วินาทีสำหรับอินสแตนซ์ที่ได้รับผลกระทบ ขีดจำกัดท้องถิ่นยังคงใช้ได้ |
| การแจ้งเตือนแบบเรียลไทม์ | Redis ส่งสัญญาณไปยังอินสแตนซ์อื่นหลังจาก inbox commit | หน้าเว็บท้องถิ่นยังคงรับอัปเดตได้ หน้าอื่นๆ อาจต้องโหลด inbox ใหม่เพราะ Pub/Sub ไม่มี replay |

การ hit cache ของรายงานไม่เคยอนุมัติการโอน [การล็อกแถวก่อนแก้ไขข้อมูล](concepts/row-locks.md) ป้องกันการตัดสินใจใช้จ่าย สำหรับรายงานช้าหลังจากหมดอายุหรือการล้างแบบกว้าง ให้ตรวจสอบ [ความเสี่ยงจาก Cache Stampede](concepts/cache-stampede.md)

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การตั้งค่าและคีย์ | [บทบาทของ Redis ในสองบริการ](concepts/redis-roles.md) · [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](concepts/redis-keys.md) |
| การอ่านรายงาน | [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](concepts/caching.md) · [การอ่านข้อมูลแบบ Cache-Aside](concepts/cache-aside.md) · [อายุของข้อมูลในแคชและ TTL](concepts/cache-ttl.md) · [ความเสี่ยงจาก Cache Stampede](concepts/cache-stampede.md) |
| การปรับปรุงและกู้คืนรายงาน | [การคำนวณใหม่ การล้างแคช และการหมดอายุ](concepts/cache-invalidation.md) · [การล้างแคชรายงานหลังการกู้คืนข้อมูล](concepts/cache-eviction.md) · [ความเข้ากันได้ของออบเจ็กต์ในแคช](concepts/cache-serialization.md) · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](concepts/cache-fallback.md) |
| โควตาคำขอร่วม | [การจำกัดคำขอและ HTTP 429](concepts/rate-limiting.md) · [Token Bucket และการใช้โควตาร่วมกัน](concepts/token-bucket.md) · [การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์](concepts/distributed-rate-limiting.md) · [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](concepts/redis-lua.md) |
| เมื่อระบบจำกัดคำขอขัดข้อง | [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](concepts/circuit-breaker.md) · [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](concepts/rate-limit-fallback.md) · [การจำกัดคำขอในบริการแจ้งเตือน](concepts/notification-limits.md) |
| ข้อมูลสดและการติดตามระบบ | [การกระจายข้อความด้วย Redis Pub/Sub](concepts/redis.md) · [การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ](concepts/pubsub-delivery.md) · [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](concepts/pubsub-recovery.md) · [การเฝ้าระวังหน่วยความจำ Redis และการนำคีย์ออก](concepts/redis-monitoring.md) |

<a id="after-the-payment"></a>

## หลังการโอนเงิน

**ดูโค้ดที่เกี่ยวข้อง** · [เครือข่ายของ Docker Compose](concepts/docker-compose.md) · [การบันทึกเหตุการณ์ด้วย Transactional Outbox](concepts/outbox.md) · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](concepts/kafka.md) · [การป้องกัน Consumer ประมวลผลซ้ำ](concepts/deduplication.md) · [การกระจายข้อความด้วย Redis Pub/Sub](concepts/redis.md) · [การส่งข้อมูลสดด้วย Server-Sent Events](concepts/sse.md)

**ทำไมมะลิได้ใบเสร็จแล้วแต่อรุณยังรออยู่?** ระบบบันทึกการโอนและคำสั่งให้แจ้งผู้รับพร้อมกัน แล้วส่งข้อความแยกในภายหลัง การโอนจึงเสร็จได้แม้บางส่วนของระบบส่งข้อความจะหยุดทำงานชั่วคราว

![ภาพรวมแอป ฐานข้อมูล ระบบส่งข้อความ และการติดตามระบบ](../architecture/system-overview.svg)

1. **PostgreSQL** บันทึกเหตุการณ์ที่เรียกว่า `wallet.transfer.completed` ใน outbox ซึ่งเป็นตารางของข้อความที่รอการส่ง การชำระเงินที่ถูก rollback จะไม่เหลือข้อความที่ commit
2. ตามค่าเริ่มต้น [ผู้เผยแพร่กล่องออก](../../backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) ส่งเหตุการณ์ที่รอดำเนินการไปยัง **Kafka** และทำเครื่องหมายข้อความที่ยืนยันแล้วว่าเป็นที่เผยแพร่แล้ว การตกหล่นหลังจากส่งมอบแต่ก่อนทำเครื่องหมายอาจนำไปสู่การส่งมอบอีกครั้ง นี่คือ **at-least-once** delivery
3. [Consumer การแจ้งเตือน](../../notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) ตรวจสอบ event ID สำหรับ consumer group ของมันและข้ามการซ้ำ บริการเก็บ inbox ของมันในฐานข้อมูล PostgreSQL แยก
4. หลังจาก commit [LiveUpdates](../../notification-service/src/main/java/com/example/notification/adapter/in/web/LiveUpdates.java) ใช้ **Redis Pub/Sub** เพื่อเข้าถึงอินสแตนซ์บริการที่เชื่อมต่อ **Server-Sent Events (SSE)** นำอัปเดตไปยังเบราว์เซอร์ของ Arun ผ่านการเชื่อมต่อที่เปิดอยู่

คีย์การชำระเงินป้องกันการทำซ้ำโดย Mali Event ID ป้องกันการส่งข้อความซ้ำไปยัง consumer การแจ้งเตือนที่ล่าช้าเพียงอย่างเดียวไม่ใช่เหตุผลที่จะส่งชำระเงินใหม่

[ติดตามผู้ใช้ทั้งสองคนในไดอะแกรมลำดับเหตุการณ์](../architecture/transfer-sequence.svg) · [สัญญาเหตุการณ์](../events) · [การทดสอบผสานรวม Kafka](../../backend/src/test/java/com/example/wallet/KafkaOutboxAndConsumersIntegrationTest.java) · [บริการท้องถิ่น](../../docker-compose.yml)

<a id="which-publisher-should-i-check"></a>

### ควรตรวจสอบผู้ส่งเหตุการณ์ตัวไหน

| คำถาม | แอปส่งเองตามค่าเริ่มต้น | เมื่อใช้ไฟล์เสริม Debezium CDC |
| --- | --- | --- |
| อะไรคือจุดเริ่มต้นของการส่งมอบ? | สัญญาณหลังการ commit หรือการตรวจสอบตามกำหนดเวลา | การแทรกที่ commit แล้วซึ่งถูกเลือกโดย V26 publication |
| `published_at` หมายถึงอะไร? | ผู้เผยแพร่ได้รับคำยืนยันและบันทึกไว้แล้ว | การแทรกนั้นเป็นของ CDC การส่งมอบของ Kafka อาจยังค้างอยู่ |
| อะไรบ้างที่ทำให้เกิดการซ้ำ? | ความล้มเหลวระหว่างคำยืนยันจาก broker และการ commit ในฐานข้อมูล | การเริ่มต้นใหม่ก่อนที่ Kafka Connect จะบันทึกตำแหน่งแหล่งที่มา |
| ที่ไหนที่ฉันควรตรวจสอบหาความล่าช้า? | แถวที่ค้างอยู่ อายุของแถวที่ค้างนานที่สุด และบันทึกของผู้เผยแพร่ | สถานะของงาน Connector กิจกรรมของ slot และ WAL ที่เก็บรักษาไว้ |

ทั้งสองเส้นทางสามารถส่งมอบข้อมูลซ้ำได้ กลุ่ม Consumer แต่ละกลุ่มจะบันทึก event ID พร้อมงานฐานข้อมูลของตนเอง ตรวจสอบ [การติดตามงานค้างของ Kafka Consumer](concepts/consumer-lag.md) และ [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](concepts/dead-letter-topics.md) เมื่อเหตุการณ์ถึง Kafka

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| เหตุการณ์และสัญญาข้อมูล | [สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์](concepts/event-driven-architecture.md) · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](concepts/kafka.md) · [การแบ่งงานด้วย Kafka Consumer Group](concepts/kafka-consumer-groups.md) · [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](concepts/kafka-event-identity.md) · [การเปลี่ยน Schema ของเหตุการณ์](concepts/event-schema-evolution.md) · [การทดสอบสัญญาเหตุการณ์ Kafka](concepts/event-contracts.md) |
| ลำดับและการส่งข้อความ | [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](concepts/kafka-partitions.md) · [ลำดับเหตุการณ์ข้าม Topic](concepts/event-ordering.md) · [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](concepts/at-least-once.md) · [การป้องกัน Consumer ประมวลผลซ้ำ](concepts/deduplication.md) · [ความสอดคล้องของรายงานเมื่อประมวลผลครบ](concepts/eventual-consistency.md) |
| Outbox แบบธุรกรรม | [การบันทึกเหตุการณ์ด้วย Transactional Outbox](concepts/outbox.md) · [Callback เมื่อธุรกรรมสิ้นสุด](concepts/transaction-callbacks.md) · [การประสานงานระหว่าง Outbox Publisher](concepts/publisher-coordination.md) · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](concepts/event-retention.md) · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](concepts/trace-propagation.md) |
| การจับข้อมูลการเปลี่ยนแปลง | [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](concepts/change-data-capture.md) · [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](concepts/outbox-routing.md) · [Logical Replication Slot และ WAL ที่ค้าง](concepts/replication-slots.md) · [Kafka Connect และตำแหน่งการอ่านต้นทาง](concepts/kafka-connect.md) · [การจัดเส้นทางเหตุการณ์ด้วย Debezium](concepts/debezium-event-router.md) |
| ข้อผิดพลาดและการกู้คืน | [การลองใหม่ของ Listener และการเว้นช่วงคงที่](concepts/kafka-retries.md) · [การลองใหม่และ Dead Letter Topic ใน Kafka](concepts/dead-letter.md) · [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](concepts/dead-letter-topics.md) · [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](concepts/dead-letter-replay.md) |
| การดูแล Kafka | [Kafka Broker และ KRaft Controller](concepts/kafka-kraft.md) · [การทำสำเนา Kafka และ In-Sync Replicas](concepts/kafka-replication.md) · [Offset และการจัดสรรพาร์ทิชันใหม่](concepts/kafka-offsets.md) · [การติดตามงานค้างของ Kafka Consumer](concepts/consumer-lag.md) |

<a id="finding-a-delay"></a>

## การหาสาเหตุของความล่าช้า

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| ตัวชี้วัดและแดชบอร์ด | [การเก็บตัวชี้วัดด้วย Prometheus](concepts/prometheus.md) · [แดชบอร์ดและหน้า Explore ของ Grafana](concepts/grafana.md) · [Counter และ DistributionSummary ใน Micrometer](concepts/micrometer.md) · [Gauge และความสดใหม่ของข้อมูล](concepts/metric-gauges.md) · [การค้นหาเป้าหมายของ Prometheus](concepts/prometheus-discovery.md) · [Exporter สำหรับระบบโครงสร้างพื้นฐาน](concepts/prometheus-exporters.md) · [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](concepts/http-histograms.md) |
| Log และการเชื่อมโยงคำขอ | [การรวบรวม Log ด้วย Grafana Alloy](concepts/alloy.md) · [การค้นหา Log ของคำขอด้วย Loki](concepts/loki.md) · [การเขียน Log แบบมีโครงสร้างด้วย ECS](concepts/structured-logging.md) · [LogQL และการเลือก Label](concepts/logql.md) · [การกรองและกำหนดอายุ Log](concepts/log-retention.md) |
| การติดตามคำขอข้ามบริการ | [การติดตามคำขอข้ามบริการด้วย Jaeger](concepts/jaeger.md) · [ความสัมพันธ์ระหว่าง Request ID กับ Trace ID](concepts/trace-correlation.md) · [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](concepts/trace-export.md) · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](concepts/trace-propagation.md) |
| ระดับบริการและการแจ้งเตือน | [กฎการแจ้งเตือนและ Alertmanager](concepts/alertmanager.md) · [PromQL และ Recording Rules](concepts/prometheus-recording-rules.md) · [เป้าหมายระดับบริการของการโอนเงิน](concepts/transfer-slos.md) · [Error Budget และโควตาความผิดพลาดที่เหลือ](concepts/error-budgets.md) · [การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา](concepts/burn-rate.md) · [การระงับและจัดเส้นทางแจ้งเตือน](concepts/alert-inhibition.md) · [คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน](concepts/alert-runbooks.md) |

**อรุณยังคงไม่มีแจ้งเตือน ควรตรวจสอบที่ใด?** เริ่มต้นที่ผลลัพธ์การชำระเงิน หากสำเร็จ ให้ติดตามเหตุการณ์จาก outbox ไปยังเบราว์เซอร์ ตัวชี้วัดแสดงขอบเขตของความล่าช้า บันทึกอธิบายเหตุการณ์เฉพาะ และ trace เชื่อมโยงขั้นตอนที่มีเวลาข้ามบริการ

```mermaid
flowchart LR
    A["แอปพลิเคชันและตัวส่งออก"] -->|metrics| P["Prometheus"]
    L["บันทึกการรันของคอนเทนเนอร์"] --> C["Alloy"] --> K["Loki"]
    S["ช่วงเวลาของแอปพลิเคชัน"] --> J["Jaeger"]
    P --> G["Grafana"]
    K --> G
    J --> G
    P -->|firing alerts| H["Alertmanager"]
```

| คำถาม | จุดที่ควรตรวจ | สิ่งที่ตรวจสอบได้ |
| --- | --- | --- |
| มีข้อความรอผู้เผยแพร่แอปพลิเคชันหรือไม่ | ใน Grafana ให้สอบถาม Prometheus สำหรับ `wallet_outbox_oldest_pending_age_seconds` และ `wallet_outbox_pending` | อายุที่เพิ่มขึ้นบ่งชี้ความล่าช้าในการเผยแพร่ [OutboxPublisherLagging](../observability/runbook.md#outboxpublisherlagging) ทำงานเมื่ออายุของรายการที่รอเก่าที่สุดสูงกว่า 60 วินาทีติดต่อกันสองนาที |
| CDC ล่าช้าหรือไม่ | ตรวจสอบ [กิจกรรมช่อง](../observability/runbook.md#outboxslotinactive) และ [ล่าช้า WAL](../observability/runbook.md#outboxslotlagging) พร้อม overlay ของ CDC และการตรวจสอบ | แถวของ CDC มีเวลาประทับการเผยแพร่อยู่แล้ว ตัวชี้วัดของแถวที่รอไม่สามารถบอกได้ว่าคอนเนคเตอร์ตามทันหรือยัง |
| คำขอรายงานปัญหาหรือไม่ | ใน Grafana Explore ให้เลือก Loki และใช้คำสั่งด้านล่างพร้อม ID คำขอ | Alloy รวบรวมบันทึก บันทึกที่ตรงกันจากส่วนหลังช่วยจำกัดการสืบสวนไปยังคำขอนี้ |
| คำขอการชำระเงินเฉพาะนี้ใช้เวลาอยู่ที่ใด | บนบันทึกที่มี `traceId` ให้เลือก **เปิดใน Jaeger** ตรวจสอบ span ที่พร้อมใช้งานของคำขอ outbox และ consumer | Span คือการดำเนินการที่มีเวลา ช่องว่างก่อนการเผยแพร่บ่งชี้สาเหตุต่างจากคำขอ HTTP ช้า span ที่หายไปเพียงอย่างเดียวไม่สามารถพิสูจน์ว่าขั้นตอนล้มเหลว |
| เหตุการณ์เผยแพร่แล้วแต่ inbox ล่าช้าหรือไม่ | ตรวจสอบ [ความล่าช้าของ Consumer Kafka](../observability/runbook.md#kafkaconsumerlaghigh) และบันทึกของบริการแจ้งเตือน | Lag วัดระยะห่างที่ Consumer ตามหลัง stream หาก inbox มีรายการอยู่แล้ว ให้ตรวจสอบการส่งมอบแบบสดและการเชื่อมต่อเบราว์เซอร์ |

```logql
{service="backend"} | json | requestId="replace-with-request-id"
```

ใช้ request ID และ trace ID สำหรับการสืบสวน เก็บข้อมูลรับรองตัวตน token และรหัสใช้ครั้งเดียวไว้ภายนอกคำสั่งและภาพหน้าจอที่แชร์

สำหรับการสาธิตในท้องถิ่น เริ่มต้นที่ [การตั้งค่าการเฝ้าติดตามและตัวอย่างการสอบถาม](../observability/p0.md) แล้ว [การตรวจสอบความถูกต้องและการส่งออก](../observability/p1.md) ส่วน [การซ้อนทับการเฝ้าติดตาม](../../docker-compose.monitoring.yml) เพิ่มตัวส่งออกฐานข้อมูล Kafka และ Redis ส่วน [กฎการแจ้งเตือน](../../infra/prometheus/alerts.yml) กำหนดเวลาที่จะแจ้งเตือน และ [runbook](../observability/runbook.md) อธิบายวิธีการสืบสวน

<a id="spring-boot-backend"></a>

## ระบบหลังบ้านด้วย Spring Boot

ติดตามการโอนเงินของมะลิผ่านผลลัพธ์ที่เป็นไปได้สามแบบ

- **คำขอมากเกินไป** [ลำดับ Filter ใน Spring Security](concepts/security-filter-chain.md) อาจส่งกลับ 429 ก่อนที่ตัวควบคุมจะทำงาน
- **ผู้รับสองคน** [การตรวจข้อมูลด้วย Jakarta Bean Validation](concepts/bean-validation.md) ปฏิเสธปลายทางที่ไม่ชัดเจน [Controller Advice และการจัดการข้อยกเว้น](concepts/exception-handling.md) แปลความล้มเหลวในการตรวจสอบเป็นรูปแบบที่แบบฟอร์มสามารถใช้ได้
- **การชำระเงินสำเร็จ** [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](concepts/transaction-propagation.md) ในโหมดผู้เผยแพร่แอปพลิเคชัน [Callback เมื่อธุรกรรมสิ้นสุด](concepts/transaction-callbacks.md) สามารถปลุกผู้เผยแพร่หลังจาก commit ได้ ใบเสร็จรับเงินอาจมาถึงก่อนการแจ้งเตือน

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การเริ่มระบบและเชื่อมส่วนประกอบ | [การเริ่ม Spring Boot และค้นหา Component](concepts/spring-boot.md) · [การฉีด Dependency ผ่าน Constructor ใน Spring](concepts/spring-dependency-injection.md) · [การสร้างและกำหนดค่า Spring Bean](concepts/spring-beans.md) · [วงจรชีวิต Bean และการหยุดระบบ](concepts/bean-lifecycle.md) · [การผูกค่ากำหนดกับชนิดข้อมูล](concepts/spring-properties.md) · [การเลือก Bean ตามเงื่อนไข](concepts/conditional-beans.md) · [Spring Profile และงานเมื่อเริ่มระบบ](concepts/spring-profiles.md) |
| คำขอและข้อผิดพลาด | [Servlet Filter และบริบทของคำขอ](concepts/servlet-filters.md) · [ลำดับ Filter ใน Spring Security](concepts/security-filter-chain.md) · [การจับคู่คำขอใน Spring MVC](concepts/spring-mvc.md) · [การตรวจข้อมูลด้วย Jakarta Bean Validation](concepts/bean-validation.md) · [Controller Advice และการจัดการข้อยกเว้น](concepts/exception-handling.md) |
| การเรียกเมธอดและธุรกรรม | [การแยกงานส่วนกลางด้วย Spring AOP](concepts/spring-aop.md) · [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](concepts/spring-proxies.md) · [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](concepts/transaction-propagation.md) · [กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ](concepts/transaction-rollback.md) |
| งานเบื้องหลัง | [Callback เมื่อธุรกรรมสิ้นสุด](concepts/transaction-callbacks.md) · [การตรวจงานตามเวลาและการประสาน Worker](concepts/spring-scheduling.md) |

<a id="angular-frontend"></a>

## ส่วนติดต่อผู้ใช้ด้วย Angular

สมมติว่ามะลิเปิด `/th/history` บนมือถือโดยยังไม่ได้เข้าสู่ระบบ [Angular i18n และการสร้างเว็บแยกภาษา](concepts/angular-i18n.md) เตรียมข้อความที่แปลแล้ว ส่วน [การควบคุมเส้นทางด้วย Functional Guard](concepts/route-guards.md) พาไปหน้าเข้าสู่ระบบ ซึ่ง [การตรวจแบบฟอร์มและสถานะการส่ง](concepts/form-validation.md) ช่วยบอกว่าต้องกรอกช่องไหนอีกบ้าง เมื่อเข้าสู่ระบบแล้วเปิดหน้าประวัติ จะเห็น [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](concepts/responsive-history.md) เป็นการ์ดบนมือถือและเป็นแถวบนคอมพิวเตอร์

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การเริ่มระบบและกำหนดเส้นทางใน Angular | [Standalone Component และการเริ่ม Angular](concepts/angular-bootstrap.md) · [เส้นทางซ้อนและ Router Outlet](concepts/angular-routing.md) · [Lazy Loading และ Dynamic Import](concepts/lazy-loading.md) · [การควบคุมเส้นทางด้วย Functional Guard](concepts/route-guards.md) · [การรับพารามิเตอร์จากเส้นทางเป็น Component Input](concepts/route-inputs.md) · [Dependency Injection ระดับเส้นทาง](concepts/route-providers.md) · [วงจรชีวิต Component และการคืนทรัพยากร](concepts/lifecycle.md) |
| ฟอร์มและการสื่อสารระหว่าง Component | [Reactive Forms และการกำหนดชนิดข้อมูล](concepts/reactive-forms.md) · [การตรวจแบบฟอร์มและสถานะการส่ง](concepts/form-validation.md) · [การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event](concepts/form-events.md) · [การเก็บแบบร่างโอนเงินในหน่วยความจำ](concepts/transfer-draft.md) · [Signal Input, Output และการผูกข้อมูลสองทาง](concepts/component-bindings.md) · [การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect](concepts/role-directive.md) |
| การเรียกข้อมูลผ่าน HTTP ใน Angular | [การส่งพารามิเตอร์ผ่าน HttpClient](concepts/http-client.md) · [การแชร์ผล HTTP ด้วย shareReplay](concepts/observable-sharing.md) |
| HTTP และการจัดการข้อผิดพลาด | [ลำดับการทำงานของ HTTP Interceptor](concepts/http-interceptors.md) · [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](concepts/http-errors.md) · [การแปลงข้อผิดพลาด HTTP ด้วย Either](concepts/either.md) · [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](concepts/angular-stream-client.md) · [การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ](concepts/chunk-recovery.md) |
| RxJS และสถานะแบบ Reactive | [RxJS Observable กับการค้นหาผู้รับเงิน](concepts/rxjs.md) · [การแปลง Observable เป็น Signal](concepts/rxjs-interop.md) · [การยกเลิก Subscription ด้วย takeUntilDestroyed](concepts/subscription-cleanup.md) · [การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS](concepts/rxjs-polling.md) · [การทดสอบ RxJS ด้วย Marble และเวลาจำลอง](concepts/marble-tests.md) · [NgRx DevTools และการปกปิดข้อมูลใน State](concepts/ngrx-devtools.md) |
| ภาษาและการแสดงผล | [Angular i18n และการสร้างเว็บแยกภาษา](concepts/angular-i18n.md) · [การดึงข้อความแปลและตรวจไฟล์ XLIFF](concepts/translation-workflow.md) · [การเลือกภาษาและรักษาเส้นทาง URL](concepts/language-switching.md) · [การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท](concepts/currency-pipe.md) |
| การปรับหน้าจอและการเข้าถึง | [เมนูที่ปรับตามหน้าจอด้วย Tailwind](concepts/responsive-layout.md) · [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](concepts/responsive-history.md) · [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](concepts/template-control-flow.md) · [การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด](concepts/combobox.md) |

<a id="database-and-infrastructure"></a>

## ฐานข้อมูลและโครงสร้างพื้นฐาน

คำขอจากเบราว์เซอร์ถึง nginx ซึ่งส่งต่อชำระเงินไปยังอินสแตนซ์แบ็กเอนด์ อินสแตนซ์นั้นยืมการเชื่อมต่อ PostgreSQL เมื่อการโอนเงิน commit แล้ว ผู้เผยแพร่สามารถส่งเหตุการณ์ที่บันทึกไว้ไปยัง Kafka ได้ การอัปเดตกล่องจดหมายที่ล่าช้าและแถวฐานข้อมูลที่หายไปต้องการการสอบสวนที่แตกต่างกัน

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| โครงสร้างฐานข้อมูลและการย้ายข้อมูล | [การจัดเวอร์ชัน Migration ด้วย Flyway](concepts/flyway.md) · [การย้ายข้อมูลด้วย Java](concepts/java-migrations.md) · [การแยก PostgreSQL Schema ตามโมดูล](concepts/schema-ownership.md) · [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](concepts/database-per-service.md) · [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](concepts/migration-compatibility.md) |
| การค้นหาและการเชื่อมต่อ PostgreSQL | [คีย์หลัก คีย์นอก และข้อกำหนดของตาราง](concepts/relational-constraints.md) · [ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม](concepts/indexing.md) · [ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ](concepts/partial-indexes.md) · [JdbcClient และการผูกพารามิเตอร์ SQL](concepts/jdbc.md) · [JSONB และข้อมูลกำกับเหตุการณ์](concepts/jsonb.md) · [การใช้ UPSERT กับยอดสรุปรายวัน](concepts/upserts.md) · [การใช้ Connection Pool ของ HikariCP](concepts/connection-pooling.md) · [Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้](concepts/database-timeouts.md) |
| Docker และการดูแลระบบขณะทำงาน | [การสร้าง Docker Image แบบหลายขั้น](concepts/docker-images.md) · [โปรไฟล์และไฟล์เสริมของ Docker Compose](concepts/compose-profiles.md) · [Docker Volume และการแยกข้อมูลฐานข้อมูล](concepts/docker-volumes.md) · [การตรวจ Startup, Readiness และ Liveness](concepts/health-checks.md) · [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](concepts/rolling-updates.md) · [GitOps ด้วย Argo CD](concepts/gitops.md) · [การออกเวอร์ชันแบบ Canary](concepts/canary-release.md) |
| nginx และการส่งข้อมูลให้เบราว์เซอร์ | [การใช้ nginx เป็น Reverse Proxy](concepts/nginx-proxy.md) · [การค้นหาบริการและกระจายโหลด](concepts/nginx-balancing.md) · [การส่ง SSE ผ่าน nginx](concepts/nginx-streaming.md) · [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](concepts/spa-routing.md) |
| การดูแล Kafka | [Kafka Broker และ KRaft Controller](concepts/kafka-kraft.md) · [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](concepts/kafka-partitions.md) · [การทำสำเนา Kafka และ In-Sync Replicas](concepts/kafka-replication.md) · [Offset และการจัดสรรพาร์ทิชันใหม่](concepts/kafka-offsets.md) · [การประสานงานระหว่าง Outbox Publisher](concepts/publisher-coordination.md) · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](concepts/event-retention.md) |
| การสำรองและกู้คืนข้อมูล | [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](concepts/logical-backups.md) · [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](concepts/restore-validation.md) · [การจัดเก็บ Write-Ahead Log](concepts/wal-archiving.md) · [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](concepts/base-backups.md) · [การกู้คืนข้อมูลตามจุดเวลา](concepts/pitr.md) |

<a id="choosing-a-local-setup"></a>

### การเลือกชุดบริการสำหรับรันบนเครื่อง

| เป้าหมาย | จัดทำไฟล์กำหนดค่า | การเปลี่ยนแปลงอะไรบ้าง |
| --- | --- | --- |
| รันแอปพลิเคชันจาก IDE | [ไฟล์พื้นฐาน](../../docker-compose.yml) | บริการ PostgreSQL สองตัว ตัวกลาง Kafka และ Redis |
| รันแอปพลิเคชันทั้งหมดในคอนเทนเนอร์ | ไฟล์พื้นฐานพร้อมโปรไฟล์ `app` | เพิ่มบริการ Java ทั้งสองตัวและ nginx ที่ให้บริการ Angular บนพอร์ตโฮสต์ 8088 |
| ตรวจสอบเมตริกของโครงสร้างพื้นฐาน | [การซ้อนทับการเฝ้าติดตาม](../../docker-compose.monitoring.yml) พร้อมโปรไฟล์ `observability` | เพิ่มตัวส่งออกและระบบตรวจสอบฐานข้อมูลไปพร้อมกับบริการตรวจสอบพื้นฐาน |
| ศึกษาการเปลี่ยนผ่านของตัวกลาง | [การซ้อนทับคลัสเตอร์](../../docker-compose.kafka-cluster.yml) พร้อมโปรไฟล์ `app` | ใช้โหนดตัวกลาง/คอนโทรลเลอร์สามโหนดและที่อยู่เฉพาะของตัวกลาง Docker เท่านั้น |
| กู้คืนสถานะกระเป๋าเงินในภายหลัง | [การซ้อนทับ PITR](../../docker-compose.pitr.yml) | เปิดใช้งานการเก็บ WAL ของกระเป๋าเงิน การสำรองข้อมูลพื้นฐานยังคงต้องทำอยู่ |

การซ้อนทับขยายไฟล์พื้นฐาน เพื่อตรวจสอบตัวอย่างโดยไม่ต้องเริ่มคอนเทนเนอร์ ให้รัน `docker compose -f docker-compose.yml -f docker-compose.pitr.yml config --services` จากรากของรีพอซิทอรี

<a id="recovery-choices"></a>

### ทางเลือกในการกู้คืนระบบ

| คำถาม | หลักฐานที่จำเป็น | ขอบเขต |
| --- | --- | --- |
| สามารถโหลดดัมพ์ล่าสุดได้หรือไม่ | [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](concepts/logical-backups.md), ตรวจสอบ checksum หากมีและ [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](concepts/restore-validation.md) | ใช้ฐานข้อมูลเดียวในดัมพ์สแนปช็อต สำรองและทดสอบฐานข้อมูลแจ้งเตือนแยกกัน |
| สามารถตรวจสอบช่วงเวลาก่อนเกิดข้อผิดพลาดได้หรือไม่ | ต้องมี [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](concepts/base-backups.md) ที่เสร็จก่อนเวลาเป้าหมาย และมี [การจัดเก็บ Write-Ahead Log](concepts/wal-archiving.md) ต่อเนื่องจนถึงเวลานั้น | [การกู้คืนข้อมูลตามจุดเวลา](concepts/pitr.md) สร้างสำเนาฐานข้อมูลกระเป๋าเงินแยกออกมา ไม่ย้อนกลับ Kafka กล่องรับเข้า หรือคีย์แอปพลิเคชัน |
| สามารถกู้คืนจากกรณีสูญเสียคอมพิวเตอร์ได้หรือไม่ | มีสำเนาข้อมูลแยกอิสระและเข้าถึงคีย์การเข้ารหัสที่ถูกต้อง | อาร์ไคฟ์ท้องถิ่นและ Docker volumes เพียงอย่างเดียวแบ่งปันโดเมนความล้มเหลวของโฮสต์ |

**PowerShell 7 บน Windows** [การค้นหาจากคลังเก็บ](../../scripts/pitr-restore.ps1#L53-L58) ปัจจุบันส่งผ่านเทมเพลต Docker แบบมีเครื่องหมายคำพูด ด้วย PowerShell 7.7.0 และการจัดการอาร์กิวเมนต์แบบดั้งเดิม Docker ปฏิเสธเทมเพลตก่อนเริ่ม replay การเรียกใช้ต่อไปนี้กำหนดขอบเขตการจัดการอาร์กิวเมนต์แบบดั้งเดิมไปยังบล็อกสคริปต์นี้ ใช้เวลาประทับในหน้าต่างอาร์ไคฟ์จริงพร้อมเขตเวลาแบบชัดเจน เริ่มต้นคอนเทนเนอร์กู้คืนแยกและขอ WAL switch บนแหล่งที่มา

```powershell
& {
    $PSNativeCommandArgumentPassing = 'Legacy'
    .\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'
}
```

**สิ่งที่การฝึกซ้อมตรวจสอบ** PostgreSQL 18 fixture แยกเดี่ยวมีมาร์กเกอร์โอนย้ายหนึ่งตัวในฐานสำรองหลัก มาร์กเกอร์ที่สองถูกเขียนก่อนเป้าหมายและมาร์กเกอร์ที่สามหลังจากนั้น การกู้คืนส่งคืนมาร์กเกอร์สองตัวพอดีและศูนย์ความคลาดเคลื่อนของ ledger ทดสอบสคริปต์ด้วยข้อมูลสังเคราะห์ [การซ้อมสำรองและกู้คืนข้อมูล](concepts/restore-tests.md) ตรวจสอบฐานข้อมูลที่โยกย้ายแยกกัน การฝึกซ้อมใด ๆ ไม่แสดงการกู้คืนระบบกระจายทั้งหมด

<a id="testing-and-continuous-integration"></a>

## การทดสอบและ Continuous Integration

นักพัฒนาเปลี่ยนขีดจำกัดการโอนรายวัน การทดสอบหน่วยตรวจสอบ satang สุดท้ายที่แน่นอน การทดสอบฐานข้อมูลตรวจสอบการชำระเงินที่แข่งขันกัน และ PIT ถามว่าการเปลี่ยนแปลงในการเปรียบเทียบจะถูกตรวจจับหรือไม่ แต่ละการตรวจสอบให้หลักฐานที่แตกต่างกัน

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การทดสอบ Java | [JUnit และการทดสอบค่าขอบเขต](concepts/junit.md) · [การจำลอง Repository ด้วย Mockito](concepts/mockito.md) · [Testcontainers และการเชื่อมบริการเข้ากับ Spring](concepts/testcontainers.md) · [การทดสอบ Spring Boot ด้วย MockMvc](concepts/mockmvc.md) · [การทดสอบคำขอที่เกิดพร้อมกัน](concepts/concurrency-tests.md) · [การจำลองความขัดข้องและทดสอบการฟื้นตัว](concepts/chaos-testing.md) · [การซ้อมสำรองและกู้คืนข้อมูล](concepts/restore-tests.md) |
| สถาปัตยกรรมและสัญญาข้อมูล | [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](concepts/archunit.md) · [การทดสอบขอบเขตความเป็นเจ้าของตาราง](concepts/table-ownership.md) · [กฎ ESLint สำหรับสถาปัตยกรรม Angular](concepts/eslint-boundaries.md) · [การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript](concepts/openapi-tests.md) · [การทดสอบสัญญาเหตุการณ์ Kafka](concepts/event-contracts.md) |
| การทดสอบบนเบราว์เซอร์และประสิทธิภาพ | [การทดสอบด้วย Angular TestBed และ Vitest](concepts/vitest.md) · [การทดสอบบนเบราว์เซอร์ด้วย Playwright](concepts/playwright.md) · [การตรวจการเข้าถึงอัตโนมัติด้วย axe](concepts/accessibility-tests.md) · [การทดสอบโหลดด้วย k6](concepts/k6.md) |
| คุณภาพและความครอบคลุมของชุดทดสอบ | [การจัดรูปแบบและตรวจโค้ดแบบสถิต](concepts/style-checks.md) · [การวัดความครอบคลุมด้วย JaCoCo และ LCOV](concepts/coverage.md) · [การทดสอบคุณภาพชุดทดสอบด้วย PIT](concepts/mutation-testing.md) · [SonarQube Cloud และเกณฑ์คุณภาพ](concepts/sonarqube.md) · [ขีดจำกัดขนาดไฟล์ของ Angular Production Build](concepts/bundle-budgets.md) |
| การผสานรวมต่อเนื่อง | [GitHub Actions และการกรองตามเส้นทางไฟล์](concepts/github-actions.md) · [งาน Build และแคช Dependency ใน CI](concepts/ci-builds.md) · [รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด](concepts/ci-artifacts.md) · [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](concepts/ci-delivery.md) · [การตรวจสอบบนเครื่องด้วย PowerShell](concepts/local-verification.md) · [การทดสอบ Workflow และกฎแจ้งเตือน](concepts/monitoring-tests.md) |
| การตรวจสอบความปลอดภัย | [Dependabot และ npm audit](concepts/dependency-updates.md) · [การสแกน Repository และ Image ด้วย Trivy](concepts/trivy.md) · [การตรวจ Dependency ด้วย OWASP Dependency-Check](concepts/dependency-check.md) · [การตรวจระบบขณะทำงานด้วย OWASP ZAP](concepts/zap-baseline.md) |

<a id="which-workflow-should-i-look-for"></a>

### ควรเปิดดู Workflow ไหน

| Workflow | เมื่อมันทำงาน | หลักฐานที่ต้องตรวจสอบ |
| --- | --- | --- |
| [CI เบื้องหลัง](../../.github/workflows/backend-ci.yml) | การเปลี่ยนแปลงฝั่งหลัง, เหตุการณ์, OpenAPI หรือเวิร์กโฟลว์ที่ตรงกัน | การตรวจสอบ Java, ทดสอบ, JaCoCo และรายงาน PIT |
| [CI บริการแจ้งเตือน](../../.github/workflows/notification-ci.yml) | บริการ, เหตุการณ์, การแจ้งเตือน OpenAPI หรือการเปลี่ยนแปลงเวิร์กโฟลว์ที่ตรงกัน | การทดสอบบริการ, การตรวจสอบสัญญา และ JaCoCo |
| [CI ด้านหน้า](../../.github/workflows/frontend-ci.yml) | ฝั่งหน้า, ฝั่งหลัง, OpenAPI snapshot หรือการเปลี่ยนแปลงเวิร์กโฟลว์ | Lint, format, ความเข้ากันได้ของ API, Vitest และการสร้าง production build |
| [E2E](../../.github/workflows/e2e.yml) | การเปลี่ยนแปลงแอปพลิเคชัน, ไฟล์ Compose หลัก หรือเวิร์กโฟลว์ E2E | การทดสอบ Chromium, รายงานความล้มเหลว และบันทึก container |
| [Security](../../.github/workflows/security.yml) | Pull requests, การ push ที่เหมาะสม, ตารางเวลาสัปดาห์ และการส่งมอบด้วยตนเอง | การตรวจสอบเวิร์กโฟลว์และการตรวจสอบการติดตาม, การตรวจสอบแพ็กเกจและภาพ, รายงาน ZAP. Dependency-Check ทำงานเฉพาะตามตารางเวลาหรือการส่งมอบด้วยตนเอง |
| [SonarQube Cloud](../../.github/workflows/sonar.yml) | การ push ไปยัง main และเหตุการณ์ pull request ที่เลือก ขึ้นอยู่กับตัวแปรของ repository | ผลลัพธ์การสแกนและ Cloud quality gate แยกต่างหากสำหรับ revision ที่วิเคราะห์ |

ไตรภาคแรกสี่ workflows ใช้ path filters สำหรับ pull requests และสำหรับ pushes บน `main` และ `refactor/**`. Security ใช้สาขา push เหล่านี้โดยไม่มี path filter. ตารางนี้บรรยายการกำหนดค่าที่ตรวจสอบแล้ว ซึ่งไม่สามารถยืนยันการป้องกันสาขาแบบเรียลไทม์, การอัปโหลดที่สำเร็จ หรือผลการสแกนปัจจุบันได้

สแต็ก E2E และความปลอดภัยทำงานชั่วคราวบน CI runners. ไตรภาคหก workflows นี้ไม่มีงาน release สำหรับ staging หรือ production. ดู [การตรวจสอบบนเครื่องด้วย PowerShell](concepts/local-verification.md) สำหรับการตรวจสอบ Windows และ [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](concepts/ci-delivery.md) สำหรับวงจรชีวิตของ runner
