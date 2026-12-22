# Digital Wallet — Step 15 | Angular & Spring Boot Advanced Concepts

**สถานะ ณ 2026-12-19** · Backlog สำหรับส่งต่อ · 12/12 งานเสร็จ · เริ่มอ่านที่ T15-01

เป้าหมายคือฝึก 8 concepts ผ่านฟีเจอร์ที่ใช้จริงใน Digital Wallet จำลองสกุล THB ผู้ใช้ขอให้บันทึกแผนเท่านั้น ยังไม่ได้อนุมัติการลงมือทำทั้งชุด ชื่อไฟล์ใหม่และรูปแบบ API ในแผนเป็นข้อเสนอ

## เริ่มงานต่อ

1. อ่าน [AGENTS.md](AGENTS.md) และ [PROGRESS.md](PROGRESS.md) แล้วตรวจ `git status --short` และ `git log -1 --oneline` ก่อนแก้ไข
2. ตอนส่งต่อ HEAD อยู่ที่ `67b302f` มี 149 รายการใน working tree ก่อนสร้างไฟล์นี้ รวมงานหลัง Step 11 ที่ยังไม่ commit ให้ใช้โค้ดใน working tree เป็นฐาน รักษางานเดิมไว้และอย่ารวมเข้า commit โดยพลการ
3. เมื่อผู้ใช้สั่งเริ่ม ให้ทำทีละงานตามลำดับด้านล่าง เสนอแผนสั้น ๆ และรออนุมัติก่อนทำ scaffolding ขนาดใหญ่หรือแก้ข้าม layer ตาม AGENTS.md ตรวจว่าเลข Step 15 ยังว่างก่อนลงบันทึก milestone
4. ทุกงานให้สอนเป็นภาษาไทย อธิบายปัญหาเดิม เหตุผลที่เลือก concept, data flow, ตัวอย่างก่อนและหลังจากโค้ดจริง พร้อมคำถามทบทวน บันทึกไฟล์ที่แก้ ผลทดสอบ และงานค้างท้ายเอกสารนี้

## รายการงาน

| เสร็จ | ID | งาน | Priority | ระดับ |
|---|---|---|---|---|
| [x] | T15-01 | THB Currency Custom Pipe | P0 | ง่าย |
| [x] | T15-02 | Role-based UI Directive | P0 | ง่าย |
| [x] | T15-03 | Browser Permission & Capability | P0 | กลาง |
| [x] | T15-04 | Receipt Download, Save As & Share | P1 | กลาง |
| [x] | T15-05 | Desktop Notifications | P1 | กลาง |
| [x] | T15-06 | Recipient Autocomplete ด้วย RxJS | P0 | กลาง |
| [x] | T15-07 | Wallet State ด้วย NgRx Store | P0 | ยาก |
| [x] | T15-08 | Transaction History ด้วย NgRx Effects | P1 | ยาก |
| [x] | T15-09 | Angular i18n ภาษาไทยและอังกฤษ | P0 | ยาก |
| [x] | T15-10 | Spring AOP Execution Timing | P0 | กลาง |
| [x] | T15-11 | Spring Cache สำหรับ Monthly Summary | P0 | กลาง |
| [x] | T15-12 | Spring Batch Monthly Statements | P1 | ยาก |

**ลำดับที่เกี่ยวข้องกัน** T15-03 รองรับ T15-04 และ T15-05 ส่วน T15-07 วางโครงให้ T15-08 เตรียม locale ใน T15-01 เพื่อใช้ต่อใน T15-09 ตกลงนิยามรอบเดือนและยอดรวมให้ตรงกันใน T15-11 และ T15-12

## Phase A — Angular Custom Pipes & Directives

### T15-01 — THB Currency Custom Pipe

เริ่มจาก [Receipt](frontend/src/app/features/receipt/receipt.component.ts), [PNG renderer](frontend/src/app/features/receipt/receipt-image.ts) และ [Transfer](frontend/src/app/features/transfer/transfer.component.ts) ที่จัดรูปแบบจำนวนเงินแยกกัน

