# Digital Wallet

A simulated THB wallet built with Angular, Spring Boot, PostgreSQL, Kafka and Redis.

โปรเจกต์จำลองกระเป๋าเงินบาทสำหรับศึกษาการโอนเงินและการทำงานของระบบเมื่อมีหลายคำขอพร้อมกัน

| English | ภาษาไทย |
| --- | --- |
| [Project README](README.en.md) | [คู่มือโปรเจกต์](README.th.md) |
| [Run locally with demo data](README.en.md#quick-start-local-development-with-demo-data) | [เริ่มใช้งานด้วยข้อมูลตัวอย่าง](README.th.md#quick-start-local-development-with-demo-data) |
| [Architecture and diagrams](README.en.md#architecture) | [สถาปัตยกรรมและแผนภาพ](README.th.md#architecture) |
| [Follow a 70 THB transfer](docs/en/concepts.md) | [ตามดูการโอนเงิน 70 บาท](docs/th/concepts.md) |
| [Verification and testing](README.en.md#verification--testing) | [การตรวจสอบและการทดสอบ](README.th.md#verification--testing) |

## 229 concept guides · คู่มือ 229 หัวข้อ

Mali sends 70 THB, the screen freezes and she tries again. [What prevents a second debit?](docs/en/concepts/idempotency.md)

มะลิโอน 70 บาท หน้าจอค้างจึงกดซ้ำ [ระบบป้องกันการตัดเงินสองครั้งอย่างไร?](docs/th/concepts/idempotency.md)

Each guide includes a diagram, two linked source excerpts and a practical check. Switch languages at the top of any guide.

ทุกหน้ามีแผนภาพ โค้ดจริงสองช่วงพร้อมลิงก์ไปยังต้นฉบับ และวิธีตรวจสอบ เลือกเปลี่ยนภาษาที่ด้านบนของหน้าเพื่ออ่านหัวข้อเดิมได้ทันที

<details>
<summary>1–31 · Architecture, UI and payments · สถาปัตยกรรม หน้าจอ และการโอนเงิน</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 1 | [Clean Architecture](docs/en/concepts/clean-architecture.md) | [Clean Architecture กับการโอนเงิน](docs/th/concepts/clean-architecture.md) |
| 2 | [Dependency injection](docs/en/concepts/dependency-injection.md) | [Dependency Injection ใน Angular](docs/th/concepts/dependency-injection.md) |
| 3 | [Modular monolith](docs/en/concepts/modular-monolith.md) | [การแบ่งโมดูลใน Modular Monolith](docs/th/concepts/modular-monolith.md) |
| 4 | [Angular Signals](docs/en/concepts/signals.md) | [การจัดการสถานะด้วย Angular Signals](docs/th/concepts/signals.md) |
| 5 | [Computed Signals](docs/en/concepts/computed.md) | [การคำนวณค่าจาก Signals ด้วย computed](docs/th/concepts/computed.md) |
| 6 | [NgRx Store and reducers](docs/en/concepts/ngrx-store.md) | [NgRx Store และ Reducer](docs/th/concepts/ngrx-store.md) |
| 7 | [NgRx Effects and RxJS](docs/en/concepts/ngrx-effects.md) | [งานเบื้องหลังด้วย NgRx Effects และ RxJS](docs/th/concepts/ngrx-effects.md) |
| 8 | [NgRx Entity](docs/en/concepts/ngrx-entity.md) | [การจัดเก็บข้อมูลด้วย NgRx Entity](docs/th/concepts/ngrx-entity.md) |
| 9 | [OnPush rendering](docs/en/concepts/onpush.md) | [การเรนเดอร์แบบ OnPush](docs/th/concepts/onpush.md) |
| 10 | [List rendering and stable IDs](docs/en/concepts/list-tracking.md) | [การใช้ ID เพื่อติดตามแถวในรายการ](docs/th/concepts/list-tracking.md) |
| 11 | [Decimal money and PostgreSQL constraints](docs/en/concepts/money.md) | [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](docs/th/concepts/money.md) |
| 12 | [Database transactions](docs/en/concepts/transactions.md) | [ธุรกรรมในฐานข้อมูล](docs/th/concepts/transactions.md) |
| 13 | [Paired ledger entries](docs/en/concepts/double-entry.md) | [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](docs/th/concepts/double-entry.md) |
| 14 | [Concurrency and race conditions](docs/en/concepts/concurrency.md) | [คำขอพร้อมกันและ Race Condition](docs/th/concepts/concurrency.md) |
| 15 | [Pessimistic row locking](docs/en/concepts/row-locks.md) | [การล็อกแถวก่อนแก้ไขข้อมูล](docs/th/concepts/row-locks.md) |
| 16 | [Deadlock prevention](docs/en/concepts/deadlocks.md) | [การป้องกัน Deadlock](docs/th/concepts/deadlocks.md) |
| 17 | [Idempotency and safe retries](docs/en/concepts/idempotency.md) | [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](docs/th/concepts/idempotency.md) |
| 18 | [N+1 queries and batch loading](docs/en/concepts/n-plus-one.md) | [ปัญหา N+1 และการโหลดข้อมูลเป็นชุด](docs/th/concepts/n-plus-one.md) |
| 19 | [Cursor pagination](docs/en/concepts/cursor-pagination.md) | [การแบ่งหน้าด้วย Cursor](docs/th/concepts/cursor-pagination.md) |
| 20 | [Docker Compose networking](docs/en/concepts/docker-compose.md) | [เครือข่ายของ Docker Compose](docs/th/concepts/docker-compose.md) |
| 21 | [Transactional outbox](docs/en/concepts/outbox.md) | [การบันทึกเหตุการณ์ด้วย Transactional Outbox](docs/th/concepts/outbox.md) |
| 22 | [Kafka events and consumer groups](docs/en/concepts/kafka.md) | [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](docs/th/concepts/kafka.md) |
| 23 | [Consumer deduplication](docs/en/concepts/deduplication.md) | [การป้องกัน Consumer ประมวลผลซ้ำ](docs/th/concepts/deduplication.md) |
| 24 | [Redis Pub/Sub](docs/en/concepts/redis.md) | [การกระจายข้อความด้วย Redis Pub/Sub](docs/th/concepts/redis.md) |
| 25 | [Server-Sent Events](docs/en/concepts/sse.md) | [การส่งข้อมูลสดด้วย Server-Sent Events](docs/th/concepts/sse.md) |
| 26 | [Prometheus metrics](docs/en/concepts/prometheus.md) | [การเก็บตัวชี้วัดด้วย Prometheus](docs/th/concepts/prometheus.md) |
| 27 | [Grafana Alloy log collection](docs/en/concepts/alloy.md) | [การรวบรวม Log ด้วย Grafana Alloy](docs/th/concepts/alloy.md) |
| 28 | [Loki and request logs](docs/en/concepts/loki.md) | [การค้นหา Log ของคำขอด้วย Loki](docs/th/concepts/loki.md) |
| 29 | [Jaeger and distributed tracing](docs/en/concepts/jaeger.md) | [การติดตามคำขอข้ามบริการด้วย Jaeger](docs/th/concepts/jaeger.md) |
| 30 | [Grafana dashboards and Explore](docs/en/concepts/grafana.md) | [แดชบอร์ดและหน้า Explore ของ Grafana](docs/th/concepts/grafana.md) |
| 31 | [Alert rules and Alertmanager](docs/en/concepts/alertmanager.md) | [กฎการแจ้งเตือนและ Alertmanager](docs/th/concepts/alertmanager.md) |

</details>

<details>
<summary>32–59 · Identity, security and business rules · ตัวตน ความปลอดภัย และกฎทางธุรกิจ</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 32 | [Password hashing with BCrypt](docs/en/concepts/passwords.md) | [การแฮชรหัสผ่านด้วย BCrypt](docs/th/concepts/passwords.md) |
| 33 | [Account lockout](docs/en/concepts/account-lockout.md) | [การล็อกบัญชีชั่วคราว](docs/th/concepts/account-lockout.md) |
| 34 | [Multi-factor login](docs/en/concepts/mfa.md) | [การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย](docs/th/concepts/mfa.md) |
| 35 | [TOTP and recovery codes](docs/en/concepts/totp.md) | [รหัส TOTP และรหัสกู้คืนบัญชี](docs/th/concepts/totp.md) |
| 36 | [JWT access tokens](docs/en/concepts/jwt.md) | [การใช้ JWT เป็น Access Token](docs/th/concepts/jwt.md) |
| 37 | [JWKS and signing key rotation](docs/en/concepts/jwks.md) | [JWKS และการหมุนเวียนกุญแจลงนาม](docs/th/concepts/jwks.md) |
| 38 | [Role-based access control](docs/en/concepts/rbac.md) | [การกำหนดสิทธิ์ตามบทบาท](docs/th/concepts/rbac.md) |
| 39 | [Transfer OTP and payment approval](docs/en/concepts/transfer-otp.md) | [OTP สำหรับอนุมัติการโอนเงิน](docs/th/concepts/transfer-otp.md) |
| 40 | [Refresh token rotation](docs/en/concepts/refresh-tokens.md) | [การหมุนเวียน Refresh Token](docs/th/concepts/refresh-tokens.md) |
| 41 | [Refresh token reuse detection](docs/en/concepts/refresh-reuse.md) | [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](docs/th/concepts/refresh-reuse.md) |
| 42 | [HttpOnly cookies and CSRF](docs/en/concepts/csrf.md) | [คุกกี้ HttpOnly และการป้องกัน CSRF](docs/th/concepts/csrf.md) |
| 43 | [Angular authentication interceptor](docs/en/concepts/auth-interceptor.md) | [Interceptor สำหรับการยืนยันตัวตนใน Angular](docs/th/concepts/auth-interceptor.md) |
| 44 | [Sharing refresh requests across tabs](docs/en/concepts/refresh-coordination.md) | [การประสานคำขอ Refresh ระหว่างแท็บ](docs/th/concepts/refresh-coordination.md) |
| 45 | [Rate limiting and HTTP 429](docs/en/concepts/rate-limiting.md) | [การจำกัดคำขอและ HTTP 429](docs/th/concepts/rate-limiting.md) |
| 46 | [Token bucket and distributed limits](docs/en/concepts/token-bucket.md) | [Token Bucket และการใช้โควตาร่วมกัน](docs/th/concepts/token-bucket.md) |
| 47 | [Redis circuit breaker and fallback](docs/en/concepts/circuit-breaker.md) | [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](docs/th/concepts/circuit-breaker.md) |
| 48 | [HTTP timeouts and retry backoff](docs/en/concepts/http-retries.md) | [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](docs/th/concepts/http-retries.md) |
| 49 | [Problem Details and request IDs](docs/en/concepts/problem-details.md) | [Problem Details และรหัสคำขอ](docs/th/concepts/problem-details.md) |
| 50 | [Kafka retries and dead-letter topics](docs/en/concepts/dead-letter.md) | [การลองใหม่และ Dead Letter Topic ใน Kafka](docs/th/concepts/dead-letter.md) |
| 51 | [Caching closed-month summaries](docs/en/concepts/caching.md) | [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](docs/th/concepts/caching.md) |
| 52 | [Cache refresh, eviction and expiry](docs/en/concepts/cache-invalidation.md) | [การคำนวณใหม่ การล้างแคช และการหมดอายุ](docs/th/concepts/cache-invalidation.md) |
| 53 | [Cache failures and database fallback](docs/en/concepts/cache-fallback.md) | [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](docs/th/concepts/cache-fallback.md) |
| 54 | [Encrypted personal data and lookup indexes](docs/en/concepts/personal-data.md) | [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](docs/th/concepts/personal-data.md) |
| 55 | [Audit trail verification](docs/en/concepts/audit-chain.md) | [การตรวจสอบความถูกต้องของบันทึก Audit](docs/th/concepts/audit-chain.md) |
| 56 | [Ledger reconciliation and snapshots](docs/en/concepts/reconciliation.md) | [การกระทบยอดบัญชีและ Snapshot](docs/th/concepts/reconciliation.md) |
| 57 | [Daily transfer limits](docs/en/concepts/daily-limits.md) | [วงเงินโอนรายวัน](docs/th/concepts/daily-limits.md) |
| 58 | [Post-transfer risk alerts](docs/en/concepts/risk-alerts.md) | [การแจ้งเตือนความเสี่ยงหลังโอนเงิน](docs/th/concepts/risk-alerts.md) |
| 59 | [Scheduled payments and worker coordination](docs/en/concepts/scheduled-transfers.md) | [การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker](docs/th/concepts/scheduled-transfers.md) |

</details>

<details>
<summary>60–90 · Testing and CI · การทดสอบและ CI</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 60 | [JUnit and boundary tests](docs/en/concepts/junit.md) | [JUnit และการทดสอบค่าขอบเขต](docs/th/concepts/junit.md) |
| 61 | [Mockito and repository doubles](docs/en/concepts/mockito.md) | [การจำลอง Repository ด้วย Mockito](docs/th/concepts/mockito.md) |
| 62 | [Testcontainers and Spring service connections](docs/en/concepts/testcontainers.md) | [Testcontainers และการเชื่อมบริการเข้ากับ Spring](docs/th/concepts/testcontainers.md) |
| 63 | [Spring Boot and MockMvc integration tests](docs/en/concepts/mockmvc.md) | [การทดสอบ Spring Boot ด้วย MockMvc](docs/th/concepts/mockmvc.md) |
| 64 | [Coordinated concurrency tests](docs/en/concepts/concurrency-tests.md) | [การทดสอบคำขอที่เกิดพร้อมกัน](docs/th/concepts/concurrency-tests.md) |
| 65 | [Failure injection and recovery](docs/en/concepts/chaos-testing.md) | [การจำลองความขัดข้องและทดสอบการฟื้นตัว](docs/th/concepts/chaos-testing.md) |
| 66 | [Backup and restore drills](docs/en/concepts/restore-tests.md) | [การซ้อมสำรองและกู้คืนข้อมูล](docs/th/concepts/restore-tests.md) |
| 67 | [ArchUnit dependency rules](docs/en/concepts/archunit.md) | [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](docs/th/concepts/archunit.md) |
| 68 | [SQL table ownership tests](docs/en/concepts/table-ownership.md) | [การทดสอบขอบเขตความเป็นเจ้าของตาราง](docs/th/concepts/table-ownership.md) |
| 69 | [Angular architecture lint rules](docs/en/concepts/eslint-boundaries.md) | [กฎ ESLint สำหรับสถาปัตยกรรม Angular](docs/th/concepts/eslint-boundaries.md) |
| 70 | [OpenAPI snapshots and TypeScript contracts](docs/en/concepts/openapi-tests.md) | [การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript](docs/th/concepts/openapi-tests.md) |
| 71 | [Kafka event contract tests](docs/en/concepts/event-contracts.md) | [การทดสอบสัญญาเหตุการณ์ Kafka](docs/th/concepts/event-contracts.md) |
| 72 | [Angular TestBed and Vitest](docs/en/concepts/vitest.md) | [การทดสอบด้วย Angular TestBed และ Vitest](docs/th/concepts/vitest.md) |
| 73 | [Playwright browser tests](docs/en/concepts/playwright.md) | [การทดสอบบนเบราว์เซอร์ด้วย Playwright](docs/th/concepts/playwright.md) |
| 74 | [Automated accessibility checks with axe](docs/en/concepts/accessibility-tests.md) | [การตรวจการเข้าถึงอัตโนมัติด้วย axe](docs/th/concepts/accessibility-tests.md) |
| 75 | [k6 load testing](docs/en/concepts/k6.md) | [การทดสอบโหลดด้วย k6](docs/th/concepts/k6.md) |
| 76 | [Formatting and static checks](docs/en/concepts/style-checks.md) | [การจัดรูปแบบและตรวจโค้ดแบบสถิต](docs/th/concepts/style-checks.md) |
| 77 | [JaCoCo and LCOV coverage](docs/en/concepts/coverage.md) | [การวัดความครอบคลุมด้วย JaCoCo และ LCOV](docs/th/concepts/coverage.md) |
| 78 | [PIT mutation testing](docs/en/concepts/mutation-testing.md) | [การทดสอบคุณภาพชุดทดสอบด้วย PIT](docs/th/concepts/mutation-testing.md) |
| 79 | [SonarQube Cloud and quality gates](docs/en/concepts/sonarqube.md) | [SonarQube Cloud และเกณฑ์คุณภาพ](docs/th/concepts/sonarqube.md) |
| 80 | [Angular production build budgets](docs/en/concepts/bundle-budgets.md) | [ขีดจำกัดขนาดไฟล์ของ Angular Production Build](docs/th/concepts/bundle-budgets.md) |
| 81 | [GitHub Actions and path filters](docs/en/concepts/github-actions.md) | [GitHub Actions และการกรองตามเส้นทางไฟล์](docs/th/concepts/github-actions.md) |
| 82 | [Build jobs and dependency caches](docs/en/concepts/ci-builds.md) | [งาน Build และแคช Dependency ใน CI](docs/th/concepts/ci-builds.md) |
| 83 | [CI reports and failure artifacts](docs/en/concepts/ci-artifacts.md) | [รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด](docs/th/concepts/ci-artifacts.md) |
| 84 | [Temporary environments and delivery scope](docs/en/concepts/ci-delivery.md) | [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](docs/th/concepts/ci-delivery.md) |
| 85 | [Local verification with PowerShell](docs/en/concepts/local-verification.md) | [การตรวจสอบบนเครื่องด้วย PowerShell](docs/th/concepts/local-verification.md) |
| 86 | [Testing workflows and alert rules](docs/en/concepts/monitoring-tests.md) | [การทดสอบ Workflow และกฎแจ้งเตือน](docs/th/concepts/monitoring-tests.md) |
| 87 | [Dependabot and npm audit](docs/en/concepts/dependency-updates.md) | [Dependabot และ npm audit](docs/th/concepts/dependency-updates.md) |
| 88 | [Trivy repository and image scanning](docs/en/concepts/trivy.md) | [การสแกน Repository และ Image ด้วย Trivy](docs/th/concepts/trivy.md) |
| 89 | [OWASP Dependency-Check](docs/en/concepts/dependency-check.md) | [การตรวจ Dependency ด้วย OWASP Dependency-Check](docs/th/concepts/dependency-check.md) |
| 90 | [OWASP ZAP baseline and runtime checks](docs/en/concepts/zap-baseline.md) | [การตรวจระบบขณะทำงานด้วย OWASP ZAP](docs/th/concepts/zap-baseline.md) |

</details>

<details>
<summary>91–123 · Database and infrastructure · ฐานข้อมูลและโครงสร้างพื้นฐาน</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 91 | [Flyway versioned migrations](docs/en/concepts/flyway.md) | [การจัดเวอร์ชัน Migration ด้วย Flyway](docs/th/concepts/flyway.md) |
| 92 | [Java data migrations](docs/en/concepts/java-migrations.md) | [การย้ายข้อมูลด้วย Java](docs/th/concepts/java-migrations.md) |
| 93 | [PostgreSQL schemas by module](docs/en/concepts/schema-ownership.md) | [การแยก PostgreSQL Schema ตามโมดูล](docs/th/concepts/schema-ownership.md) |
| 94 | [Separate notification database](docs/en/concepts/database-per-service.md) | [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](docs/th/concepts/database-per-service.md) |
| 95 | [Schema compatibility during upgrades](docs/en/concepts/migration-compatibility.md) | [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](docs/th/concepts/migration-compatibility.md) |
| 96 | [Primary keys, foreign keys and constraints](docs/en/concepts/relational-constraints.md) | [คีย์หลัก คีย์นอก และข้อกำหนดของตาราง](docs/th/concepts/relational-constraints.md) |
| 97 | [Composite indexes for transaction history](docs/en/concepts/indexing.md) | [ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม](docs/th/concepts/indexing.md) |
| 98 | [Partial indexes and pending work](docs/en/concepts/partial-indexes.md) | [ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ](docs/th/concepts/partial-indexes.md) |
| 99 | [JdbcClient and bound SQL parameters](docs/en/concepts/jdbc.md) | [JdbcClient และการผูกพารามิเตอร์ SQL](docs/th/concepts/jdbc.md) |
| 100 | [JSONB and relational event metadata](docs/en/concepts/jsonb.md) | [JSONB และข้อมูลกำกับเหตุการณ์](docs/th/concepts/jsonb.md) |
| 101 | [PostgreSQL upserts for daily summaries](docs/en/concepts/upserts.md) | [การใช้ UPSERT กับยอดสรุปรายวัน](docs/th/concepts/upserts.md) |
| 102 | [HikariCP connection pooling](docs/en/concepts/connection-pooling.md) | [การใช้ Connection Pool ของ HikariCP](docs/th/concepts/connection-pooling.md) |
| 103 | [Database timeouts and retryable failures](docs/en/concepts/database-timeouts.md) | [Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้](docs/th/concepts/database-timeouts.md) |
| 104 | [Docker multi-stage builds](docs/en/concepts/docker-images.md) | [การสร้าง Docker Image แบบหลายขั้น](docs/th/concepts/docker-images.md) |
| 105 | [Compose profiles and overlays](docs/en/concepts/compose-profiles.md) | [โปรไฟล์และไฟล์เสริมของ Docker Compose](docs/th/concepts/compose-profiles.md) |
| 106 | [Docker volumes and database isolation](docs/en/concepts/docker-volumes.md) | [Docker Volume และการแยกข้อมูลฐานข้อมูล](docs/th/concepts/docker-volumes.md) |
| 107 | [Startup, readiness and liveness](docs/en/concepts/health-checks.md) | [การตรวจ Startup, Readiness และ Liveness](docs/th/concepts/health-checks.md) |
| 108 | [Rolling updates and graceful shutdown](docs/en/concepts/rolling-updates.md) | [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](docs/th/concepts/rolling-updates.md) |
| 109 | [nginx reverse proxy](docs/en/concepts/nginx-proxy.md) | [การใช้ nginx เป็น Reverse Proxy](docs/th/concepts/nginx-proxy.md) |
| 110 | [Service discovery and load balancing](docs/en/concepts/nginx-balancing.md) | [การค้นหาบริการและกระจายโหลด](docs/th/concepts/nginx-balancing.md) |
| 111 | [Proxying Server-Sent Events](docs/en/concepts/nginx-streaming.md) | [การส่ง SSE ผ่าน nginx](docs/th/concepts/nginx-streaming.md) |
| 112 | [SPA fallback and browser caching](docs/en/concepts/spa-routing.md) | [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](docs/th/concepts/spa-routing.md) |
| 113 | [Kafka brokers and KRaft controllers](docs/en/concepts/kafka-kraft.md) | [Kafka Broker และ KRaft Controller](docs/th/concepts/kafka-kraft.md) |
| 114 | [Kafka partitions, keys and ordering](docs/en/concepts/kafka-partitions.md) | [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](docs/th/concepts/kafka-partitions.md) |
| 115 | [Kafka replication and in-sync replicas](docs/en/concepts/kafka-replication.md) | [การทำสำเนา Kafka และ In-Sync Replicas](docs/th/concepts/kafka-replication.md) |
| 116 | [Consumer offsets and reassignment](docs/en/concepts/kafka-offsets.md) | [Offset และการจัดสรรพาร์ทิชันใหม่](docs/th/concepts/kafka-offsets.md) |
| 117 | [Outbox publisher coordination](docs/en/concepts/publisher-coordination.md) | [การประสานงานระหว่าง Outbox Publisher](docs/th/concepts/publisher-coordination.md) |
| 118 | [Event retention and bounded cleanup](docs/en/concepts/event-retention.md) | [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](docs/th/concepts/event-retention.md) |
| 119 | [Logical backups with pg_dump](docs/en/concepts/logical-backups.md) | [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](docs/th/concepts/logical-backups.md) |
| 120 | [Scratch restores and consistency checks](docs/en/concepts/restore-validation.md) | [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](docs/th/concepts/restore-validation.md) |
| 121 | [Write-ahead logs and archiving](docs/en/concepts/wal-archiving.md) | [การจัดเก็บ Write-Ahead Log](docs/th/concepts/wal-archiving.md) |
| 122 | [Physical base backups and retention](docs/en/concepts/base-backups.md) | [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](docs/th/concepts/base-backups.md) |
| 123 | [Point-in-time recovery](docs/en/concepts/pitr.md) | [การกู้คืนข้อมูลตามจุดเวลา](docs/th/concepts/pitr.md) |

</details>

<details>
<summary>124–157 · Angular · การพัฒนาหน้าจอด้วย Angular</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 124 | [Standalone components and bootstrap](docs/en/concepts/angular-bootstrap.md) | [Standalone Component และการเริ่ม Angular](docs/th/concepts/angular-bootstrap.md) |
| 125 | [Nested routes and router outlets](docs/en/concepts/angular-routing.md) | [เส้นทางซ้อนและ Router Outlet](docs/th/concepts/angular-routing.md) |
| 126 | [Lazy routes and dynamic imports](docs/en/concepts/lazy-loading.md) | [Lazy Loading และ Dynamic Import](docs/th/concepts/lazy-loading.md) |
| 127 | [Functional route guards](docs/en/concepts/route-guards.md) | [การควบคุมเส้นทางด้วย Functional Guard](docs/th/concepts/route-guards.md) |
| 128 | [Route parameters as component inputs](docs/en/concepts/route-inputs.md) | [การรับพารามิเตอร์จากเส้นทางเป็น Component Input](docs/th/concepts/route-inputs.md) |
| 129 | [Route-scoped dependency injection](docs/en/concepts/route-providers.md) | [Dependency Injection ระดับเส้นทาง](docs/th/concepts/route-providers.md) |
| 130 | [Component lifecycle and cleanup](docs/en/concepts/lifecycle.md) | [วงจรชีวิต Component และการคืนทรัพยากร](docs/th/concepts/lifecycle.md) |
| 131 | [Reactive Forms and typed controls](docs/en/concepts/reactive-forms.md) | [Reactive Forms และการกำหนดชนิดข้อมูล](docs/th/concepts/reactive-forms.md) |
| 132 | [Validation and submission state](docs/en/concepts/form-validation.md) | [การตรวจแบบฟอร์มและสถานะการส่ง](docs/th/concepts/form-validation.md) |
| 133 | [Form changes and silent restoration](docs/en/concepts/form-events.md) | [การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event](docs/th/concepts/form-events.md) |
| 134 | [In-memory transfer drafts](docs/en/concepts/transfer-draft.md) | [การเก็บแบบร่างโอนเงินในหน่วยความจำ](docs/th/concepts/transfer-draft.md) |
| 135 | [Signal inputs, outputs and two-way binding](docs/en/concepts/component-bindings.md) | [Signal Input, Output และการผูกข้อมูลสองทาง](docs/th/concepts/component-bindings.md) |
| 136 | [Structural directives and effects](docs/en/concepts/role-directive.md) | [การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect](docs/th/concepts/role-directive.md) |
| 137 | [HttpClient query parameters](docs/en/concepts/http-client.md) | [การส่งพารามิเตอร์ผ่าน HttpClient](docs/th/concepts/http-client.md) |
| 138 | [Sharing HTTP results with shareReplay](docs/en/concepts/observable-sharing.md) | [การแชร์ผล HTTP ด้วย shareReplay](docs/th/concepts/observable-sharing.md) |
| 139 | [HttpClient interceptor order](docs/en/concepts/http-interceptors.md) | [ลำดับการทำงานของ HTTP Interceptor](docs/th/concepts/http-interceptors.md) |
| 140 | [HTTP error reporting and connectivity](docs/en/concepts/http-errors.md) | [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](docs/th/concepts/http-errors.md) |
| 141 | [Mapping HTTP failures with Either](docs/en/concepts/either.md) | [การแปลงข้อผิดพลาด HTTP ด้วย Either](docs/th/concepts/either.md) |
| 142 | [Authenticated SSE in the browser](docs/en/concepts/angular-stream-client.md) | [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](docs/th/concepts/angular-stream-client.md) |
| 143 | [Lazy chunk failures and global errors](docs/en/concepts/chunk-recovery.md) | [การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ](docs/th/concepts/chunk-recovery.md) |
| 144 | [RxJS Observables and recipient search](docs/en/concepts/rxjs.md) | [RxJS Observable กับการค้นหาผู้รับเงิน](docs/th/concepts/rxjs.md) |
| 145 | [Converting Observables to Signals](docs/en/concepts/rxjs-interop.md) | [การแปลง Observable เป็น Signal](docs/th/concepts/rxjs-interop.md) |
| 146 | [Subscription cleanup with takeUntilDestroyed](docs/en/concepts/subscription-cleanup.md) | [การยกเลิก Subscription ด้วย takeUntilDestroyed](docs/th/concepts/subscription-cleanup.md) |
| 147 | [Bounded polling with RxJS](docs/en/concepts/rxjs-polling.md) | [การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS](docs/th/concepts/rxjs-polling.md) |
| 148 | [RxJS marble tests and virtual time](docs/en/concepts/marble-tests.md) | [การทดสอบ RxJS ด้วย Marble และเวลาจำลอง](docs/th/concepts/marble-tests.md) |
| 149 | [NgRx DevTools and state masking](docs/en/concepts/ngrx-devtools.md) | [NgRx DevTools และการปกปิดข้อมูลใน State](docs/th/concepts/ngrx-devtools.md) |
| 150 | [Angular i18n and localized builds](docs/en/concepts/angular-i18n.md) | [Angular i18n และการสร้างเว็บแยกภาษา](docs/th/concepts/angular-i18n.md) |
| 151 | [Translation extraction and XLIFF checks](docs/en/concepts/translation-workflow.md) | [การดึงข้อความแปลและตรวจไฟล์ XLIFF](docs/th/concepts/translation-workflow.md) |
| 152 | [Language selection and URL handling](docs/en/concepts/language-switching.md) | [การเลือกภาษาและรักษาเส้นทาง URL](docs/th/concepts/language-switching.md) |
| 153 | [Custom pipes and THB formatting](docs/en/concepts/currency-pipe.md) | [การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท](docs/th/concepts/currency-pipe.md) |
| 154 | [Responsive navigation with Tailwind](docs/en/concepts/responsive-layout.md) | [เมนูที่ปรับตามหน้าจอด้วย Tailwind](docs/th/concepts/responsive-layout.md) |
| 155 | [Responsive tables and transaction cards](docs/en/concepts/responsive-history.md) | [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](docs/th/concepts/responsive-history.md) |
| 156 | [Template control flow and loading states](docs/en/concepts/template-control-flow.md) | [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](docs/th/concepts/template-control-flow.md) |
| 157 | [Accessible autocomplete and keyboard input](docs/en/concepts/combobox.md) | [การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด](docs/th/concepts/combobox.md) |

</details>

<details>
<summary>158–175 · Spring Boot · การทำงานของ Backend</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 158 | [Spring Boot startup and component scanning](docs/en/concepts/spring-boot.md) | [การเริ่ม Spring Boot และค้นหา Component](docs/th/concepts/spring-boot.md) |
| 159 | [Spring constructor injection](docs/en/concepts/spring-dependency-injection.md) | [การฉีด Dependency ผ่าน Constructor ใน Spring](docs/th/concepts/spring-dependency-injection.md) |
| 160 | [Bean factories and configuration](docs/en/concepts/spring-beans.md) | [การสร้างและกำหนดค่า Spring Bean](docs/th/concepts/spring-beans.md) |
| 161 | [Bean lifecycle and shutdown](docs/en/concepts/bean-lifecycle.md) | [วงจรชีวิต Bean และการหยุดระบบ](docs/th/concepts/bean-lifecycle.md) |
| 162 | [Typed configuration properties](docs/en/concepts/spring-properties.md) | [การผูกค่ากำหนดกับชนิดข้อมูล](docs/th/concepts/spring-properties.md) |
| 163 | [Conditional beans](docs/en/concepts/conditional-beans.md) | [การเลือก Bean ตามเงื่อนไข](docs/th/concepts/conditional-beans.md) |
| 164 | [Profiles and startup runners](docs/en/concepts/spring-profiles.md) | [Spring Profile และงานเมื่อเริ่มระบบ](docs/th/concepts/spring-profiles.md) |
| 165 | [Servlet filters and request context](docs/en/concepts/servlet-filters.md) | [Servlet Filter และบริบทของคำขอ](docs/th/concepts/servlet-filters.md) |
| 166 | [Security filter ordering](docs/en/concepts/security-filter-chain.md) | [ลำดับ Filter ใน Spring Security](docs/th/concepts/security-filter-chain.md) |
| 167 | [Spring MVC request mapping](docs/en/concepts/spring-mvc.md) | [การจับคู่คำขอใน Spring MVC](docs/th/concepts/spring-mvc.md) |
| 168 | [Jakarta Bean Validation](docs/en/concepts/bean-validation.md) | [การตรวจข้อมูลด้วย Jakarta Bean Validation](docs/th/concepts/bean-validation.md) |
| 169 | [Controller advice and exception handling](docs/en/concepts/exception-handling.md) | [Controller Advice และการจัดการข้อยกเว้น](docs/th/concepts/exception-handling.md) |
| 170 | [Aspect-oriented programming with Spring AOP](docs/en/concepts/spring-aop.md) | [การแยกงานส่วนกลางด้วย Spring AOP](docs/th/concepts/spring-aop.md) |
| 171 | [Spring proxies and self-invocation](docs/en/concepts/spring-proxies.md) | [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](docs/th/concepts/spring-proxies.md) |
| 172 | [Transaction propagation](docs/en/concepts/transaction-propagation.md) | [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](docs/th/concepts/transaction-propagation.md) |
| 173 | [Rollback rules and failed logins](docs/en/concepts/transaction-rollback.md) | [กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ](docs/th/concepts/transaction-rollback.md) |
| 174 | [Transaction completion callbacks](docs/en/concepts/transaction-callbacks.md) | [Callback เมื่อธุรกรรมสิ้นสุด](docs/th/concepts/transaction-callbacks.md) |
| 175 | [Scheduled polling and worker coordination](docs/en/concepts/spring-scheduling.md) | [การตรวจงานตามเวลาและการประสาน Worker](docs/th/concepts/spring-scheduling.md) |

</details>

<details>
<summary>176–192 · Observability · การติดตามและวิเคราะห์ปัญหา</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 176 | [Micrometer counters and summaries](docs/en/concepts/micrometer.md) | [Counter และ DistributionSummary ใน Micrometer](docs/th/concepts/micrometer.md) |
| 177 | [Gauges and freshness](docs/en/concepts/metric-gauges.md) | [Gauge และความสดใหม่ของข้อมูล](docs/th/concepts/metric-gauges.md) |
| 178 | [Prometheus target discovery](docs/en/concepts/prometheus-discovery.md) | [การค้นหาเป้าหมายของ Prometheus](docs/th/concepts/prometheus-discovery.md) |
| 179 | [Infrastructure exporters](docs/en/concepts/prometheus-exporters.md) | [Exporter สำหรับระบบโครงสร้างพื้นฐาน](docs/th/concepts/prometheus-exporters.md) |
| 180 | [HTTP histograms and p95 latency](docs/en/concepts/http-histograms.md) | [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](docs/th/concepts/http-histograms.md) |
| 181 | [Structured logging with ECS](docs/en/concepts/structured-logging.md) | [การเขียน Log แบบมีโครงสร้างด้วย ECS](docs/th/concepts/structured-logging.md) |
| 182 | [LogQL and label selection](docs/en/concepts/logql.md) | [LogQL และการเลือก Label](docs/th/concepts/logql.md) |
| 183 | [Log filtering and retention](docs/en/concepts/log-retention.md) | [การกรองและกำหนดอายุ Log](docs/th/concepts/log-retention.md) |
| 184 | [Request IDs and trace IDs](docs/en/concepts/trace-correlation.md) | [ความสัมพันธ์ระหว่าง Request ID กับ Trace ID](docs/th/concepts/trace-correlation.md) |
| 185 | [Trace sampling and OTLP export](docs/en/concepts/trace-export.md) | [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](docs/th/concepts/trace-export.md) |
| 186 | [Distributed tracing across the outbox and Kafka](docs/en/concepts/trace-propagation.md) | [การส่งต่อ Trace ผ่าน Outbox และ Kafka](docs/th/concepts/trace-propagation.md) |
| 187 | [PromQL and recording rules](docs/en/concepts/prometheus-recording-rules.md) | [PromQL และ Recording Rules](docs/th/concepts/prometheus-recording-rules.md) |
| 188 | [Transfer service level objectives](docs/en/concepts/transfer-slos.md) | [เป้าหมายระดับบริการของการโอนเงิน](docs/th/concepts/transfer-slos.md) |
| 189 | [Error budgets and remaining allowance](docs/en/concepts/error-budgets.md) | [Error Budget และโควตาความผิดพลาดที่เหลือ](docs/th/concepts/error-budgets.md) |
| 190 | [Multi-window burn rate alerts](docs/en/concepts/burn-rate.md) | [การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา](docs/th/concepts/burn-rate.md) |
| 191 | [Alert inhibition and notification routing](docs/en/concepts/alert-inhibition.md) | [การระงับและจัดเส้นทางแจ้งเตือน](docs/th/concepts/alert-inhibition.md) |
| 192 | [Alert runbooks and coverage checks](docs/en/concepts/alert-runbooks.md) | [คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน](docs/th/concepts/alert-runbooks.md) |

</details>

<details>
<summary>193–208 · Kafka and events · Kafka และการส่งเหตุการณ์</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 193 | [Event-driven architecture](docs/en/concepts/event-driven-architecture.md) | [สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์](docs/th/concepts/event-driven-architecture.md) |
| 194 | [Kafka consumer groups](docs/en/concepts/kafka-consumer-groups.md) | [การแบ่งงานด้วย Kafka Consumer Group](docs/th/concepts/kafka-consumer-groups.md) |
| 195 | [Record keys, event IDs and offsets](docs/en/concepts/kafka-event-identity.md) | [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](docs/th/concepts/kafka-event-identity.md) |
| 196 | [Event schema evolution](docs/en/concepts/event-schema-evolution.md) | [การเปลี่ยน Schema ของเหตุการณ์](docs/th/concepts/event-schema-evolution.md) |
| 197 | [Event ordering across topics](docs/en/concepts/event-ordering.md) | [ลำดับเหตุการณ์ข้าม Topic](docs/th/concepts/event-ordering.md) |
| 198 | [At-least-once delivery and partial failures](docs/en/concepts/at-least-once.md) | [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](docs/th/concepts/at-least-once.md) |
| 199 | [Eventual consistency and reporting](docs/en/concepts/eventual-consistency.md) | [ความสอดคล้องของรายงานเมื่อประมวลผลครบ](docs/th/concepts/eventual-consistency.md) |
| 200 | [Change data capture with Debezium](docs/en/concepts/change-data-capture.md) | [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](docs/th/concepts/change-data-capture.md) |
| 201 | [Outbox publication filters](docs/en/concepts/outbox-routing.md) | [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](docs/th/concepts/outbox-routing.md) |
| 202 | [Logical replication slots and WAL lag](docs/en/concepts/replication-slots.md) | [Logical Replication Slot และ WAL ที่ค้าง](docs/th/concepts/replication-slots.md) |
| 203 | [Kafka Connect and source offsets](docs/en/concepts/kafka-connect.md) | [Kafka Connect และตำแหน่งการอ่านต้นทาง](docs/th/concepts/kafka-connect.md) |
| 204 | [Debezium outbox event routing](docs/en/concepts/debezium-event-router.md) | [การจัดเส้นทางเหตุการณ์ด้วย Debezium](docs/th/concepts/debezium-event-router.md) |
| 205 | [Listener retries and fixed backoff](docs/en/concepts/kafka-retries.md) | [การลองใหม่ของ Listener และการเว้นช่วงคงที่](docs/th/concepts/kafka-retries.md) |
| 206 | [Dead-letter topics and isolation](docs/en/concepts/dead-letter-topics.md) | [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](docs/th/concepts/dead-letter-topics.md) |
| 207 | [Dead-letter inspection and replay](docs/en/concepts/dead-letter-replay.md) | [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](docs/th/concepts/dead-letter-replay.md) |
| 208 | [Kafka consumer lag](docs/en/concepts/consumer-lag.md) | [การติดตามงานค้างของ Kafka Consumer](docs/th/concepts/consumer-lag.md) |

</details>

<details>
<summary>209–222 · Redis and caching · Redis และการจัดการ cache</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 209 | [Redis in the two services](docs/en/concepts/redis-roles.md) | [บทบาทของ Redis ในสองบริการ](docs/th/concepts/redis-roles.md) |
| 210 | [Redis keys and wallet isolation](docs/en/concepts/redis-keys.md) | [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](docs/th/concepts/redis-keys.md) |
| 211 | [Cache-aside reads](docs/en/concepts/cache-aside.md) | [การอ่านข้อมูลแบบ Cache-Aside](docs/th/concepts/cache-aside.md) |
| 212 | [Time to live and expiration](docs/en/concepts/cache-ttl.md) | [อายุของข้อมูลในแคชและ TTL](docs/th/concepts/cache-ttl.md) |
| 213 | [Cache stampede risk](docs/en/concepts/cache-stampede.md) | [ความเสี่ยงจาก Cache Stampede](docs/th/concepts/cache-stampede.md) |
| 214 | [Bulk eviction after a restore](docs/en/concepts/cache-eviction.md) | [การล้างแคชรายงานหลังการกู้คืนข้อมูล](docs/th/concepts/cache-eviction.md) |
| 215 | [Cached object compatibility](docs/en/concepts/cache-serialization.md) | [ความเข้ากันได้ของออบเจ็กต์ในแคช](docs/th/concepts/cache-serialization.md) |
| 216 | [Distributed request budgets](docs/en/concepts/distributed-rate-limiting.md) | [การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์](docs/th/concepts/distributed-rate-limiting.md) |
| 217 | [Atomic Lua scripts and bucket expiry](docs/en/concepts/redis-lua.md) | [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](docs/th/concepts/redis-lua.md) |
| 218 | [Per-instance fallback during a Redis outage](docs/en/concepts/rate-limit-fallback.md) | [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](docs/th/concepts/rate-limit-fallback.md) |
| 219 | [Notification request limits](docs/en/concepts/notification-limits.md) | [การจำกัดคำขอในบริการแจ้งเตือน](docs/th/concepts/notification-limits.md) |
| 220 | [After-commit broadcasting and duplicate suppression](docs/en/concepts/pubsub-delivery.md) | [การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ](docs/th/concepts/pubsub-delivery.md) |
| 221 | [Pub/Sub reconnects and missed updates](docs/en/concepts/pubsub-recovery.md) | [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](docs/th/concepts/pubsub-recovery.md) |
| 222 | [Redis memory pressure and eviction](docs/en/concepts/redis-monitoring.md) | [การเฝ้าระวังหน่วยความจำ Redis และการนำคีย์ออก](docs/th/concepts/redis-monitoring.md) |

</details>

<details>
<summary>223–229 · Sessions, releases and money between banks · เซสชัน การออกเวอร์ชัน และเงินระหว่างธนาคาร</summary>

| # | English | ภาษาไทย |
| ---: | --- | --- |
| 223 | [Idle sessions and signed-in devices](docs/en/concepts/server-sessions.md) | [เซสชันที่ไม่มีการใช้งานและอุปกรณ์ที่ลงชื่อเข้าใช้](docs/th/concepts/server-sessions.md) |
| 224 | [Password reset and email links](docs/en/concepts/email-links.md) | [การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล](docs/th/concepts/email-links.md) |
| 225 | [Passkeys (WebAuthn)](docs/en/concepts/passkeys.md) | [Passkey (WebAuthn)](docs/th/concepts/passkeys.md) |
| 226 | [Old audit months in object storage](docs/en/concepts/cold-storage.md) | [การย้าย audit log เก่าไป object storage](docs/th/concepts/cold-storage.md) |
| 227 | [GitOps with Argo CD](docs/en/concepts/gitops.md) | [GitOps ด้วย Argo CD](docs/th/concepts/gitops.md) |
| 228 | [Canary releases](docs/en/concepts/canary-release.md) | [การออกเวอร์ชันแบบ Canary](docs/th/concepts/canary-release.md) |
| 229 | [Saga: a transfer to another bank](docs/en/concepts/saga.md) | [Saga: การโอนไปธนาคารอื่น](docs/th/concepts/saga.md) |

</details>