- [ ] สร้าง pure `ThbCurrencyPipe` ใน `shared/pipes` ใช้ `PipeTransform`, `LOCALE_ID` และ formatter กลางที่ Canvas เรียกได้โดยตรง
- [ ] รองรับ number, decimal string, null, โหมด code และ symbol รวมทั้ง locale ไทยและอังกฤษ แยกการแสดงผลออกจากการคำนวณเงิน
- [ ] เปลี่ยนจุดแสดงเงินใน Dashboard, Transfer, History, Receipt, Admin และ PNG โดยไม่เปลี่ยนค่าใน API
- [ ] ทดสอบศูนย์ ค่าติดลบ ค่าว่าง และ decimal string ขนาด NUMERIC(19,2) หลีกเลี่ยงการแปลง string ขนาดใหญ่ผ่าน Number จนเสียสตางค์

**เกณฑ์ผ่าน** `{{ amount | thbCurrency }}` แสดง 1,500.00 THB สำหรับ 1500 ในรูปแบบอังกฤษ โหมด symbol แสดง ฿1,500.00 และ null แสดง — ยอดใน PNG ตรงกับหน้าเว็บ

### T15-02 — Role-based UI Directive

เริ่มจาก [App Shell](frontend/src/app/core/layout/app-shell.component.ts), [AuthService](frontend/src/app/core/auth/auth.service.ts) และ [Route Guards](frontend/src/app/core/guards/auth.guard.ts)

- [ ] ตรวจชื่อ role จริงจาก model สร้าง structural directive `*appHasRole` ด้วย signal input, `TemplateRef` และ `ViewContainerRef` รองรับ role เดียวหรือหลาย role
- [ ] ใช้กับเมนู Admin และ User ทั้ง desktop/mobile ให้เปลี่ยนตาม session โดยไม่สร้าง view ซ้ำ
- [ ] คง route guards และการตรวจสิทธิ์บน backend ไว้เสมอ การซ่อน UI ไม่ได้ป้องกันการเรียก API

**เกณฑ์ผ่าน** ทดสอบ Guest, User, Admin และการ logout แล้วเปลี่ยนบัญชี เมนูเก่าต้องหาย ผู้ไม่มีสิทธิ์เปิด URL หรือเรียก Admin API โดยตรงไม่ได้

### T15-03 — Browser Permission & Capability

| การกระทำ | การจัดการ |
|---|---|
| Download PNG/PDF ด้วยลิงก์ download | ไม่ต้องขอ Storage Permission เอง Browser อาจถามตำแหน่งบันทึก |
| Save As | ตรวจว่ามี file picker ให้ผู้ใช้เลือกไฟล์และอนุญาตผ่าน Browser |
| Bell และ Toast ในเว็บ | ไม่ต้องขอ Notification Permission |
| Desktop Notification | ขอสิทธิ์เมื่อผู้ใช้กดเปิดใน secure context |
| Admin Console | ใช้ role ใน T15-02 |

- [ ] แยก `BrowserCapabilityService` ออกจาก `BrowserPermissionService` ใน `core/permissions` ตรวจ secure context และ feature detection ราย API
- [ ] ใช้ Signals แสดงสถานะ granted, denied, prompt, unsupported แปลง Notification.permission ค่า default เป็น prompt ใน model ของแอป
- [ ] สร้าง `appBrowserCapability` และ `appPermissionState` ใน `shared/directives` สำหรับแสดงหรือปิดการใช้งาน UI ไม่เรียกขอสิทธิ์ตอนสร้าง directive
- [ ] Mock Browser APIs ทดสอบกรณีไม่มี Permissions API โดยยังตรวจ API เฉพาะทางได้

**เกณฑ์ผ่าน** เปิดหน้าแล้วไม่เกิด permission prompt เมื่อไม่รองรับหรือถูกปฏิเสธ ผู้ใช้ยังใช้งาน Download และ Bell ได้

### T15-04 — Receipt Download, Save As & Share

- [ ] รักษา [downloadCanvas](frontend/src/app/features/receipt/receipt-image.ts) ที่ใช้ Blob และลิงก์ download เป็น fallback
- [ ] เพิ่ม Save As ด้วย `showSaveFilePicker()` จาก click โดยตรงก่อนงาน async ที่อาจทำให้ user activation หมดอายุ เขียน PNG และปิด writable stream
- [ ] เพิ่ม Share Receipt เมื่อ `navigator.canShare` รองรับไฟล์ที่เตรียมไว้ ให้ผู้ใช้เลือกปลายทางเอง
- [ ] แยกการยกเลิกออกจากข้อผิดพลาดและการปฏิเสธสิทธิ์ ไม่เริ่ม download เองเมื่อผู้ใช้ยกเลิก

**เกณฑ์ผ่าน** Playwright ตรวจชื่อไฟล์และ PNG ที่ดาวน์โหลดได้จริง ใช้ mock ทดสอบ picker/share สำเร็จ ยกเลิก ถูกปฏิเสธ และไม่มี API

### T15-05 — Desktop Notifications

ใช้ [NotificationStreamService](frontend/src/app/core/services/notification-stream.service.ts) และ [Notification Bell](frontend/src/app/shared/notifications/notification-bell.component.ts) เดิม เส้นทางข้อมูลคือ Kafka → notification ในฐานข้อมูล → SSE → Bell / Toast / Desktop

- [ ] เพิ่มตัวเลือกเปิดปิดใน Account แยก preference ของบัญชีออกจากสิทธิ์ระดับเว็บไซต์ ขอสิทธิ์เมื่อกด Enable เท่านั้น
- [ ] เชื่อม stream เดิมสำหรับเงินเข้าและโอนสำเร็จตาม event ที่มีจริง ป้องกัน event ซ้ำเมื่อ reconnect และหยุดรับเมื่อ logout
- [ ] ใช้ข้อความทั่วไปบน lock screen ไม่เปิดเผยยอด เลขบัญชี หรือ OTP เมื่อ denied ให้บอกวิธีเปลี่ยนการตั้งค่าโดยไม่ถามซ้ำ

**เกณฑ์ผ่าน** ทดสอบ granted, denied, default, unsupported, ปิดการแจ้งเตือน และส่ง event เดิมซ้ำ Bell ยังคงทำงาน ขอบเขตแรกคือ desktop ขณะเว็บเปิดอยู่ เก็บ Web Push หลังปิดเว็บไว้เป็นงานถัดไป

อ่านเพิ่ม [MDN download](https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/a), [File Picker](https://developer.mozilla.org/en-US/docs/Web/API/Window/showSaveFilePicker) และ [Notifications](https://developer.mozilla.org/en-US/docs/Web/API/Notifications_API/Using_the_Notifications_API)

## Phase B — Advanced RxJS

### T15-06 — Recipient Search Autocomplete

เริ่มจาก [RecipientApiService](frontend/src/app/core/services/recipient-api.service.ts) ซึ่งมี listSaved() และ lookup() แล้ว ตรวจ [Transfer form](frontend/src/app/features/transfer/transfer.component.ts) ก่อนปรับ

- [ ] สร้าง `RecipientAutocompleteComponent` ค้นหาชื่อเล่นหรือข้อมูลบัญชีที่บันทึกไว้ แสดงเลขแบบปิดบังและกรองธนาคารได้
- [ ] เสนอเพิ่ม query และ limit ให้ GET /api/v1/recipients/saved โดยรักษา behavior เดิมเมื่อไม่ส่ง query จำกัดข้อมูลตามเจ้าของจาก JWT เสมอ ห้ามค้นหาบัญชีทั่วระบบหรือเรียก lookup() ทุก keystroke
- [ ] ใช้ map ตัดช่องว่าง, debounceTime(300), distinctUntilChanged, combineLatest กับ bank filter และ switchMap ยกเลิกผลเก่า
- [ ] ใช้ startWith สำหรับสถานะเริ่มต้น วาง catchError ใน inner stream ให้ค้นหาครั้งต่อไปได้ ใช้ shareReplay เมื่อมีหลาย subscriber และ takeUntilDestroyed สำหรับ subscription ที่จัดการเอง
- [ ] มี loading, empty, error, keyboard navigation, accessible combobox และเลือกผู้รับเพื่อเติม Transfer Form โดยคงขั้นตรวจผู้รับก่อนโอน

**เกณฑ์ผ่าน** Marble tests จำลองพิมพ์เร็ว คำซ้ำ ผลเก่ามาช้า และค้นหาต่อหลัง error ทดสอบ backend ว่าบัญชี A อ่านผู้รับของ B ไม่ได้ และ E2E เลือกผู้รับด้วย keyboard ได้

## Phase C — NgRx

### T15-07 — Wallet State Management

เริ่มจาก [Dashboard](frontend/src/app/features/dashboard/dashboard.component.ts), [WalletApiService](frontend/src/app/core/services/wallet-api.service.ts) และ [App Config](frontend/src/app/app.config.ts)

- [ ] ตรวจ peer dependencies กับ Angular 22.3 ก่อนเลือกเวอร์ชัน NgRx ลงทะเบียน Store และ Effects ใน standalone providers
- [ ] เสนอ `features/wallet/store` แยก state, actions, reducer, selectors, effects และ facade
- [ ] ให้ Dashboard อ่าน balance, loading, error ผ่าน selectors โหลดใหม่หลัง Transfer และ Top-up สำเร็จ ใช้ยอดจาก server
- [ ] คง Modal/Tab ใน Signals, Form ใน Reactive Forms และ token ใน Auth Service เดิม เปิด DevTools เฉพาะ dev และปกปิดข้อมูลละเอียดอ่อน
- [ ] ยกเลิก request และล้าง state เมื่อ logout หรือสลับบัญชี

**เกณฑ์ผ่าน** ทดสอบ reducer, selectors, effects และ Dashboard ทั้ง success และ failure รวมถึง response ของบัญชีเก่าที่กลับมาหลัง logout ต้องไม่เติม Store ของบัญชีใหม่

### T15-08 — Transaction History ด้วย NgRx Effects

- [ ] ต่อจาก T15-07 ที่ [History](frontend/src/app/features/history/history.component.ts) ใช้ NgRx Entity เก็บธุรกรรมตาม ID พร้อม pagination, date range และ type filter
- [ ] ใช้ memoized selectors และ facade แยก UI จากการโหลดข้อมูล ใช้ switchMap เปลี่ยนชุดผลลัพธ์ตาม filter และ exhaustMap กันโหลดหน้าถัดไปซ้ำภายใน filter เดียวกัน
- [ ] Reset pagination เมื่อเปลี่ยนเงื่อนไข refresh หลังทำรายการสำเร็จ ล้างทุก entity เมื่อเปลี่ยนบัญชี

**เกณฑ์ผ่าน** Effects และ integration tests ครอบคลุมกดโหลดซ้ำ เปลี่ยน filter ระหว่างโหลด ข้อมูลซ้ำข้ามหน้า error/retry และสลับบัญชี

## Phase D — Angular i18n

### T15-09 — ภาษาไทยและอังกฤษ

- [ ] ใช้ Angular built-in i18n และ @angular/localize กำหนด source locale ภาษาอังกฤษและ localized build ภาษาไทย แยก XLIFF พร้อม ID ที่คงที่
- [ ] แปล Auth, Navigation, Dashboard, Transfer, History, Receipt, Account, Admin และข้อความ accessibility รวมถึงข้อความที่สร้างใน TypeScript และ PNG
- [ ] Map validation และ API error code เป็นข้อความตามภาษา คง code และ requestId ไว้
- [ ] ทดสอบวัน เวลา ปีปฏิทิน จำนวนพหูพจน์ และ THB จาก T15-01 คงสกุลเงินเดิม
- [ ] เพิ่ม language switcher จำภาษาที่เลือก โหลด localized build และรักษา route ที่เข้าถึงได้โดยไม่ส่งต่อข้อมูลลับ

**เกณฑ์ผ่าน** Build ทั้งสองภาษาผ่าน ตรวจ missing translations และ E2E เส้นทาง Login → Transfer → Receipt ทั้งไทยและอังกฤษ ตรวจข้อความล้นบนมือถือ

## Phase E — Spring Boot

### T15-10 — Spring AOP Execution Timing

ตรวจ [pom.xml](backend/pom.xml), [TransferUseCase](backend/src/main/java/com/example/wallet/application/usecase/TransferUseCase.java) และ [MicrometerWalletMetrics](backend/src/main/java/com/example/wallet/adapter/out/metrics/MicrometerWalletMetrics.java) ก่อนเพิ่ม instrumentation

- [ ] ตรวจ dependency AOP ที่รองรับ Spring Boot 4.2 สร้าง annotation @TrackExecutionTime โดยไม่ให้ application พึ่ง adapter/config วาง aspect ในชั้นนอก
- [ ] ใช้ @Around กับ ProceedingJoinPoint วัดเวลาด้วย monotonic clock เรียก proceed ครั้งเดียว คืนค่าเดิมและส่ง exception เดิมต่อ
- [ ] บันทึก operation, duration และ outcome เท่านั้น ห้าม log args, payload, password หรือ token ใช้ tag ที่มีจำนวนค่าจำกัด ตรวจ metrics เดิมก่อนต่อ Grafana
- [ ] อธิบาย pointcut, advice, proxy, self-invocation และกำหนดลำดับกับ @Transactional ให้ชัดว่านับเวลา commit หรือไม่

**เกณฑ์ผ่าน** ทดสอบผ่าน Spring proxy ทั้ง success/failure ไม่มี metric ซ้ำ ตรวจ rollback และข้อยกเว้น noRollbackFor เดิมของ OTP ไม่เปลี่ยน

### T15-11 — Spring Cache สำหรับ Monthly Summary

เลือกสรุปเดือนปิดรอบแทน Bank Directory เพราะ [BankController](backend/src/main/java/com/example/wallet/adapter/in/web/BankController.java) อ่าน catalog จาก configuration และ frontend แชร์รายการผ่าน shareReplay อยู่แล้ว

- [ ] นิยามรอบเดือน Asia/Bangkok แบบรวมต้นเดือนและไม่รวมต้นเดือนถัดไป ใช้ ledger เป็นแหล่งยอดรวม ตรวจ ownership ก่อนเข้า cache ทุกครั้ง
- [ ] เพิ่ม Spring Cache ด้วย Redis เดิม แยก prefix จาก rate limiter กำหนด TTL และ key ตาม wallet ID กับปีเดือน
- [ ] ใช้ @Cacheable สำหรับอ่าน, @CacheEvict หลัง commit เมื่อข้อมูลต้นทางเปลี่ยน และ @CachePut ในเส้นทาง refresh ที่คำนวณใหม่
- [ ] Redis ล่มให้ fallback ไปฐานข้อมูลเฉพาะ report cache โดยไม่เปลี่ยนนโยบาย rate limit เก็บ metrics hit/miss และ error
- [ ] ห้ามใช้ cache นี้ตัดสินยอดที่โอนได้ สิทธิ์ OTP หรือ idempotency

**เกณฑ์ผ่าน** Redis Testcontainers ตรวจจำนวน query ตอน miss/hit, TTL, refresh, eviction, Redis ล่ม และแยก wallet รวมถึงผู้ไม่มีสิทธิ์ขณะ cache อุ่นอยู่

### T15-12 — Spring Batch Monthly Statements

ต่อยอด [StatementPdfWriter](backend/src/main/java/com/example/wallet/adapter/in/web/StatementPdfWriter.java) และการดาวน์โหลด PDF เดิม ใช้นิยามเดือนร่วมกับ T15-11 โดยอ่านข้อมูลต้นทางที่เชื่อถือได้

- [ ] ตรวจ Spring Batch ที่เข้ากับ Boot 4.2 ใช้ Flyway migration ใหม่สำหรับ metadata และผลลัพธ์ ตรวจเลขล่าสุดก่อนสร้าง ตอนส่งต่อพบ V17 ห้ามแก้ migration ที่ใช้ไปแล้ว
- [ ] กำหนด MonthlyStatementJob, JobLauncher, JobRepository และ identifying JobParameters ตามรอบเดือน ตั้ง scheduler ใน Asia/Bangkok ป้องกันรันซ้อน
- [ ] ใช้ ItemReader อ่าน wallet ตามลำดับคงที่ → ItemProcessor คำนวณและสร้าง PDF → ItemWriter บันทึกผลเป็น chunk กำหนด chunk size และ checkpoint ใน ExecutionContext
- [ ] บังคับ unique ต่อ wallet และเดือน กำหนดการเก็บไฟล์แบบ private ตรวจสิทธิ์ตอนดาวน์โหลด คงการดาวน์โหลดเดิมระหว่างเปลี่ยนระบบ
- [ ] Retry เฉพาะ transient failure แบบจำกัดครั้ง รองรับ restart จาก checkpoint ใช้ outbox และ dedup สำหรับแจ้งเตือนหลังบันทึกสำเร็จ
- [ ] เพิ่ม Admin Job History และ Manual Retry ตรวจสิทธิ์ที่ backend บันทึก audit และอัปเดต API contract รวมถึง UI สองภาษา

**เกณฑ์ผ่าน** จำลองล้มกลาง job แล้ว restart ตรวจยอดตรง ledger ไม่มี PDF หรือ notification ซ้ำ ทดสอบเดือนข้ามปี ขอบเขตเวลาไทย wallet ไม่มีรายการ และผู้ใช้ทั่วไปสั่ง retry ไม่ได้

## ข้อกำหนดร่วมและการตรวจรับ

- รักษา Clean Architecture, JdbcClient, BigDecimal scale 2 และ PostgreSQL NUMERIC(19,2) ใช้ JWT เป็นแหล่งตัวตนเสมอ ห้ามเปลี่ยนลำดับ lock → idempotency → ตรวจยอด และ transaction ของ ledger/audit/outbox ห้ามส่ง Kafka ใน transfer transaction
- หากเปลี่ยน API ให้แก้ DTO, validation, ProblemDetail, tests, OpenAPI snapshot, Angular models และ PROGRESS.md พร้อมกัน ตรวจ [API contract](docs/openapi.json) และ generated types
- ก่อนส่งมอบ milestone ให้รันชุดตรวจตาม AGENTS.md จาก root ใน PowerShell ตรวจ exit code ทุกคำสั่ง ใช้ Docker สำหรับ Testcontainers และเตรียม environment ตาม [README](README.md) ก่อน E2E

```powershell
Push-Location backend
.\mvnw.cmd spotless:apply checkstyle:check verify
Pop-Location

Push-Location frontend
npm run lint
npm run format:check
npm test -- --watch=false
npm run build
npm run api:check
npm run e2e
Pop-Location
```

- ตรวจ diff หลัง formatter เพื่อแยกงานเดิมออกจากงานใหม่ อัปเดต PROGRESS.md เมื่อจบ milestone บันทึกผลจริง รวมสิ่งที่ยังทดสอบไม่ได้ ห้ามนำผลทดสอบของ Step ก่อนหน้ามานับเป็นผลของ Step 15

## บันทึกสำหรับส่งต่อรอบถัดไป

| วันที่ | Task | สถานะ | ไฟล์ / ผลตรวจ | งานถัดไป |
|---|---|---|---|---|
| 2026-12-19 | เตรียม backlog | เอกสารเท่านั้น | STEP_15_HANDOFF.md ยังไม่มีการแก้ application | เริ่ม T15-01 เมื่อผู้ใช้สั่ง |
| 2026-12-19 | T15-01 | เสร็จ | `shared/money/thb-format.ts` + `ThbCurrencyPipe` ใช้แทน `| number: '1.2-2'` ทุกหน้า และใน PNG (decimal string ส่งเข้า Intl ตรง ๆ ไม่ผ่าน float) | — |
| 2026-12-19 | T15-02 | เสร็จ | `*appHasRole` (signal input + effect, สร้าง view ครั้งเดียว) ใช้ใน App Shell desktop/mobile และ Account; `AuthService.role` | guards/backend ไม่เปลี่ยน |
| 2026-12-19 | T15-03 | เสร็จ | `core/permissions`: `BROWSER_WINDOW`, `BrowserCapabilityService`, `BrowserPermissionService` (default→prompt, ฟัง Permissions API onchange); directives `*appBrowserCapability` (+else) และ `[appPermissionState]` | — |
| 2026-12-19 | T15-04 | เสร็จ (unit) | `ReceiptExportService` Save As (`showSaveFilePicker`) / Share (`canShare` files) แยก cancelled/denied/unsupported/failed; PNG เตรียมล่วงหน้าหลังโหลด เพื่อให้เรียกใน user activation; ปุ่ม download เดิมเป็น fallback | Playwright ตรวจไฟล์ PNG ยังไม่ได้เพิ่ม |
| 2026-12-19 | T15-05 | เสร็จ | `DesktopNotificationService` (preference ต่อบัญชี + permission แยกกัน, ขอสิทธิ์เฉพาะตอนกด, dedup ตาม id, ล้างเมื่อสลับบัญชี, ข้อความไม่มียอดเงิน, แสดงเฉพาะเมื่อแท็บอยู่เบื้องหลัง) + การ์ดใน Account | Web Push หลังปิดเว็บ |
| 2026-12-19 | T15-06 | เสร็จ (unit) | backend: `GET /recipients/saved?q&bankCode&limit` (เฉพาะเจ้าของ, ILIKE escape `%`/`_`, limit 1–20, ไม่ส่ง param = พฤติกรรมเดิม) + test เจ้าของแยกกัน; frontend: `createRecipientSearch` (map/debounceTime/distinctUntilChanged/combineLatest/switchMap/catchError ภายใน/startWith/shareReplay) + marble tests 4 กรณี, `RecipientAutocompleteComponent` combobox + keyboard | E2E keyboard ยังไม่ได้เพิ่ม |
| 2026-12-19 | T15-07 | เสร็จ | NgRx 22.0.1 (peer @angular/core ^22): `features/wallet/store` actions/reducer (createFeature)/effects (functional)/facade, `SessionActions.userChanged` จาก `AuthService.user` (startWith = sync), takeUntil + userId tag กันคำตอบบัญชีเก่า, DevTools เฉพาะ dev พร้อม sanitizer; Dashboard/Transfer อ่านผ่าน facade | — |
| 2026-12-19 | T15-08 | เสร็จ | `features/history/store`: EntityAdapter (sort createdAt desc, upsert กันซ้ำข้ามหน้า), switchMap สำหรับหน้าแรก/filter/refresh/`moneyMoved`, exhaustMap สำหรับ Load more (ต่อจาก cursor feed ของ Step 14 T2), takeUntil เมื่อเปลี่ยน filter/บัญชี; History component ใช้ facade | — |
| 2026-12-19 | T15-09 | เสร็จบางส่วน | `@angular/localize` 22.3.3, `i18n` ใน angular.json (en-US ที่ `/`, th ที่ `/th/`, production `localize: true` + `i18nMissingTranslation: error`), `npm run i18n:th` (extract + `scripts/build-th-xlf.mjs` จาก `src/locale/th.json`, fail เมื่อขาดคำแปล), `LocaleService` + `LanguageSwitcherComponent` (จำภาษา, ส่งต่อเฉพาะ path), nginx `location /th/`; แปลแล้ว 56 ข้อความ: เมนู, Login, Transfer หลัก, Receipt, error catalog 28 code | ยังไม่ได้ mark: Dashboard/History/Account/Admin ส่วนใหญ่, ข้อความใน TS อื่น และ PNG; E2E สองภาษาและการตรวจข้อความล้นบนมือถือยังไม่ได้ทำ |
| 2026-12-19 | T15-10 | เสร็จ | `spring-boot-starter-aspectj`, `@TrackExecutionTime` (application/observability, plain annotation) + `ExecutionTimingAspect` (config, `@Order(LOWEST-100)` = ครอบ transaction จึงนับเวลา commit), timer `wallet.usecase.duration{operation,outcome}` ใช้กับ transfer/topup/reversal; test ผ่าน proxy จริง: overload ที่เรียกกันเอง (self-invocation) นับครั้งเดียว, error/rollback และ OTP noRollbackFor เหมือนเดิม | — |
| 2026-12-19 | T15-11 | เสร็จ | `BangkokMonth` (ใช้ร่วมกับ T15-12), `MonthlySummaryCache` (@Cacheable/@CachePut/@CacheEvict(beforeInvocation) แยก bean เพราะ proxy), `GET /summaries/monthly` + `POST /monthly/refresh` (wallet จาก JWT ก่อนเข้า cache), admin `DELETE /admin/caches/monthly-summary`, `CacheConfig` redis/memory + `CacheErrorHandler` (fallback DB, `wallet.cache.errors`), compose ใช้ redis; Testcontainers Redis: hit/miss, TTL, refresh, evict, แยก wallet, Redis ล่ม | finding: `@CacheEvict(allEntries)` แบบปกติเรียก `clear()` ที่อาจ deferred |
| 2026-12-19 | T15-12 | เสร็จ | Spring Batch 6.1 (`spring-boot-starter-batch-jdbc`), Flyway `V18__batch_metadata_and_monthly_statements.sql` (Batch schema + `monthly_statements` unique wallet+month, PDF bytea private), `MonthlyStatementJob` (JdbcPagingItemReader saveState → processor (ledger + PDF, ข้าม wallet ที่มีแล้ว/ไม่มีรายการ) → writer (statement + notification dedup), chunk 20, retry TransientDataAccess 3 ครั้ง), `StatementJobRunner` (month = identifying param, restart เมื่อ FAILED), schedule 02:00 วันที่ 1 Asia/Bangkok, `GET /statements`, `GET /statements/{month}/pdf` (เจ้าของเท่านั้น), admin `GET/POST /admin/statement-jobs` + audit, Admin UI panel; test: ล้มกลาง job → restart → ไม่มี PDF/notification ซ้ำ, wallet ไม่มีรายการ, ขอบเวลาไทยข้ามปี, ผู้อื่นดาวน์โหลดไม่ได้ | Admin panel ยังไม่แปลไทย; job รัน synchronous ใน request ของ admin |
| 2026-12-19 | T15-09 (ต่อ) | เสร็จ | `scripts/mark-i18n.mjs` (tokenizer ใส่ @@id ให้ข้อความล้วนและ placeholder/aria-label/title) + `scripts/ternary-i18n.mjs`; แปลไทยครบ **430 ข้อความ** ทุกหน้าในขอบเขต (Auth, เมนู, Dashboard, Transfer, History, Receipt, Account, Admin, การ์ดบัตร, กำหนดการโอน, toast) รวมข้อความใน TS (`$localize`: ประเภทรายการ, ตัวกรอง, PNG ใบเสร็จ, error); ICU plural "แสดง N รายการ"; `build-th-xlf.mjs` รองรับ placeholder `{INTERPOLATION}`/`{ICU}`/ชื่อ custom; `e2e/i18n.spec.ts`: Login → Transfer → Receipt ภาษาไทย + สลับเป็น EN ที่ route เดิม + ไม่ล้นจอ 375px (4 หน้า) | ข้อความที่เป็นค่าจาก API (เช่นชื่อธนาคาร อีเมล mock) ยังเป็นภาษาจากระบบ |
| 2026-12-19 | Findings ระหว่าง T15-09 | แก้แล้ว | (1) **production stack ไม่เคยใช้ stylesheet หลัก**: CSP `script-src 'self'` บล็อก inline script ของ Angular critical CSS (`media="print"` ไม่ถูกสลับ) → ปิด `optimization.styles.inlineCritical`; (2) CSP บล็อก Google Fonts → `font-src` เพิ่ม `https://fonts.gstatic.com`; (3) ปฏิทิน flatpickr ที่ปิดอยู่ดันหน้า History กว้างเกินจอมือถือ ~194px; (4) ปุ่ม "ออกจากระบบ" + ตัวสลับภาษาล้น 4px; (5) E2E เดิมล้าสมัยจาก Step 14/15 (`/transactions/feed`, "Showing N transactions", "1,000.00") และ history store แสดง toast ซ้ำกับ error layer กลางเมื่อ 5xx → เพิ่ม `errorReported` | — |
