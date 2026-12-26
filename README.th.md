<a id="digital-wallet-full-stack-monorepo"></a>

# Digital Wallet — โครงการกระเป๋าเงินแบบ Full Stack

[English](README.en.md) · **ภาษาไทย** · [เลือกภาษา](README.md)

โปรเจกต์ Full Stack ที่จำลองการใช้เงินบาท (THB) เพื่อสาธิตวิธี **รักษายอดเงินให้ถูกต้องเมื่อหลายคำขอเข้ามาพร้อมกัน** ระบบใช้ Clean Architecture และตรวจขอบเขตด้วย ArchUnit ฝั่ง Backend เขียน SQL ผ่าน Spring `JdbcClient` ใช้ PostgreSQL 18 และส่งเหตุการณ์ด้วย Transactional Outbox ร่วมกับ Apache Kafka (KRaft) ส่วนหน้าจอใช้ Angular 22 Signals และ Tailwind CSS v4

[เริ่มใช้งาน](#quick-start-local-development-with-demo-data) · [สถาปัตยกรรม](#architecture) · [ความถูกต้องของยอดเงิน](#concurrency--money-correctness-guarantees) · [API](#rest--sse-api-summary) · [การทดสอบ](#verification--testing)

---

<a id="how-the-wallet-works"></a>

## ระบบกระเป๋าเงินทำงานอย่างไร

เริ่มจาก [ตามดูการโอนเงิน 70 บาท](docs/th/concepts.md) ตั้งแต่กดยืนยันจนได้รับใบเสร็จ หรือดู[การแฮชรหัสผ่านด้วย BCrypt](docs/th/concepts/passwords.md) จากนั้นเลือกอ่านเรื่อง [Spring Boot](#spring-boot-backend), [Angular](#angular-frontend), [Kafka](#kafka-and-event-driven-architecture), [Redis](#redis-and-caching), [การติดตามระบบ](#observability), [โครงสร้างพื้นฐาน](#database-and-infrastructure) หรือ [การทดสอบและ CI](#testing-and-continuous-integration) คู่มือทั้ง 229 หัวข้อตอบคำถามหน้าละหนึ่งข้อ พร้อมแผนภาพ ตัวอย่างโค้ดจริงสองช่วง และวิธีตรวจสอบด้วยตนเอง

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การยืนยันตัวตนและสิทธิ์ | [การแฮชรหัสผ่านด้วย BCrypt](docs/th/concepts/passwords.md) · [การล็อกบัญชีชั่วคราว](docs/th/concepts/account-lockout.md) · [การเข้าสู่ระบบด้วยการยืนยันตัวตนหลายปัจจัย](docs/th/concepts/mfa.md) · [รหัส TOTP และรหัสกู้คืนบัญชี](docs/th/concepts/totp.md) · [การใช้ JWT เป็น Access Token](docs/th/concepts/jwt.md) · [JWKS และการหมุนเวียนกุญแจลงนาม](docs/th/concepts/jwks.md) · [การกำหนดสิทธิ์ตามบทบาท](docs/th/concepts/rbac.md) · [OTP สำหรับอนุมัติการโอนเงิน](docs/th/concepts/transfer-otp.md) · [การตั้งรหัสผ่านใหม่และลิงก์ในอีเมล](docs/th/concepts/email-links.md) · [Passkey (WebAuthn)](docs/th/concepts/passkeys.md) |
| เซสชันในเบราว์เซอร์ | [การหมุนเวียน Refresh Token](docs/th/concepts/refresh-tokens.md) · [การตรวจพบ Refresh Token ที่ถูกใช้ซ้ำ](docs/th/concepts/refresh-reuse.md) · [คุกกี้ HttpOnly และการป้องกัน CSRF](docs/th/concepts/csrf.md) · [Interceptor สำหรับการยืนยันตัวตนใน Angular](docs/th/concepts/auth-interceptor.md) · [การประสานคำขอ Refresh ระหว่างแท็บ](docs/th/concepts/refresh-coordination.md) · [เซสชันที่ไม่มีการใช้งานและอุปกรณ์ที่ลงชื่อเข้าใช้](docs/th/concepts/server-sessions.md) |
| การรับมือเมื่อ API ขัดข้อง | [การจำกัดคำขอและ HTTP 429](docs/th/concepts/rate-limiting.md) · [Token Bucket และการใช้โควตาร่วมกัน](docs/th/concepts/token-bucket.md) · [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](docs/th/concepts/circuit-breaker.md) · [Timeout และการเว้นช่วงก่อนส่ง HTTP ซ้ำ](docs/th/concepts/http-retries.md) · [Problem Details และรหัสคำขอ](docs/th/concepts/problem-details.md) · [การลองใหม่และ Dead Letter Topic ใน Kafka](docs/th/concepts/dead-letter.md) |
| การแคชข้อมูล | [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](docs/th/concepts/caching.md) · [การคำนวณใหม่ การล้างแคช และการหมดอายุ](docs/th/concepts/cache-invalidation.md) · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](docs/th/concepts/cache-fallback.md) |
| การปกป้องและตรวจสอบความถูกต้องของข้อมูล | [การเข้ารหัสข้อมูลส่วนบุคคลและดัชนีค้นหา](docs/th/concepts/personal-data.md) · [การตรวจสอบความถูกต้องของบันทึก Audit](docs/th/concepts/audit-chain.md) · [การกระทบยอดบัญชีและ Snapshot](docs/th/concepts/reconciliation.md) · [การย้าย audit log เก่าไป object storage](docs/th/concepts/cold-storage.md) |
| เงื่อนไขการโอนและงานอัตโนมัติ | [วงเงินโอนรายวัน](docs/th/concepts/daily-limits.md) · [การแจ้งเตือนความเสี่ยงหลังโอนเงิน](docs/th/concepts/risk-alerts.md) · [การตั้งเวลาโอนเงินและการประสานงานระหว่าง Worker](docs/th/concepts/scheduled-transfers.md) · [Saga: การโอนไปธนาคารอื่น](docs/th/concepts/saga.md) |
| สถาปัตยกรรม | [Clean Architecture กับการโอนเงิน](docs/th/concepts/clean-architecture.md) · [Dependency Injection ใน Angular](docs/th/concepts/dependency-injection.md) · [การแบ่งโมดูลใน Modular Monolith](docs/th/concepts/modular-monolith.md) |
| Angular | [การจัดการสถานะด้วย Angular Signals](docs/th/concepts/signals.md) · [การคำนวณค่าจาก Signals ด้วย computed](docs/th/concepts/computed.md) · [NgRx Store และ Reducer](docs/th/concepts/ngrx-store.md) · [งานเบื้องหลังด้วย NgRx Effects และ RxJS](docs/th/concepts/ngrx-effects.md) · [การจัดเก็บข้อมูลด้วย NgRx Entity](docs/th/concepts/ngrx-entity.md) · [การเรนเดอร์แบบ OnPush](docs/th/concepts/onpush.md) · [การใช้ ID เพื่อติดตามแถวในรายการ](docs/th/concepts/list-tracking.md) |
| การโอนเงินและ PostgreSQL | [จำนวนเงินทศนิยมและข้อกำหนดของ PostgreSQL](docs/th/concepts/money.md) · [ธุรกรรมในฐานข้อมูล](docs/th/concepts/transactions.md) · [การบันทึกบัญชีเดบิตและเครดิตคู่กัน](docs/th/concepts/double-entry.md) · [คำขอพร้อมกันและ Race Condition](docs/th/concepts/concurrency.md) · [การล็อกแถวก่อนแก้ไขข้อมูล](docs/th/concepts/row-locks.md) · [การป้องกัน Deadlock](docs/th/concepts/deadlocks.md) · [Idempotency กับการส่งคำขอซ้ำอย่างปลอดภัย](docs/th/concepts/idempotency.md) · [ปัญหา N+1 และการโหลดข้อมูลเป็นชุด](docs/th/concepts/n-plus-one.md) · [การแบ่งหน้าด้วย Cursor](docs/th/concepts/cursor-pagination.md) |
| โครงสร้างพื้นฐานและการส่งข้อมูล | [เครือข่ายของ Docker Compose](docs/th/concepts/docker-compose.md) · [การบันทึกเหตุการณ์ด้วย Transactional Outbox](docs/th/concepts/outbox.md) · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](docs/th/concepts/kafka.md) · [การป้องกัน Consumer ประมวลผลซ้ำ](docs/th/concepts/deduplication.md) · [การกระจายข้อความด้วย Redis Pub/Sub](docs/th/concepts/redis.md) · [การส่งข้อมูลสดด้วย Server-Sent Events](docs/th/concepts/sse.md) |
| การติดตามและวิเคราะห์การทำงานของระบบ | [คู่มือทั้ง 23 หัวข้อ](#observability) · [ตรวจหาสาเหตุความล่าช้า](docs/th/concepts.md#finding-a-delay) · [คู่มือรับมือการแจ้งเตือน](docs/observability/runbook.md) |

หากต้องการติดตามการทำงานบนเครื่องของตัวเอง ดู [การตั้งค่า P0 และการสอบถามบันทึก](docs/observability/p0.md) และ [ลิงก์ติดตาม P1 และการเฝ้าติดตามการพึ่งพา](docs/observability/p1.md)

---

<a id="redis-and-caching"></a>

## Redis และการแคช

[หาก Redis ใช้งานไม่ได้จะเกิดอะไรขึ้น](docs/th/concepts.md#redis-and-caching) ระบบยังสร้างรายงานรายเดือนจาก ledger ได้ แต่ละ process จะจำกัดจำนวนคำขอแยกกัน และเบราว์เซอร์ที่เชื่อมต่อกับอีก instance อาจพลาดการแจ้งเตือนแบบสด ข้อความในกล่องแจ้งเตือนยังอยู่ใน PostgreSQL

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การตั้งค่าและคีย์ | [บทบาทของ Redis ในสองบริการ](docs/th/concepts/redis-roles.md) · [การออกแบบคีย์ Redis และแยกข้อมูลกระเป๋า](docs/th/concepts/redis-keys.md) |
| การอ่านรายงาน | [การแคชรายงานของเดือนที่สิ้นสุดแล้ว](docs/th/concepts/caching.md) · [การอ่านข้อมูลแบบ Cache-Aside](docs/th/concepts/cache-aside.md) · [อายุของข้อมูลในแคชและ TTL](docs/th/concepts/cache-ttl.md) · [ความเสี่ยงจาก Cache Stampede](docs/th/concepts/cache-stampede.md) |
| การปรับปรุงและกู้คืนรายงาน | [การคำนวณใหม่ การล้างแคช และการหมดอายุ](docs/th/concepts/cache-invalidation.md) · [การล้างแคชรายงานหลังการกู้คืนข้อมูล](docs/th/concepts/cache-eviction.md) · [ความเข้ากันได้ของออบเจ็กต์ในแคช](docs/th/concepts/cache-serialization.md) · [การอ่านฐานข้อมูลเมื่อแคชขัดข้อง](docs/th/concepts/cache-fallback.md) |
| โควตาคำขอร่วม | [การจำกัดคำขอและ HTTP 429](docs/th/concepts/rate-limiting.md) · [Token Bucket และการใช้โควตาร่วมกัน](docs/th/concepts/token-bucket.md) · [การใช้โควตาคำขอร่วมกันหลายอินสแตนซ์](docs/th/concepts/distributed-rate-limiting.md) · [การใช้ Lua แบบอะตอมมิกและอายุของ Bucket](docs/th/concepts/redis-lua.md) |
| เมื่อระบบจำกัดคำขอขัดข้อง | [Circuit Breaker และระบบสำรองเมื่อ Redis ล่ม](docs/th/concepts/circuit-breaker.md) · [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](docs/th/concepts/rate-limit-fallback.md) · [การจำกัดคำขอในบริการแจ้งเตือน](docs/th/concepts/notification-limits.md) |
| ข้อมูลสดและการติดตามระบบ | [การกระจายข้อความด้วย Redis Pub/Sub](docs/th/concepts/redis.md) · [การกระจายข้อความหลัง Commit และการป้องกันข้อมูลซ้ำ](docs/th/concepts/pubsub-delivery.md) · [การเชื่อมต่อ Pub/Sub ใหม่และข้อความที่พลาด](docs/th/concepts/pubsub-recovery.md) · [การเฝ้าระวังหน่วยความจำ Redis และการนำคีย์ออก](docs/th/concepts/redis-monitoring.md) |

---

<a id="kafka-and-event-driven-architecture"></a>

## Kafka และสถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์

[ตามเส้นทางการโอนจากบัญชีไปยังกล่องแจ้งเตือนของผู้รับ](docs/th/concepts.md#after-the-payment) ตามค่าเริ่มต้น แอปจะอ่านแถวที่รอส่งและเผยแพร่เหตุการณ์เอง ส่วน [การซ้อนทับ CDC](docker-compose.cdc.yml) เป็นทางเลือกที่ใช้ Debezium อ่านรายการที่เพิ่มและ commit แล้วจาก PostgreSQL ทั้งสองวิธีบันทึกการโอนและเหตุการณ์ใน outbox ภายใน transaction เดียวกัน

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| เหตุการณ์และสัญญาข้อมูล | [สถาปัตยกรรมที่ขับเคลื่อนด้วยเหตุการณ์](docs/th/concepts/event-driven-architecture.md) · [เหตุการณ์และกลุ่มผู้บริโภคใน Kafka](docs/th/concepts/kafka.md) · [การแบ่งงานด้วย Kafka Consumer Group](docs/th/concepts/kafka-consumer-groups.md) · [คีย์ของข้อความ รหัสเหตุการณ์ และ Offset](docs/th/concepts/kafka-event-identity.md) · [การเปลี่ยน Schema ของเหตุการณ์](docs/th/concepts/event-schema-evolution.md) · [การทดสอบสัญญาเหตุการณ์ Kafka](docs/th/concepts/event-contracts.md) |
| ลำดับและการส่งข้อความ | [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](docs/th/concepts/kafka-partitions.md) · [ลำดับเหตุการณ์ข้าม Topic](docs/th/concepts/event-ordering.md) · [การส่งอย่างน้อยหนึ่งครั้งและความล้มเหลวบางส่วน](docs/th/concepts/at-least-once.md) · [การป้องกัน Consumer ประมวลผลซ้ำ](docs/th/concepts/deduplication.md) · [ความสอดคล้องของรายงานเมื่อประมวลผลครบ](docs/th/concepts/eventual-consistency.md) |
| Outbox แบบธุรกรรม | [การบันทึกเหตุการณ์ด้วย Transactional Outbox](docs/th/concepts/outbox.md) · [Callback เมื่อธุรกรรมสิ้นสุด](docs/th/concepts/transaction-callbacks.md) · [การประสานงานระหว่าง Outbox Publisher](docs/th/concepts/publisher-coordination.md) · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](docs/th/concepts/event-retention.md) · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](docs/th/concepts/trace-propagation.md) |
| การจับข้อมูลการเปลี่ยนแปลง | [การจับการเปลี่ยนแปลงข้อมูลด้วย Debezium](docs/th/concepts/change-data-capture.md) · [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](docs/th/concepts/outbox-routing.md) · [Logical Replication Slot และ WAL ที่ค้าง](docs/th/concepts/replication-slots.md) · [Kafka Connect และตำแหน่งการอ่านต้นทาง](docs/th/concepts/kafka-connect.md) · [การจัดเส้นทางเหตุการณ์ด้วย Debezium](docs/th/concepts/debezium-event-router.md) |
| ข้อผิดพลาดและการกู้คืน | [การลองใหม่ของ Listener และการเว้นช่วงคงที่](docs/th/concepts/kafka-retries.md) · [การลองใหม่และ Dead Letter Topic ใน Kafka](docs/th/concepts/dead-letter.md) · [การแยกข้อความที่ประมวลผลไม่ได้ด้วย Dead Letter Topic](docs/th/concepts/dead-letter-topics.md) · [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](docs/th/concepts/dead-letter-replay.md) |
| การดูแล Kafka | [Kafka Broker และ KRaft Controller](docs/th/concepts/kafka-kraft.md) · [การทำสำเนา Kafka และ In-Sync Replicas](docs/th/concepts/kafka-replication.md) · [Offset และการจัดสรรพาร์ทิชันใหม่](docs/th/concepts/kafka-offsets.md) · [การติดตามงานค้างของ Kafka Consumer](docs/th/concepts/consumer-lag.md) |

---

<a id="observability"></a>

## การติดตามและวิเคราะห์การทำงานของระบบ

[ตรวจสอบสาเหตุที่ข้อความแจ้งเตือนการโอนมาถึงช้า](docs/th/concepts.md#finding-a-delay) โดยดู metrics, logs และ traces หากมีการแจ้งเตือนให้เริ่มจาก [runbook](docs/observability/runbook.md) ถ้าลูกค้าหลายคนพบอาการคล้ายกัน ให้เปรียบเทียบ [วัตถุประสงค์ระดับบริการ](docs/observability/slo.md)

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| ตัวชี้วัดและแดชบอร์ด | [การเก็บตัวชี้วัดด้วย Prometheus](docs/th/concepts/prometheus.md) · [แดชบอร์ดและหน้า Explore ของ Grafana](docs/th/concepts/grafana.md) · [Counter และ DistributionSummary ใน Micrometer](docs/th/concepts/micrometer.md) · [Gauge และความสดใหม่ของข้อมูล](docs/th/concepts/metric-gauges.md) · [การค้นหาเป้าหมายของ Prometheus](docs/th/concepts/prometheus-discovery.md) · [Exporter สำหรับระบบโครงสร้างพื้นฐาน](docs/th/concepts/prometheus-exporters.md) · [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](docs/th/concepts/http-histograms.md) |
| Log และการเชื่อมโยงคำขอ | [การรวบรวม Log ด้วย Grafana Alloy](docs/th/concepts/alloy.md) · [การค้นหา Log ของคำขอด้วย Loki](docs/th/concepts/loki.md) · [การเขียน Log แบบมีโครงสร้างด้วย ECS](docs/th/concepts/structured-logging.md) · [LogQL และการเลือก Label](docs/th/concepts/logql.md) · [การกรองและกำหนดอายุ Log](docs/th/concepts/log-retention.md) |
| การติดตามคำขอข้ามบริการ | [การติดตามคำขอข้ามบริการด้วย Jaeger](docs/th/concepts/jaeger.md) · [ความสัมพันธ์ระหว่าง Request ID กับ Trace ID](docs/th/concepts/trace-correlation.md) · [การสุ่มเก็บ Trace และส่งออกผ่าน OTLP](docs/th/concepts/trace-export.md) · [การส่งต่อ Trace ผ่าน Outbox และ Kafka](docs/th/concepts/trace-propagation.md) |
| ระดับบริการและการแจ้งเตือน | [กฎการแจ้งเตือนและ Alertmanager](docs/th/concepts/alertmanager.md) · [PromQL และ Recording Rules](docs/th/concepts/prometheus-recording-rules.md) · [เป้าหมายระดับบริการของการโอนเงิน](docs/th/concepts/transfer-slos.md) · [Error Budget และโควตาความผิดพลาดที่เหลือ](docs/th/concepts/error-budgets.md) · [การแจ้งเตือนอัตราการใช้ Error Budget หลายช่วงเวลา](docs/th/concepts/burn-rate.md) · [การระงับและจัดเส้นทางแจ้งเตือน](docs/th/concepts/alert-inhibition.md) · [คู่มือรับมือการแจ้งเตือนและการตรวจความครบถ้วน](docs/th/concepts/alert-runbooks.md) |

---

<a id="spring-boot-backend"></a>

## ระบบหลังบ้านด้วย Spring Boot

[ตามดูการโอนเงินผ่าน Spring](docs/th/concepts.md#spring-boot-backend) เพื่อดูว่าระบบปฏิเสธคำขอที่จุดไหนได้บ้าง ยอดเงินทั้งสองฝั่งเปลี่ยนพร้อมกันเมื่อใด และ publisher รู้ได้อย่างไรว่ารายการ commit แล้ว

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การเริ่มระบบและเชื่อมส่วนประกอบ | [การเริ่ม Spring Boot และค้นหา Component](docs/th/concepts/spring-boot.md) · [การฉีด Dependency ผ่าน Constructor ใน Spring](docs/th/concepts/spring-dependency-injection.md) · [การสร้างและกำหนดค่า Spring Bean](docs/th/concepts/spring-beans.md) · [วงจรชีวิต Bean และการหยุดระบบ](docs/th/concepts/bean-lifecycle.md) · [การผูกค่ากำหนดกับชนิดข้อมูล](docs/th/concepts/spring-properties.md) · [การเลือก Bean ตามเงื่อนไข](docs/th/concepts/conditional-beans.md) · [Spring Profile และงานเมื่อเริ่มระบบ](docs/th/concepts/spring-profiles.md) |
| คำขอและข้อผิดพลาด | [Servlet Filter และบริบทของคำขอ](docs/th/concepts/servlet-filters.md) · [ลำดับ Filter ใน Spring Security](docs/th/concepts/security-filter-chain.md) · [การจับคู่คำขอใน Spring MVC](docs/th/concepts/spring-mvc.md) · [การตรวจข้อมูลด้วย Jakarta Bean Validation](docs/th/concepts/bean-validation.md) · [Controller Advice และการจัดการข้อยกเว้น](docs/th/concepts/exception-handling.md) |
| การเรียกเมธอดและธุรกรรม | [การแยกงานส่วนกลางด้วย Spring AOP](docs/th/concepts/spring-aop.md) · [Spring Proxy และการเรียกเมธอดในคลาสเดียวกัน](docs/th/concepts/spring-proxies.md) · [การใช้ธุรกรรมร่วมกันด้วย Transaction Propagation](docs/th/concepts/transaction-propagation.md) · [กฎ Rollback เมื่อเข้าสู่ระบบไม่สำเร็จ](docs/th/concepts/transaction-rollback.md) |
| งานเบื้องหลัง | [Callback เมื่อธุรกรรมสิ้นสุด](docs/th/concepts/transaction-callbacks.md) · [การตรวจงานตามเวลาและการประสาน Worker](docs/th/concepts/spring-scheduling.md) |

---

<a id="angular-frontend"></a>

## ส่วนติดต่อผู้ใช้ด้วย Angular

ลองเปิด [หน้าประวัติบนมือถือ](docs/th/concepts.md#angular-frontend) เพื่อตามดูการทำงานของหน้าเว็บ หรือไล่ดูการโอนตั้งแต่กรอกฟอร์มจนส่ง HTTP request สำหรับการใช้ state ร่วมกันและการแสดงผล ดู [การใช้ ID เพื่อติดตามแถวในรายการ](docs/th/concepts/list-tracking.md) และ [การเรนเดอร์แบบ OnPush](docs/th/concepts/onpush.md)

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การเริ่มระบบและกำหนดเส้นทางใน Angular | [Standalone Component และการเริ่ม Angular](docs/th/concepts/angular-bootstrap.md) · [เส้นทางซ้อนและ Router Outlet](docs/th/concepts/angular-routing.md) · [Lazy Loading และ Dynamic Import](docs/th/concepts/lazy-loading.md) · [การควบคุมเส้นทางด้วย Functional Guard](docs/th/concepts/route-guards.md) · [การรับพารามิเตอร์จากเส้นทางเป็น Component Input](docs/th/concepts/route-inputs.md) · [Dependency Injection ระดับเส้นทาง](docs/th/concepts/route-providers.md) · [วงจรชีวิต Component และการคืนทรัพยากร](docs/th/concepts/lifecycle.md) |
| ฟอร์มและการสื่อสารระหว่าง Component | [Reactive Forms และการกำหนดชนิดข้อมูล](docs/th/concepts/reactive-forms.md) · [การตรวจแบบฟอร์มและสถานะการส่ง](docs/th/concepts/form-validation.md) · [การเปลี่ยนค่าและกู้คืนฟอร์มโดยไม่ส่ง Event](docs/th/concepts/form-events.md) · [การเก็บแบบร่างโอนเงินในหน่วยความจำ](docs/th/concepts/transfer-draft.md) · [Signal Input, Output และการผูกข้อมูลสองทาง](docs/th/concepts/component-bindings.md) · [การควบคุมโครงสร้างหน้าจอด้วย Directive และ Effect](docs/th/concepts/role-directive.md) |
| การเรียกข้อมูลผ่าน HTTP ใน Angular | [การส่งพารามิเตอร์ผ่าน HttpClient](docs/th/concepts/http-client.md) · [การแชร์ผล HTTP ด้วย shareReplay](docs/th/concepts/observable-sharing.md) |
| HTTP และการจัดการข้อผิดพลาด | [ลำดับการทำงานของ HTTP Interceptor](docs/th/concepts/http-interceptors.md) · [การรายงานข้อผิดพลาด HTTP และปัญหาเครือข่าย](docs/th/concepts/http-errors.md) · [การแปลงข้อผิดพลาด HTTP ด้วย Either](docs/th/concepts/either.md) · [การรับ SSE พร้อมยืนยันตัวตนในเบราว์เซอร์](docs/th/concepts/angular-stream-client.md) · [การรับมือเมื่อโหลดไฟล์หน้าเว็บไม่สำเร็จ](docs/th/concepts/chunk-recovery.md) |
| RxJS และสถานะแบบ Reactive | [RxJS Observable กับการค้นหาผู้รับเงิน](docs/th/concepts/rxjs.md) · [การแปลง Observable เป็น Signal](docs/th/concepts/rxjs-interop.md) · [การยกเลิก Subscription ด้วย takeUntilDestroyed](docs/th/concepts/subscription-cleanup.md) · [การตรวจสถานะซ้ำแบบมีขอบเขตด้วย RxJS](docs/th/concepts/rxjs-polling.md) · [การทดสอบ RxJS ด้วย Marble และเวลาจำลอง](docs/th/concepts/marble-tests.md) · [NgRx DevTools และการปกปิดข้อมูลใน State](docs/th/concepts/ngrx-devtools.md) |
| ภาษาและการแสดงผล | [Angular i18n และการสร้างเว็บแยกภาษา](docs/th/concepts/angular-i18n.md) · [การดึงข้อความแปลและตรวจไฟล์ XLIFF](docs/th/concepts/translation-workflow.md) · [การเลือกภาษาและรักษาเส้นทาง URL](docs/th/concepts/language-switching.md) · [การสร้าง Pipe สำหรับแสดงจำนวนเงินบาท](docs/th/concepts/currency-pipe.md) |
| การปรับหน้าจอและการเข้าถึง | [เมนูที่ปรับตามหน้าจอด้วย Tailwind](docs/th/concepts/responsive-layout.md) · [ตารางและการ์ดประวัติธุรกรรมตามขนาดหน้าจอ](docs/th/concepts/responsive-history.md) · [เงื่อนไขในเทมเพลตและสถานะโหลดข้อมูล](docs/th/concepts/template-control-flow.md) · [การค้นหาอัตโนมัติที่รองรับคีย์บอร์ด](docs/th/concepts/combobox.md) |

---

<a id="database-and-infrastructure"></a>

## ฐานข้อมูลและโครงสร้างพื้นฐาน

[เลือกวิธีรันบนเครื่อง](docs/th/concepts.md#choosing-a-local-setup) หรือ [เปรียบเทียบวิธีกู้คืน](docs/th/concepts.md#recovery-choices) ค่าตั้งต้นใช้ฐานข้อมูล PostgreSQL สองฐานและ Kafka broker หนึ่งตัว หากจะใช้สาม broker หรือเก็บ WAL ของฐานกระเป๋าเงินระยะยาว ให้ใช้ไฟล์ Compose เสริม

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| โครงสร้างฐานข้อมูลและการย้ายข้อมูล | [การจัดเวอร์ชัน Migration ด้วย Flyway](docs/th/concepts/flyway.md) · [การย้ายข้อมูลด้วย Java](docs/th/concepts/java-migrations.md) · [การแยก PostgreSQL Schema ตามโมดูล](docs/th/concepts/schema-ownership.md) · [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](docs/th/concepts/database-per-service.md) · [ความเข้ากันได้ของ Schema ระหว่างอัปเกรด](docs/th/concepts/migration-compatibility.md) |
| การค้นหาและการเชื่อมต่อ PostgreSQL | [คีย์หลัก คีย์นอก และข้อกำหนดของตาราง](docs/th/concepts/relational-constraints.md) · [ดัชนีหลายคอลัมน์สำหรับประวัติธุรกรรม](docs/th/concepts/indexing.md) · [ดัชนีเฉพาะส่วนสำหรับงานที่รอดำเนินการ](docs/th/concepts/partial-indexes.md) · [JdbcClient และการผูกพารามิเตอร์ SQL](docs/th/concepts/jdbc.md) · [JSONB และข้อมูลกำกับเหตุการณ์](docs/th/concepts/jsonb.md) · [การใช้ UPSERT กับยอดสรุปรายวัน](docs/th/concepts/upserts.md) · [การใช้ Connection Pool ของ HikariCP](docs/th/concepts/connection-pooling.md) · [Timeout ของฐานข้อมูลและข้อผิดพลาดที่ลองใหม่ได้](docs/th/concepts/database-timeouts.md) |
| Docker และการดูแลระบบขณะทำงาน | [การสร้าง Docker Image แบบหลายขั้น](docs/th/concepts/docker-images.md) · [โปรไฟล์และไฟล์เสริมของ Docker Compose](docs/th/concepts/compose-profiles.md) · [Docker Volume และการแยกข้อมูลฐานข้อมูล](docs/th/concepts/docker-volumes.md) · [การตรวจ Startup, Readiness และ Liveness](docs/th/concepts/health-checks.md) · [การอัปเดตทีละชุดและการหยุดระบบอย่างปลอดภัย](docs/th/concepts/rolling-updates.md) · [GitOps ด้วย Argo CD](docs/th/concepts/gitops.md) · [การออกเวอร์ชันแบบ Canary](docs/th/concepts/canary-release.md) |
| nginx และการส่งข้อมูลให้เบราว์เซอร์ | [การใช้ nginx เป็น Reverse Proxy](docs/th/concepts/nginx-proxy.md) · [การค้นหาบริการและกระจายโหลด](docs/th/concepts/nginx-balancing.md) · [การส่ง SSE ผ่าน nginx](docs/th/concepts/nginx-streaming.md) · [การเปิดเส้นทาง SPA และแคชในเบราว์เซอร์](docs/th/concepts/spa-routing.md) |
| การดูแล Kafka | [Kafka Broker และ KRaft Controller](docs/th/concepts/kafka-kraft.md) · [พาร์ทิชัน คีย์ และลำดับข้อความใน Kafka](docs/th/concepts/kafka-partitions.md) · [การทำสำเนา Kafka และ In-Sync Replicas](docs/th/concepts/kafka-replication.md) · [Offset และการจัดสรรพาร์ทิชันใหม่](docs/th/concepts/kafka-offsets.md) · [การประสานงานระหว่าง Outbox Publisher](docs/th/concepts/publisher-coordination.md) · [ระยะเวลาเก็บเหตุการณ์และการลบเป็นชุด](docs/th/concepts/event-retention.md) |
| การสำรองและกู้คืนข้อมูล | [การสำรองข้อมูลแบบ Logical ด้วย pg_dump](docs/th/concepts/logical-backups.md) · [การกู้คืนในพื้นที่ทดสอบและการตรวจความสอดคล้อง](docs/th/concepts/restore-validation.md) · [การจัดเก็บ Write-Ahead Log](docs/th/concepts/wal-archiving.md) · [การสำรองข้อมูลแบบ Physical และอายุการเก็บ](docs/th/concepts/base-backups.md) · [การกู้คืนข้อมูลตามจุดเวลา](docs/th/concepts/pitr.md) |

[แผนภาพฐานข้อมูล](docs/architecture/postgresql-erd.svg) · [คำสั่งสำรองข้อมูล](#backup-and-restore) · [การดูแลระบบ](#operations)

---

<a id="testing-and-continuous-integration"></a>

## การทดสอบและ Continuous Integration

[ค้นหา Workflow ที่เกี่ยวข้องกับการแก้ไข](docs/th/concepts.md#which-workflow-should-i-look-for) หรือดูว่ารายการชำระเงินผ่านการตรวจสอบด้านล่างอย่างไร GitHub Actions สร้างและทดสอบระบบในสภาพแวดล้อมชั่วคราว โปรเจกต์นี้ยังไม่มี workflow สำหรับ deploy ไปยัง staging หรือ production

| กลุ่มเนื้อหา | คู่มือรายหัวข้อ |
| --- | --- |
| การทดสอบ Java | [JUnit และการทดสอบค่าขอบเขต](docs/th/concepts/junit.md) · [การจำลอง Repository ด้วย Mockito](docs/th/concepts/mockito.md) · [Testcontainers และการเชื่อมบริการเข้ากับ Spring](docs/th/concepts/testcontainers.md) · [การทดสอบ Spring Boot ด้วย MockMvc](docs/th/concepts/mockmvc.md) · [การทดสอบคำขอที่เกิดพร้อมกัน](docs/th/concepts/concurrency-tests.md) · [การจำลองความขัดข้องและทดสอบการฟื้นตัว](docs/th/concepts/chaos-testing.md) · [การซ้อมสำรองและกู้คืนข้อมูล](docs/th/concepts/restore-tests.md) |
| สถาปัตยกรรมและสัญญาข้อมูล | [การตรวจสอบกฎสถาปัตยกรรมด้วย ArchUnit](docs/th/concepts/archunit.md) · [การทดสอบขอบเขตความเป็นเจ้าของตาราง](docs/th/concepts/table-ownership.md) · [กฎ ESLint สำหรับสถาปัตยกรรม Angular](docs/th/concepts/eslint-boundaries.md) · [การตรวจสอบ OpenAPI Snapshot และสัญญา TypeScript](docs/th/concepts/openapi-tests.md) · [การทดสอบสัญญาเหตุการณ์ Kafka](docs/th/concepts/event-contracts.md) |
| การทดสอบบนเบราว์เซอร์และประสิทธิภาพ | [การทดสอบด้วย Angular TestBed และ Vitest](docs/th/concepts/vitest.md) · [การทดสอบบนเบราว์เซอร์ด้วย Playwright](docs/th/concepts/playwright.md) · [การตรวจการเข้าถึงอัตโนมัติด้วย axe](docs/th/concepts/accessibility-tests.md) · [การทดสอบโหลดด้วย k6](docs/th/concepts/k6.md) |
| คุณภาพและความครอบคลุมของชุดทดสอบ | [การจัดรูปแบบและตรวจโค้ดแบบสถิต](docs/th/concepts/style-checks.md) · [การวัดความครอบคลุมด้วย JaCoCo และ LCOV](docs/th/concepts/coverage.md) · [การทดสอบคุณภาพชุดทดสอบด้วย PIT](docs/th/concepts/mutation-testing.md) · [SonarQube Cloud และเกณฑ์คุณภาพ](docs/th/concepts/sonarqube.md) · [ขีดจำกัดขนาดไฟล์ของ Angular Production Build](docs/th/concepts/bundle-budgets.md) |
| การผสานรวมต่อเนื่อง | [GitHub Actions และการกรองตามเส้นทางไฟล์](docs/th/concepts/github-actions.md) · [งาน Build และแคช Dependency ใน CI](docs/th/concepts/ci-builds.md) · [รายงาน CI และไฟล์สำหรับตรวจสอบข้อผิดพลาด](docs/th/concepts/ci-artifacts.md) · [สภาพแวดล้อมชั่วคราวและขอบเขตการส่งมอบ](docs/th/concepts/ci-delivery.md) · [การตรวจสอบบนเครื่องด้วย PowerShell](docs/th/concepts/local-verification.md) · [การทดสอบ Workflow และกฎแจ้งเตือน](docs/th/concepts/monitoring-tests.md) |
| การตรวจสอบความปลอดภัย | [Dependabot และ npm audit](docs/th/concepts/dependency-updates.md) · [การสแกน Repository และ Image ด้วย Trivy](docs/th/concepts/trivy.md) · [การตรวจ Dependency ด้วย OWASP Dependency-Check](docs/th/concepts/dependency-check.md) · [การตรวจระบบขณะทำงานด้วย OWASP ZAP](docs/th/concepts/zap-baseline.md) |

[ตรวจสอบบนเครื่อง](#verification--testing) · [เปรียบเทียบ Workflow ทั้งหก](docs/th/concepts.md#which-workflow-should-i-look-for)

---

<a id="tech-stack"></a>

## เทคโนโลยีที่ใช้
- **ส่วนหลังบ้าน (`backend/`)**: Java 21, Maven Wrapper (`mvnw`), Spring Boot `4.2.0`, Spring `JdbcClient` (ไม่มี JPA), PostgreSQL 18 (`uuidv7()`, `TIMESTAMPTZ`, `NUMERIC(19,2)`, `JSONB`), Flyway (`V1`–`V33`, รวมถึง [การย้ายข้อมูลด้วย Java](docs/th/concepts/java-migrations.md)), Spring Security (JWT แบบ stateless + โทเค็น SHA-256 ที่ผ่านการแฮชแบบหมุนเวียนพร้อมการตรวจจับการใช้งานซ้ำ, `USER`/`ADMIN` การแยกบทบาท, การจำกัดอัตราแบบในหน่วยความจำหรือ Redis), Jakarta Validation, Spring สำหรับ Apache Kafka, Micrometer + Prometheus, springdoc-openapi Swagger UI (`dev` เฉพาะโปรไฟล์)
- **บริการแจ้งเตือน (`notification-service/`)**: แอปพลิเคชัน Spring Boot ที่สองบนสแต็กเดียวกัน กล่องจดหมาย SSE แบบสดและกล่องจดหมายจำลอง รับข้อมูลจากเหตุการณ์ Kafka เท่านั้น
- **ส่วนหน้าบ้าน (`frontend/`)**: Angular `22.3` (คอมโพเนนต์แบบแยกเดี่ยว + Signals + NgRx Store, Effects และ Entity), Tailwind CSS v4 (ธีม Light Fintech Sapphire -> Ocean Teal), การวางแบบที่ตอบสนอง (การนำทางส่วนหัวบนเดสก์ท็อป + การนำทางด้านล่างบนมือถือ), `proxy.conf.json`, Vitest, Playwright E2E, `angular-eslint`, Prettier
- **โครงสร้างพื้นฐานและคุณภาพ**: Docker Compose (`postgres:18-alpine` + `apache/kafka:3.9.0` โหมด KRaft, โปรไฟล์ `app` แบบเลือกได้พร้อมภาพ backend + nginx frontend), Testcontainers, ArchUnit, Spotless (`palantirJavaFormat`), Checkstyle, JaCoCo, PIT การทดสอบ Mutation, OpenAPI contract snapshot (`docs/openapi.json`) + ประเภท TypeScript ที่สร้าง, axe-core เกตการเข้าถึง, Prometheus กฎการแจ้งเตือน, k6 การทดสอบโหลด, GitHub Actions CI (กรองตามเส้นทาง `backend/`, `frontend/`, SonarQube Cloud), Dependabot

---

<a id="repository-layout"></a>

## โครงสร้างโครงการ
```text
digital-wallet/
├── backend/src/main/java/com/example/wallet/
│   ├── shared/          # module: outbox, events, metrics and common types
│   ├── audit/           # module: audit log and hash chain
│   ├── ledger/          # module: wallets, balances, ledger entries, history, reconciliation
│   ├── identity/        # module: users, login, tokens, 2FA and step-up
│   ├── notification/    # module: asks the notification service to deliver messages
│   ├── recipient/       # module: recipient lookup, saved recipients, aliases, banks
│   ├── transfer/        # module: transfers, OTP, reversals, receipts, daily limit, favorites
│   ├── interbank/       # module: transfers to another bank (saga, refund, comparison)
│   ├── payment/         # module: top-ups, saved cards and payment webhooks
│   ├── risk/            # module: fraud and velocity alerts
│   ├── scheduling/      # module: one-time and recurring transfers
│   ├── reporting/       # module: summaries and monthly statements
│   ├── admin/           # module: admin console API and cross-module queries
│   │                    # modules use the same layers: domain/, application/, adapter/
│   │                    # other modules may use only a module's api/
│   └── config/          # wires the modules: security rules, error responses, rate limiting, cache, OpenAPI, DevDataSeeder
├── frontend/src/app/
│   ├── core/            # API clients, session, guards, interceptors, wallet state
│   ├── domain/          # entities, repository contracts, use cases, shared types
│   ├── data/            # repository implementations and DTO mappers
│   ├── layout/          # application shell
│   ├── shared/          # reusable UI and helpers
│   ├── features/        # account, admin, auth, dashboard, history, mailbox, receipt, transfer
│   └── injection*.ts    # domain providers for the app and lazy admin area
├── frontend/e2e/        # Playwright full-stack E2E + axe accessibility tests
├── docs/openapi.json    # reviewed API contract snapshot (OpenApiContractSnapshotTest)
├── infra/               # Prometheus and Alertmanager config, alert rules, Grafana dashboards
├── k6/                  # load & concurrency benchmark (+ RESULTS.md)
├── README.en.md / README.th.md
├── docs/en/             # English walkthrough (concepts.md) and guides (concepts/)
├── docs/th/             # คู่มือภาษาไทย (concepts.md) และบทเรียนรายหัวข้อ (concepts/)
├── scripts/verify-all.ps1  # local checks with optional security stages
├── .github/workflows/   # backend-ci, notification-ci, frontend-ci, e2e, security, sonar
├── docker-compose.yml   # plus optional parts: .monitoring, .pitr, .kafka-cluster, .backup, .replica, .cdc
├── AGENTS.md / CLAUDE.md / GEMINI.md
└── PROGRESS.md
```

---

<a id="architecture"></a>

## สถาปัตยกรรม

<a id="system-overview"></a>

### ภาพรวมระบบ

![ภาพรวม Angular, Spring Boot, Redis, PostgreSQL, Kafka และระบบติดตาม](docs/architecture/system-overview.svg)

**ตามเส้นทางการโอนเงิน** Angular ส่งคำขอโอนผ่าน REST เมื่อเปิดใช้ Redis แล้ว Spring Boot จะตรวจจำนวนคำขอผ่าน Redis จากนั้นจึง commit ยอดเงิน รายการใน ledger และเหตุการณ์ใน outbox พร้อมกันใน PostgreSQL เส้นประแสดงขั้นตอนหลัง commit เมื่อ publisher อ่าน outbox แล้วส่งเหตุการณ์ไปยัง Kafka ฝั่ง Backend มี listener ที่ปรับยอดสรุปและประเมินความเสี่ยง ส่วนบริการแจ้งเตือนแยกเก็บข้อความลงฐานข้อมูลของตัวเองแล้วส่งไปยังเบราว์เซอร์ที่เชื่อมต่ออยู่ผ่าน SSE

**ตามหาคำขอใน Grafana** เริ่มจากช่วงที่ latency พุ่งสูงใน Prometheus หา log ที่ตรงกันของ Backend ใน Loki แล้วเปิด trace ที่เชื่อมไปยัง Jaeger ชุด [ประกอบโปรไฟล์การสังเกตได้](docker-compose.yml) รวมบริการเหล่านี้และ Alloy สำหรับรวบรวม log ไว้ด้วย ตั้งค่า `TRACING_EXPORT_ENABLED=true` เพื่อส่ง span ออกไป ส่วน [การซ้อนทับการเฝ้าติดตาม](docker-compose.monitoring.yml) เพิ่ม exporter สำหรับ PostgreSQL, Kafka และ Redis ดู [การตั้งค่าการบันทึก](docs/observability/p0.md) และ [คู่มือ trace และ exporter](docs/observability/p1.md)

มีแอปพลิเคชันสามตัว: Angular SPA, Spring Boot backend และ [บริการแจ้งเตือน](#notification-service) Backend เป็น **monolith แบบ modular** [โมดูล Maven](backend/pom.xml) เริ่มต้นจาก [DigitalWalletBackendApplication](backend/src/main/java/com/example/wallet/DigitalWalletBackendApplication.java) HTTP handlers ผู้รับฟัง Kafka งานที่กำหนดเวลา และงาน batch แบ่งปันการติดตั้งนั้น แพ็กเกจแยกความรับผิดชอบ และ PostgreSQL ให้ขอบเขตการดำเนินการสำหรับการเคลื่อนไหวของเงิน

| คำถาม | เริ่มต้นที่นี่ |
| --- | --- |
| บริการ Docker Compose, overlay และระบบ Observability เชื่อมกันอย่างไร? | [โครงสร้าง Infrastructure และ Docker Compose](#docker-compose-infrastructure) |
| ตาราง PostgreSQL มีความสัมพันธ์กันอย่างไร? | [แผนภาพความสัมพันธ์ของฐานข้อมูล](#database-er-diagram) |
| หน้าเว็บได้รับข้อมูลจากที่ไหน? | [โครงสร้างโครงการ Angular](#angular-project-structure) |
| อะไรทำงานอยู่ภายใน backend? | [การแบ่งโมดูลใน Spring Boot](#spring-boot-modular-monolith) |
| อะไรทำงานอยู่ภายนอก และทำไม? | [บริการแจ้งเตือน](#notification-service) |
| แอปพลิเคชันทั้งสองตัวนำไปใช้ Clean Architecture อย่างไร? | [เส้นทางการโอนเงินตามแนวทาง Clean Architecture](#clean-architecture-across-a-transfer) |
| เกิดอะไรขึ้นหลังจาก commit? | [บริการที่ต้องใช้ขณะรัน](#runtime-dependencies) และ [ลำดับการโอน](#transfer-one-transaction-then-asynchronous-side-effects) |

<a id="docker-compose-infrastructure"></a>

### โครงสร้าง Infrastructure และ Docker Compose

[เปิดแผนภาพ Infrastructure ขนาดเต็ม](docs/architecture/infrastructure.svg) เพื่อดูโครงสร้างคอนเทนเนอร์ทั้งหมดตั้งแต่ชุดเริ่มต้น (`--profile app`), overlay เสริม (`docker-compose.cdc.yml`, `docker-compose.kafka-cluster.yml`, `docker-compose.replica.yml`, `docker-compose.pitr.yml`, `docker-compose.backup.yml`, `docker-compose.analytics.yml`, `docker-compose.archive.yml`) ไปจนถึงชุด Observability (`--profile observability` + `docker-compose.monitoring.yml`) โดย Frontend RUM (Core Web Vitals, page views และ browser errors) ส่งผ่าน nginx `/telemetry/faro` เข้า Alloy `faro.receiver` → Loki → Grafana และชุด ClickHouse OLAP (`docker-compose.analytics.yml`) อ่าน event จาก Kafka โดยตรงเข้า Grafana โดยไม่เพิ่มเครื่องมือซ้ำซ้อน

[![แผนภาพโครงสร้าง Infrastructure ของ Docker Compose ครอบคลุมบริการหลัก CDC Kafka cluster PostgreSQL replica PITR backup และ Observability](docs/architecture/infrastructure.svg)](docs/architecture/infrastructure.svg)

<a id="database-er-diagram"></a>

### แผนภาพความสัมพันธ์ของฐานข้อมูล

[เปิดแผนภาพ PostgreSQL ขนาดเต็ม](docs/architecture/postgresql-erd.svg) เพื่อตรวจสอบ **38 ตารางและ 38 Foreign Keys ครบทุก migration ตั้งแต่ Flyway V1–V33 และฐานข้อมูลของ notification-service (V1)** โดยระบุรายละเอียดการเข้ารหัส PII แบบระบุ key ID ใน V24 (`[E]`), การแบ่ง partition รายเดือนของ `ledger.ledger_entries` และ `audit.audit_logs` ใน V25 (`[P]` พร้อม composite PK `(id, created_at)`), CDC publication `wallet_outbox` บน `shared.outbox_events` ใน V26, คอลัมน์ `session_started_at` บน `identity.refresh_tokens` ใน V27 และแยกขอบเขต [ฐานข้อมูลการแจ้งเตือน](notification-service/src/main/resources/db/migration/V1__inbox_and_mailbox.sql) (`notification.notifications`, `notification.mock_emails`, `notification.processed_events`) อย่างชัดเจน

[![ความสัมพันธ์ของผู้ใช้ กระเป๋าเงิน รายการโอน การคืนเงิน บัญชี ฐานข้อมูลแจ้งเตือน และ Spring Batch ใน PostgreSQL](docs/architecture/postgresql-erd.svg)](docs/architecture/postgresql-erd.svg)

อ่านลูกศรแต่ละอันจากพ่อแม่ที่อ้างอิงไปยังลูก ชื่อป้ายบอก foreign key ของลูก `0..1` หมายความว่าพ่อแม่สามารถมีลูกที่ตรงกันมากที่สุดหนึ่งตัว ในขณะที่ `0..*` อนุญาตให้มีหลายตัว `?` ที่ท้ายสุดหมายความว่าลูกสามารถละเว้นการอ้างอิงนั้นได้ แผนภาพเน้นที่คีย์ เปิด SVG โดยตรงและเลื่อนเมาส์เหนือตารางเพื่อดูรายการคอลัมน์ที่สมบูรณ์

ตั้งแต่วินาที `V20` ระบบหลังบ้านจึงจัดกลุ่มตารางเป็นฐานข้อมูลย่อย เช่น `identity.users` และ `ledger.wallets` ส่วนข้อมูลเมตาของ Flyway และ Spring Batch ยังคงอยู่ใน `public` บริการแจ้งเตือนมีฐานข้อมูลของตัวเอง V23 ยังคงตารางแจ้งเตือนแบบเดิมไว้หากมีแถวข้อมูลหรือเคยใช้ฐานข้อมูลนั้น ดูที่ [ฐานข้อมูลแยกสำหรับบริการแจ้งเตือน](docs/th/concepts/database-per-service.md)

| ปฏิบัติตามความสัมพันธ์นี้ | สิ่งที่ PostgreSQL บังคับใช้ |
| --- | --- |
| `users → wallets` | กระเป๋าเงินแต่ละใบสังกัดผู้ใช้หนึ่งคน ข้อจำกัดเฉพาะ (unique constraint) บน `wallets.user_id` จำกัดให้ผู้ใช้หนึ่งคนมีกระเป๋าเงินหนึ่งใบ |
| `wallets → transfers` | ทั้ง `from_wallet_id` และ `to_wallet_id` อ้างอิงกระเป๋าเงิน ลูกศรสองลูกแยกแยะผู้ส่งและผู้รับ |
| `transfers → transfer_reversals` | การโอนสามารถมีการย้อนกลับได้มากที่สุดหนึ่งครั้ง FK แยกต่างหากระบุผู้ดูแลที่ออกคำสั่ง |
| `wallets → ledger_entries` | รายการทุกรายการมีกระเป๋าเงินเจ้าของ รายการคู่สัญญาเป็นตัวเลือก การประยุกต์ใช้ตีความ `reference_type` และ `reference_id` เพื่อหาธุรกรรมต้นทาง |
| `topups → card_topup_intents → webhook_deliveries` | ความตั้งใจอาจมีอยู่ก่อนการเติมเงินสำเร็จ การส่ง webhook แต่ละครั้งต้องอ้างอิงความตั้งใจ |
| `batch_job_instance → batch_job_execution → batch_step_execution` | การทำงานของ Job และ Step มีตารางบริบทแยกกัน การประยุกต์ใช้บันทึก `monthly_statements.job_execution_id` โดยไม่มี FK ในฐานข้อมูล |

**ที่เก็บเหตุการณ์** ผู้เผยแพร่ส่ง Event ID จากกล่องออกผ่าน Kafka Consumer ทำซ้ำข้อมูลด้วยคีย์หลักประกอบ `processed_events(consumer_group, event_id)` PostgreSQL ไม่ต้องการแถว `outbox_events` ที่ตรงกัน ดังนั้นแผนภาพจึงแสดงตารางเหล่านี้แยกกัน

<a id="angular-project-structure"></a>

### โครงสร้างโครงการ Angular

![โครงสร้าง Angular ตั้งแต่หน้าจอถึง HTTP adapter](docs/architecture/angular.svg)

เริ่มต้นที่ [app.config.ts](frontend/src/app/app.config.ts) สำหรับผู้ให้บริการระดับสากล และ [app.routes.ts](frontend/src/app/app.routes.ts) สำหรับนำทาง [route admin](frontend/src/app/admin.routes.ts) โหลด [providers admin](frontend/src/app/injection.admin.ts) พร้อม backoffice ผู้ให้บริการโดเมนอื่นๆ อยู่ที่ [injection.ts](frontend/src/app/injection.ts)

| ความรับผิดชอบ | สถานที่ที่ต้องค้นหา | ตัวอย่าง |
| --- | --- | --- |
| สถานะหน้าจอ | [transfer](frontend/src/app/features/transfer) | ภาชนะเก็บค่าอินพุตแบบฟอร์ม คีย์การลองใหม่ และธงผลลัพธ์ไม่แน่นอนใน Signals ลูกหลานใน `ui/` รับค่าและปล่อยการกระทำ |
| กฎหน้าจอ | [transfer/domain](frontend/src/app/features/transfer/domain) | ฟังก์ชันบริสุทธิ์จัดการการตัดสินใจเฉพาะหน้าจอ [domain](frontend/src/app/domain) ระดับบนสุดเก็บประเภทธุรกิจและสัญญาที่นำกลับมาใช้ใหม่ |
| สถานะร่วม | [สถานะกระเป๋าเงิน](frontend/src/app/core/state/wallet) และ [การเข้าถึงข้อมูลประวัติ](frontend/src/app/features/history/data-access) | NgRx effects จัดการการโหลด Reducer ประวัติใช้ NgRx Entity จัดการบันทึก การส่งธุรกรรมผ่าน facade โดยตรง |
| การขนส่ง | [core/api](frontend/src/app/core/api) และ [interceptors](frontend/src/app/core/interceptors) | บริการ HTTP ทำงานกับ DTOs การประยุกต์ใช้ลงทะเบียนตัวกลางจัดการข้อผิดพลาด การพิสูจน์ตัวตน และความยืดหยุ่น |
| การแมป | [data/repositories](frontend/src/app/data/repositories) | การนำไปใช้ของ Repository แปลง DTO เป็น entity และเปิดเผยความล้มเหลวผ่าน `Either` |

[กฎ ESLint boundaries](frontend/eslint/architecture-boundaries.js) ตรวจสอบการนำเข้า ให้รักษาโค้ดฟีเจอร์ให้แยกจากฟีเจอร์อื่นและเก็บการนำเข้า Angular ไว้ภายนอกโดเมน สำหรับข้อยกเว้น auth ให้ดูที่ [คู่มือสถาปัตยกรรม frontend](docs/frontend-architecture.md) เพื่อทดสอบผู้ให้บริการและตัวอย่างที่ใช้งานได้

<a id="spring-boot-modular-monolith"></a>

### การแบ่งโมดูลใน Spring Boot

![ลำดับการพึ่งพากันของโมดูลใน Spring Boot และขอบเขต API](docs/architecture/spring-boot.svg)

| แพ็กเกจ | ความรับผิดชอบ | ตัวอย่างแหล่งที่มา |
| --- | --- | --- |
| `adapter.in.web` | ตรวจสอบคำขอ HTTP และส่งตัวระบุที่ผ่านการตรวจสอบแล้วไปยัง use case | [TransferController](backend/src/main/java/com/example/wallet/transfer/adapter/in/web/TransferController.java) |
| `application.usecase` | ประสานกฎทางธุรกิจและขอบเขตธุรกรรม ตัวควบคุมเรียกใช้ use case จริงโดยตรง | [TransferUseCase](backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferUseCase.java) |
| `domain` | แสดงข้อมูลธุรกิจและข้อผิดพลาดใน Java ธรรมดา | [Models](backend/src/main/java/com/example/wallet/transfer/domain/model) และ [exceptions](backend/src/main/java/com/example/wallet/transfer/domain/exception) |
| `application.port.out` | กำหนดการดำเนินการที่แอปพลิเคชันต้องการจากโครงสร้างพื้นฐาน | [WalletRepository](backend/src/main/java/com/example/wallet/ledger/application/port/out/WalletRepository.java) |
| `adapter.out.persistence` | นำเข้าพอร์ตโดยใช้ SQL ที่เขียนด้วยตนเองและ Spring `JdbcClient` | [JdbcWalletRepository](backend/src/main/java/com/example/wallet/ledger/adapter/out/persistence/JdbcWalletRepository.java) |
| `adapter.out.messaging` | เผยแพร่เหตุการณ์ outbox ที่ถูก commit และทำความสะอาดแถวที่เผยแพร่ | [OutboxEventPublisher](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) |
| `adapter.in.kafka` | ประมวลผลสรุปรายวันและคำเตือนความเสี่ยงในกลุ่ม Consumer แยกกัน | [RiskAlertConsumer](backend/src/main/java/com/example/wallet/risk/adapter/in/kafka/RiskAlertConsumer.java) |
| `adapter.in.scheduling` และ `adapter.in.batch` | ทำงานเป็นระยะและสร้างรายงานรายเดือน | [งานที่กำหนดเวลา](backend/src/main/java/com/example/wallet/scheduling/adapter/in/scheduling) และ [MonthlyStatementJobConfig](backend/src/main/java/com/example/wallet/reporting/adapter/in/batch/MonthlyStatementJobConfig.java) |

[ArchitectureTest](backend/src/test/java/com/example/wallet/ArchitectureTest.java) ตรวจสอบว่าโดเมนยังคงแยกจาก Spring และชั้นนอกอยู่ แอปพลิเคชันหลีกเลี่ยงการพึ่งพา adapter และการกำหนดค่า และข้อยกเว้นโดเมนเป็น unchecked [Flyway migrations](backend/src/main/resources/db/migration) บันทึกการวิวัฒนาการของ schema รวมถึง audit hash chain ใน V16, outbox trace context ใน V17 และ batch metadata และรายงานรายเดือนใน V18

<a id="clean-architecture-across-a-transfer"></a>

### เส้นทางการโอนเงินตามแนวทาง Clean Architecture

![เส้นทางการโอนจาก Angular ผ่าน REST ไปยัง Spring Boot และฐานข้อมูล](docs/architecture/clean-architecture.svg)

ลูกศรแสดง **การเรียกใช้ runtime** เพื่อเห็น **การพึ่งพาแหล่งที่มา** ให้เริ่มที่สัญญาของ repository แต่ละ use case รู้การดำเนินการที่ต้องการ การนำไปใช้นำเข้าสัญญา ดังนั้น use case จึงสามารถทำงานได้โดยไม่ต้องรู้ว่า HTTP หรือ SQL ทำงานอย่างไร

1. [TransferComponent](frontend/src/app/features/transfer/transfer.component.ts) ส่งผู้รับ จำนวน หมายเหตุ และ retry key ไปยัง [TransferFacade](frontend/src/app/features/transfer/data-access/transfer.facade.ts) Facade เรียกใช้ [SendTransferUseCase](frontend/src/app/domain/usecases/transfer/send-transfer.use-case.ts)
2. Angular แก้ไข [TransferRepository](frontend/src/app/domain/repositories/transfer.repository.ts) แบบนามธรรมเป็น [TransferRepositoryImpl](frontend/src/app/data/repositories/transfer.repository.impl.ts) เรียกใช้ [WalletApiService](frontend/src/app/core/api/wallet-api.service.ts) ในทางกลับกัน [mapper](frontend/src/app/data/repositories/transfer.repository.mapper.ts) แปลง response และ `foldOrThrow()` เปิดเผยความล้มเหลวไปยัง component
3. Spring รับ `POST /api/v1/transfers` ตัวควบคุมรับผู้ส่งจาก principal ที่ผ่านการตรวจสอบแล้ว use case ล็อกกระเป๋าเงินทั้งสองในลำดับ UUID ที่เพิ่มขึ้นก่อนตรวจสอบกระเป๋าเงินผู้ส่งและ idempotency key
4. สำหรับการโอนใหม่ use case ตรวจสอบสถานะ เงินสด งบรายวัน และนโยบาย OTP ที่ใช้ได้ เขียนทั้งยอดคงเหลือ การโอน รายการใน ledger สองรายการ ข้อมูล audit และเหตุการณ์ outbox ในธุรกรรมเดียวกัน ผู้เผยแพร่สามารถเห็นเหตุการณ์ได้ก็ต่อหลังจาก commit

**ตัวอย่าง — หมดเวลาหลังจาก commit** Alice เริ่มต้นด้วย 1,000.00 THB และ Bob ด้วย 200.00 THB Alice ส่ง 125.00 THB ฐานข้อมูล commit แล้ว แต่เบราว์เซอร์สูญเสีย response

| คำขอถัดไป | Alice (THB) | Bob (THB) | ผลลัพธ์ |
| --- | ---: | ---: | --- |
| การโอนเดิม commit แล้ว | 875.00 | 325.00 | การโอนครั้งเดียวพร้อม debit และ credit ที่ตรงกัน |
| Retry ด้วย key เดิมและ payload ที่ normalize แล้ว | 875.00 | 325.00 | การโอนเดิมถูกส่งกลับโดยไม่ใช้ OTP อีกครั้ง |
| Retry ด้วย key เดิมและ 150.00 THB | 875.00 | 325.00 | `409 Conflict` เนื่องจาก hash ของคำขอเปลี่ยน |

Key ใหม่แทนการชำระเงินใหม่ เก็บ key ไว้ขณะที่ผลลัพธ์ยังไม่ชัดเจน Email code ที่ผิดเป็นกรณีแยกต่างหาก [TransferOtpService](backend/src/main/java/com/example/wallet/transfer/application/usecase/TransferOtpService.java) บันทึกการพยายามที่ล้มเหลวก่อนเงินเคลื่อนที่ และ `TransferUseCase` อนุญาตให้การพยายามนั้น commit บน `TransferOtpException` ดู [การทดสอบการโอน](backend/src/test/java/com/example/wallet/TransferIntegrationTest.java) และ [การทดสอบ OTP](backend/src/test/java/com/example/wallet/TransferOtpIntegrationTest.java)

<a id="runtime-dependencies"></a>

### บริการที่ต้องใช้ขณะรัน

```mermaid
flowchart LR
    subgraph Client
        UI["Angular 22 SPA<br/>(Signals, Tailwind)"]
    end
    subgraph Backend["เบื้องหลัง Spring Boot 4 (โมดูลาร์โมโนลิธ)"]
        direction TB
        WEB["adapter.in.web<br/>REST controllers"]
        KIN["adapter.in.kafka<br/>consumers"]
        SCH["adapter.in.scheduling<br/>jobs"]
        UC["application.usecase<br/>(@Transactional)"]
        PORT["application.port.out<br/>interfaces"]
        DOM["domain<br/>(plain Java)"]
        JDBC["adapter.out.persistence<br/>JdbcClient + SQL"]
        PUB["adapter.out.messaging<br/>OutboxEventPublisher"]
        WEB --> UC
        KIN --> UC
        SCH --> UC
        UC --> PORT
        UC --> DOM
        JDBC -. implements .-> PORT
    end
    PG[("PostgreSQL 18<br/>wallets, ledger_entries,<br/>outbox_events, ...")]
    K[["Kafka (KRaft)<br/>wallet.transfer.completed<br/>wallet.transfer.reversed<br/>wallet.notification.requested<br/>wallet.email.requested<br/>+ .DLT"]]
    NOTIF["Notification service<br/>inbox, SSE, mock mailbox"]
    R[("Redis<br/>rate-limit buckets")]
    PROM["Prometheus + Grafana<br/>alerts.yml"]
    UI -- "JWT / REST" --> WEB
    UI -- "JWT / REST / SSE" --> NOTIF
    K --> NOTIF
    NOTIF -- "own schema" --> PG
    JDBC --> PG
    PUB -- "poll SKIP LOCKED" --> PG
    PUB -- "publish, then mark published_at" --> K
    K --> KIN
    WEB -. optional .-> R
    PROM -- "/actuator/prometheus" --> Backend
```

Publisher ล้มหลัง Kafka acknowledge ข้อความแต่ก่อน PostgreSQL บันทึกการเผยแพร่สามารถทำให้เกิดการส่งซ้ำ แต่ละ consumer group บันทึก event ID ดังนั้นการ replay event จึงไม่ทำซ้ำงานฐานข้อมูล

<a id="notification-service"></a>

### บริการแจ้งเตือน

[notification-service/](notification-service) คือ module `notification` ของ backend เป็นส่วนเดียวที่ถูกดึงออกมาเป็นบริการ เพราะเงินไม่ขึ้นอยู่กับมัน: การโอน commit ไม่ว่าผู้รับจะได้รับการแจ้งเตือนหรือไม่

| คำถาม | คำตอบ |
| --- | --- |
| Backend เข้าถึงมันได้อย่างไร? | ผ่าน events เท่านั้น [OutboxNotificationRequests](backend/src/main/java/com/example/wallet/notification/adapter/out/messaging/OutboxNotificationRequests.java) เขียนคำขอลงใน outbox ใน transaction ของ caller และส่งทันทีหลัง commit บริการถาม backend ผ่าน HTTP เฉพาะสำหรับ public keys ของ access tokens |
| ถ้ามันหยุดทำงาน? | การโอนยังคงดำเนินไป Events รอใน Kafka และจัดการเมื่อกลับมา Emailed codes รอเช่นกัน ดังนั้นการโอนใหม่ที่ต้องการหนึ่งจึงไม่สามารถยืนยันได้ระหว่างทาง |
| ถ้า event ถึงสองครั้ง? | [NotificationConsumers](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) บันทึก ID เหตุการณ์แต่ละรายการในธุรกรรมของผลลัพธ์และข้ามรายการที่สอง |
| ใครเป็นเจ้าของข้อมูล? | บริการนั้น มีเซิร์ฟเวอร์ PostgreSQL ของตัวเอง (`notification-postgres`) พร้อมประวัติ Flyway ของตัวเอง ทั้งสองฝ่ายไม่สามารถอ่านตารางของอีกฝ่ายได้ |
| ใครสามารถอ่านรหัสที่ส่งทางอีเมลได้ระหว่างทาง? | เฉพาะบริการเท่านั้น: เบ้าหลังเข้ารหัสอีเมลด้วย `MESSAGE_ENCRYPTION_KEY` ก่อนที่พวกมันจะไปถึง outbox และ Kafka กล่องจดหมายจำลองเก็บพวกมันไว้แบบอ่านได้ |
| หลายตัวสามารถทำงานพร้อมกันได้หรือไม่? | ใช่ `NOTIFICATION_REPLICAS` ควบคุมจำนวนอินสแตนซ์ การแบ่งส่วนสามส่วนอนุญาตให้มี Consumer ที่ใช้งานได้สูงสุดสามตัวต่อหัวข้อในกลุ่ม Redis Pub/Sub ส่งการอัปเดตระหว่างอินสแตนซ์ เวลาหมดอายุของเซสชัน Kafka ที่กำหนดคือ 15 วินาที การมอบหมายและการจัดส่งจริงอาจใช้เวลานานกว่า |
| มันรู้ผู้ใช้ได้อย่างไร? | มันตรวจสอบโทเค็นการเข้าถึงเองด้วยคีย์สาธารณะที่กระเป๋าดิจิทัลเผยแพร่ที่ `/.well-known/jwks.json` มันไม่สามารถลงนามโทเค็นได้ มันเก็บคีย์ที่ทราบล่าสุดไว้ขณะที่กระเป๋าดิจิทัลหยุดทำงานและดึงคีย์ใหม่เมื่อโทเค็นระบุคีย์ที่ไม่รู้จัก |
| เบราว์เซอร์หาได้อย่างไร? | มันไม่ทำ Nginx (หรือพร็อกซีสำหรับพัฒนา) ส่ง `/api/v1/notifications` และ `/api/v1/mailbox` ไปที่นั่น |
| อะไรทำให้ทั้งสองฝ่ายเป็นปัจจุบัน? | JSON schemas ใน [docs/events](docs/events) ที่ทดสอบโดยผู้ส่งและผู้รับ และ [docs/openapi-notification.json](docs/openapi-notification.json) สำหรับส่วนหน้า |

**ค่าใช้จ่าย** อีเมลมาถึงทันทีหลังจากคำขอแทนที่จะมาพร้อมกับคำขอ ดังนั้นส่วนหน้าจึงถามจนกว่าพวกมันจะอยู่ที่นั่น ([wait-for-email.ts](frontend/src/app/shared/mock-email/wait-for-email.ts)) มีคลาสขนาดเล็กบางคลาสที่มีอยู่สองครั้ง (request id, การตรวจสอบโทเค็น, รูปแบบข้อผิดพลาด) มีฐานข้อมูลสำรองเพื่อสำรองข้อมูล ชุดจำกัดอัตราที่สอง และคีย์ที่ทั้งสองฝ่ายต้องแบ่งปัน สำเนาสำรองของฐานข้อมูลทั้งสองไม่ได้มาจากเวลาเดียวกัน ดังนั้นหลังจากกู้คืน กล่องจดหมายอาจขาดข้อความหรือซ้ำบางส่วน; เงินอยู่ในฐานข้อมูลของกระเป๋าดิจิทัลเท่านั้น

<a id="transfer-one-transaction-then-asynchronous-side-effects"></a>

### การโอนเงินในธุรกรรมเดียวและงานที่ทำต่อภายหลัง

[![ลำดับการโอน การออกใบเสร็จ และการส่งเหตุการณ์ผ่าน Kafka](docs/architecture/transfer-sequence.svg)](docs/architecture/transfer-sequence.svg)

[เปิดแผนภาพลำดับขนาดเต็ม](docs/architecture/transfer-sequence.svg) แลน Angular สองแลนแทนผู้ใช้ที่แตกต่างกัน ผู้รับฟังการแจ้งเตือนทำงานในบริการแจ้งเตือน ส่วนที่เหลือของ Spring Boot ทำงานในเบ้าหลัง แผนภาพแสดงลำดับการจัดส่งที่เป็นไปได้หนึ่งลำดับหลังจาก commit

1. **ยืนยันการชำระเงิน** [TransferComponent](frontend/src/app/features/transfer/transfer.component.ts) ขอวิธีการตรวจสอบที่ `POST /api/v1/transfers/otp` มันส่งการชำระเงินที่ยืนยันไปยัง `POST /api/v1/transfers` พร้อมโทเค็น bearer, `Idempotency-Key` และข้อมูลการตรวจสอบใดๆ ที่จำเป็น
2. **ส่งใบเสร็จของผู้ส่ง** เมื่อ PostgreSQL commit การโอนและแถว outbox แล้ว API สามารถส่งคืน `201 Created` Angular นำทางไปยัง `/transfer/receipt/:id` โดยใช้ ID การโอนที่ส่งคืน ผู้ส่งไม่ต้องรอ Kafka หรือเบราว์เซอร์ของผู้รับ
3. **การส่งและรับเหตุการณ์** [ผู้เผยแพร่กล่องออก](backend/src/main/java/com/example/wallet/shared/adapter/out/messaging/OutboxEventPublisher.java) รอ broker ตอบรับก่อนทำเครื่องหมายว่าส่งแล้ว ส่วน [listener การแจ้งเตือน](notification-service/src/main/java/com/example/notification/adapter/in/kafka/NotificationConsumers.java) ตรวจ ID ของเหตุการณ์สำหรับ consumer group ของตัวเอง ข้ามเหตุการณ์ซ้ำ และเพิ่มข้อความแจ้งเตือนให้ผู้รับ หากมีข้อความใหม่ ระบบจะส่งผ่าน SSE หลังจาก transaction บันทึกข้อความสำเร็จแล้ว
4. **แจ้งเตือนผู้รับ** [NotificationStreamService](frontend/src/app/core/notifications/notification-stream.service.ts) รับฟัง `transfer-received` บนการเชื่อมต่อ `GET /api/v1/notifications/stream` ที่ผ่านการยืนยันตัวตนแล้ว [app shell](frontend/src/app/layout/app-shell.component.ts) แสดงข้อความแจ้งเตือนแบบป๊อปอัป [bell](frontend/src/app/shared/notifications/notification-bell.component.ts) ทำการรีเฟรช และ [dashboard](frontend/src/app/features/dashboard/dashboard.component.ts) ที่เปิดอยู่จะโหลดข้อมูลกระเป๋าเงินใหม่ หากผู้รับออฟไลน์ การแจ้งเตือนที่บันทึกไว้จะพร้อมใช้งานในกล่องจดหมายหลังจากธุรกรรมรับฟังเสร็จสิ้น

<details>
<summary>การส่งเหตุการณ์แบบเริ่มต้น การล็อกด้วย SQL และ Kafka Consumer</summary>

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant T as TransferController
    participant U as TransferUseCase
    participant DB as Wallet PostgreSQL
    participant P as OutboxEventPublisher
    participant K as Kafka
    participant N as Notification service
    participant I as Notification PostgreSQL
    participant R as Summary and risk groups

    C->>T: POST /api/v1/transfers (Idempotency-Key)
    T->>U: execute(sender from JWT, recipient, amount)
    rect rgb(235, 245, 255)
    note over U,DB: single DB transaction
    U->>DB: SELECT ... WHERE id IN (a, b) ORDER BY id FOR NO KEY UPDATE
    U->>DB: idempotency check (from_wallet_id, key, request_hash)
    U->>DB: status, balance, daily limit, transfer OTP checks
    U->>DB: UPDATE wallets x2, INSERT transfers
    U->>DB: INSERT ledger_entries (TRANSFER_OUT debit + TRANSFER_IN credit)
    U->>DB: INSERT audit_logs, INSERT outbox_events
    end
    U-->>C: 201 Created (replay: same body, no new rows)
    loop Poll unpublished events
        P->>DB: SELECT unpublished FOR UPDATE SKIP LOCKED
        P->>K: send (X-Event-Id header)
        P->>DB: UPDATE published_at after broker ack
    end
    K->>N: at-least-once delivery
    N->>I: Deduplicate and store inbox item in one transaction
    Note over N: Live delivery follows inbox commit
    K->>R: Independent delivery to each group
    R->>DB: Each group deduplicates and commits its own work
```

</details>

<a id="admin-reversal-compensate-never-rewrite"></a>

### การกลับรายการโดยผู้ดูแลและการรักษาประวัติเดิม

```mermaid
sequenceDiagram
    autonumber
    participant A as Admin
    participant R as ReverseTransferUseCase
    participant DB as PostgreSQL
    participant K as Kafka (via outbox)

    A->>R: POST /admin/transfers/{id}/reversal (Idempotency-Key, reason)
    rect rgb(255, 243, 235)
    note over R,DB: single DB transaction
    R->>DB: lock transfer + both wallets (ascending id)
    R->>DB: unique transfer_reversals row (409 if already reversed)
    R->>DB: REVERSAL_OUT debit on original recipient, REVERSAL_IN credit on original sender
    R->>DB: transfers.status = REVERSED, audit log, outbox wallet.transfer.reversed + wallet.notification.requested x2
    end
    R-->>A: 201 Created
    K-->>DB: DailySummaryConsumer subtracts the reversed amount (idempotent)
```

ทุก 15 นาที `LedgerReconciliationJob` จะตรวจสอบภาพรวมทั้งหมดในหนึ่ง `REPEATABLE READ` สแนปช็อต: ยอดเงินในกระเป๋าเงินแต่ละใบเท่ากับยอดสุทธิในบัญชีแยกประเภท ทุกการโอนและการย้อนกลับมีคู่การตัด/เครดิตที่สมดุลพอดี ทุกการเติมเงินมีเครดิตหนึ่งครั้ง และผลรวมของยอดเงินทั้งหมดเท่ากับผลรวมของการเติมเงินทั้งหมด

---

<a id="concurrency--money-correctness-guarantees"></a>

## การจัดการคำขอพร้อมกันและความถูกต้องของยอดเงิน
1. **สถาปัตยกรรมที่สะอาด**: `adapter -> application -> domain` บังคับใช้โดยอัตโนมัติด้วย `ArchitectureTest` (ArchUnit) `ModuleArchitectureTest` บังคับขอบเขตระหว่างโมดูล
2. **การล็อกกระเป๋าเงินแบบเรียงลำดับ**: ทุกการโอนจะล็อกกระเป๋าเงินทั้งสองในธุรกรรมฐานข้อมูลเดียวโดยใช้ลำดับ UUID แบบเพิ่มของ PostgreSQL (`WHERE id IN (:firstId, :secondId) ORDER BY id ASC FOR NO KEY UPDATE`)
3. **ความซ้ำซ้อนที่เข้มงวด**: `POST /api/v1/topups` และ `POST /api/v1/transfers` ต้องการหัวเรื่อง `Idempotency-Key` การเล่นซ้ำด้วยคีย์เดียวกันและโหลดข้อมูลที่ปรับให้เป็นมาตรฐานเดียวกันจะคืนค่าการตอบสนองเดิม; การใช้งานคีย์เดิมกับโหลดข้อมูลที่แตกต่างกันจะคืนค่า `409 Conflict` (`ProblemDetail`)
4. **กล่องออกแบบธุรกรรม (ไม่มีการเขียนคู่)**: การโอนไม่เคยเรียก `KafkaTemplate.send()` โดยตรง พวกเขาเขียน `outbox_events` ในธุรกรรมการชำระเงิน โดยปกติแอปพลิเคชันจะตั้งค่า `published_at` หลังจากการยืนยันจากตัวกลาง [เงื่อนไขการเผยแพร่เหตุการณ์จาก Outbox](docs/th/concepts/outbox-routing.md) ตั้งค่าบนการเพิ่มเพื่อให้ Debezium รับผิดชอบในการส่งข้อมูล
5. **การลดทอน Consumer แบบอย่างน้อยหนึ่งครั้งและ DLT**: Consumer Kafka ลดทอนด้วย `(consumer_group, event_id)` ใน `processed_events` ความล้มเหลวของตัวรับที่รับคืนได้จะได้รับสองครั้งด้วย `FixedBackOff` การกู้คืนจะส่งบันทึกไปยังหัวข้อต้นทางด้วย `.DLT` ที่เพิ่มเข้ามา ดู [การตรวจสอบและส่งข้อความจาก Dead Letter Topic ซ้ำ](docs/th/concepts/dead-letter-replay.md)
6. **การโอนแบบกำหนดเวลาทำงานครั้งเดียวต่อเหตุการณ์**: ตารางเวลาที่ต้องทำจะถูกล็อกด้วย `FOR UPDATE SKIP LOCKED` และดำเนินการผ่านเส้นทางโอนปกติด้วยคีย์ความซ้ำซ้อน `sched-<id>-<occurrence epoch>` ในธุรกรรมเดียวกันที่พัฒนา `next_run_at` ผู้ทำงานแบบขนานหรือการรับคืนหลังจากการล้มเหลวไม่สามารถตัดเงินสองครั้งได้
7. **Freeze Serializes with Money Movement**: การ admin freeze/unfreeze จะล็อกแถวของกระเป๋าเงิน ทำให้ไม่สามารถซ้อนทับกับการเติมเงินหรือโอนเงินที่กำลังดำเนินการอยู่
8. **Refresh Token Reuse Detection**: การนำ refresh token ที่หมุนเวียนไปแล้วมาแสดงจะเพิกถอนทุกเซสชันของผู้ใช้คนนั้น
   - token นั้นอยู่ใน `HttpOnly`, `Secure`, `SameSite=Strict` cookie สำหรับ `/api/v1/auth` เท่านั้น ทำให้สคริปต์หน้าเว็บไม่สามารถอ่านได้ `/refresh` และ `/logout` ยังต้องการค่าของ `XSRF-TOKEN` cookie ใน `X-XSRF-TOKEN` header ด้วย token เข้าถึง (15 นาที) จะอยู่ในหน่วยความจำของหน้าเว็บเท่านั้น; หลังจากโหลดหน้าใหม่ หน้าเว็บจะได้รับอันใหม่พร้อม cookie token ที่หมุนเวียนไปน้อยกว่า 10 วินาทีแล้วยังยอมรับได้ครั้งหนึ่ง เพราะการโหลดหน้าใหม่สามารถยกเลิกคำตอบได้; การนำกลับมาใช้ใหม่หลังจากนั้นจะสิ้นสุดทุกเซสชันของผู้ใช้
   - เซสชันจะสิ้นสุดหลังจาก 15 นาทีโดยไม่มีเมาส์ สัมผัส หรือคีย์บอร์ด (หน้าเว็บถามก่อนหนึ่งนาที) และ 12 ชั่วโมงหลังจากเข้าสู่ระบบ อย่างไรก็ตามมีการใช้งาน ทั้งหน้าเว็บและเซิร์ฟเวอร์ตรวจทั้งสองขีดจำกัด เซิร์ฟเวอร์มองไม่เห็นว่ามีคนอยู่หน้าจอหรือไม่ หน้าเว็บจึงแจ้งเวลาที่ไม่มีการใช้งานไปกับการต่ออายุทุกครั้ง (`X-Idle-Seconds`) และเซสชันที่เงียบไปเกิน 30 นาทีถือว่าจบ ไม่ว่าหน้าเว็บจะบอกอย่างไร
   - **บัญชี → อุปกรณ์ที่ลงชื่อเข้าใช้อยู่** แสดงเซสชันทั้งหมดและสั่งออกจากระบบได้ access token ระบุเซสชันของมัน (`sid`) backend จึงปฏิเสธได้ทันที ส่วน notification service ไม่ได้ถาม backend จึงยังรับ token นั้นจนหมดอายุ (ไม่เกิน 15 นาที)
9. **Daily Limit Under the Wallet Lock**: ผลรวมของการโอนเงินออกในวันนี้จะถูกตรวจสอบในขณะที่กระเป๋าเงินของผู้ส่งถูกล็อก ดังนั้นการโอนเงินพร้อมกันจึงไม่สามารถผ่านทั้งคู่ได้เมื่อเทียบกับงบประมาณที่เหลืออยู่ การโอนเงินกลับจะหยุดนับ
10. **การคืนเงินไม่เขียนทับประวัติ** เมื่อผู้ดูแลคืนเงิน ระบบเพิ่มรายการ `REVERSAL_OUT` และ `REVERSAL_IN` ลงใน ledger โดยล็อกตามลำดับ ID จากน้อยไปมากเหมือนตอนโอน การโอนหนึ่งรายการคืนเงินได้ครั้งเดียวและใช้ key เดิมซ้ำได้โดยไม่คืนเงินซ้ำ ทุก 15 นาที `LedgerReconciliationJob` จะตรวจว่ายอดแต่ละกระเป๋าตรงกับยอดสุทธิใน ledger และระบบยังรักษากฎบัญชีคู่ (`wallet_ledger_invariant_violations` และการแจ้งเตือน `LedgerInvariantViolation`)
11. **Paying by Alias Hides Emails**: การโอนเงินไปยังบัญชีธนาคารหรือ PromptPay ผ่านโทรศัพท์ (mock aliases ผู้ใช้เชื่อมโยงกับกระเป๋าเงินของตน) จะแสดงชื่อและหมายเลขที่ซ่อนไว้ให้ผู้ส่ง; ประวัติและการแจ้งเตือนจะไม่เปิดเผยอีเมลของอีกฝ่าย
12. **2FA Codes Are Single-Use**: TOTP secrets ถูกเก็บไว้แบบ AES-GCM เข้ารหัส; แต่ละช่วงเวลาและรหัสกู้คืนแต่ละรหัสจะยอมรับได้ครั้งเดียว รหัสสำหรับการโอนเงินที่ผู้ใช้เริ่มจะตรวจสอบภายในธุรกรรมการโอนเงิน หลังจากการตรวจสอบ replay idempotency
13. **แยกการตรวจความเสี่ยงออกจากขั้นตอนโอน** `RiskAlertConsumer` ตรวจการทุจริตและความถี่ของรายการเมื่อได้รับ `wallet.transfer.completed` โดยตรวจรายการซ้ำจาก event ID กฎนี้จึงไม่ทำให้การโอนรอหรือ rollback ช่วงเวลาที่ใช้คำนวณความถี่ยึดเวลาโอนเป็นหลัก ผลจึงเหมือนเดิมแม้ Consumer จะอ่านข้อมูลช้าหรือรับเหตุการณ์ซ้ำ
14. **ข้อมูลความลับอายุสั้นจะหมดอายุจากฐานข้อมูล**: งานทำความสะอาดรายคืนของโมดูลแต่ละตัว (`TransferOtpCleanupJob`, `MfaChallengeCleanupJob`, และ `MockEmailCleanupJob` ในบริการแจ้งเตือน) จะลบแถวของตัวเอง: OTP การโอน / ความท้าทาย MFA การเข้าสู่ระบบที่หมดอายุ (หลังจากช่วงเวลาพัก 24 ชั่วโมง) และอีเมลจำลองที่เก่ากว่า 30 วัน Kafka เก็บเหตุการณ์อีเมล ซึ่งอาจมีรหัสใช้ครั้งเดียว, ไว้หนึ่งวัน แถวถูกลบเป็นชุดด้วย `FOR UPDATE SKIP LOCKED`

---

<a id="rest--sse-api-summary"></a>

## สรุป API แบบ REST และ SSE

ข้อผิดพลาดทั้งหมดส่งกลับ RFC 9457 `ProblemDetail` (`application/problem+json`) พร้อม `code` และ `requestId`

<a id="error-handling--resilience"></a>

### การจัดการข้อผิดพลาดและการรับมือเมื่อบริการขัดข้อง
| สถานการณ์ | คำตอบจากฝั่งหลังบ้าน | พฤติกรรมของฝั่งหน้าบ้าน |
|---|---|---|
| กฎทางธุรกิจ (ยอดเงิน, ขีดจำกัด, แช่แข็ง, สถานะ) | รหัส 4xx พร้อม `code` ที่มีการบันทึกไว้ | ข้อความในแบบฟอร์ม (ข้อความจากแคตตาล็อกหรือเซิร์ฟเวอร์ `detail`) |
| การตรวจสอบความถูกต้อง | รหัส 400 `VALIDATION_ERROR` + `errors{field: message}`; เฉพาะข้อความ `InvalidInputException` ที่ชัดเจนจะถูกส่งกลับ | การตั้งชื่อข้อความในแบบฟอร์มให้ระบุฟิลด์ |
| เส้นทางไม่รู้จัก / วิธีไม่ถูกต้อง / ประเภทสื่อขาดหาย / พารามิเตอร์ขาดหาย | 404 / 405 (+ `Allow`) / 415 / 400 | — |
| จำกัดอัตรา, บัญชีถูกล็อก | 429 / 423 + `Retry-After` | แถวประกาศนับถอยหลัง / ข้อความจากแคตตาล็อก |
| ฐานข้อมูลล่มหรือพูลเต็ม | 503 `SERVICE_UNAVAILABLE` + `Retry-After: 5` | แจ้งเตือน; การเรียกใช้ที่เหมือนกันจะลองใหม่โดยอัตโนมัติเมื่อ `Retry-After` ≤ 5 วินาที |
| ล็อก / หมดเวลาคำสั่ง, ล็อกตาย | รหัส 503 `DATABASE_BUSY` + `Retry-After: 1` (ไม่มีอะไรเปลี่ยนแปลง) | ลองใหม่โดยอัตโนมัติ (การอ่านและการเขียน `Idempotency-Key`) |
| บั๊กที่ไม่คาดคิด | 500 `INTERNAL_ERROR`, ข้อความทั่วไป, **stack trace บันทึกด้วย `requestId`** | Toast แสดง `requestId` เพื่ออ้างอิง |
| ออฟไลน์ หมดเวลารอ หรือ gateway ขัดข้อง | — | แสดงแถบแจ้งเตือนออฟไลน์ ลองส่ง GET และ `Idempotency-Key` POST อีก 2 ครั้งโดยเพิ่มเวลารอ หากไม่รู้ผลการโอนหรือเติมเงิน ให้เลือก “Check status” เพื่อส่ง key **เดิม** ซ้ำโดยไม่ตัดเงินซ้ำ |
| Unhandled frontend error / stale lazy chunk หลัง deploy | — | `GlobalErrorHandler` toast; โหลดใหม่ครั้งเดียวสำหรับ chunk ที่หายไป |

ทุกโค้ดถูกจัดรายการครั้งเดียวใน `ApiErrorCode` (การทดสอบสแกนแหล่งที่มาดังนั้นรายการจึงไม่ลอย), เผยแพร่เป็น `ProblemDetail.code` enum ใน [docs/openapi.json](docs/openapi.json) และสร้างเป็น TypeScript union ที่ frontend message catalog ถูก type ต่อ

Backend ใช้ Redis นับโควตาคำขอร่วมกันและเก็บ cache รายงานรายเดือนได้ โดยเปิดใช้แต่ละฟีเจอร์แยกกัน ถังโควตาที่ไม่มีการใช้งานจะหมดอายุหลังสองนาที Backend รอคำสั่ง Redis ได้ 500 ms ตามค่าเริ่มต้น หากตัวจำกัดคำขอล้มเหลวสามครั้งติดกัน วงจรจะเปิด 30 วินาที ระหว่างนั้นแต่ละ instance จะนับโควตาแยกกัน การตรวจ readiness และ liveness ไม่รวม Redis ตรวจสถานะ Redis ได้ที่ `/actuator/health/dependencies` ดู [Redis guide](docs/th/concepts.md#redis-and-caching)

| เมธอดและเส้นทาง | สิทธิ์ | หมายเหตุ |
|---|---|---|
| `POST /api/v1/auth/register` | สาธารณะ | `201`, `409` — สร้างผู้ใช้ + `THB` wallet + audit log |
| `POST /api/v1/auth/login` | สาธารณะ | `200`, `401`, `423` — JWT ใน body + refresh token ใน `HttpOnly` cookie, หรือ `{ mfaRequired, challengeToken }` เมื่อ 2FA เปิด; 5 รหัสผ่านผิดล็อคบัญชี 15 นาที |
| `POST /api/v1/auth/login/mfa` | สาธารณะ | `200`, `401`, `423` — ขั้นตอนที่สอง: `{ challengeToken, code }` (TOTP หรือ recovery code; 5 ครั้ง, 5 นาที) |
| `POST /api/v1/auth/refresh` | สาธารณะ | `200`, `401`, `403` — หมุน refresh token cookie ด้วย `FOR UPDATE` lock; ต้องการ `X-XSRF-TOKEN`; ใช้ซ้ำเพิกถอนทุก session |
| `POST /api/v1/auth/passkey/options`, `POST /api/v1/auth/passkey` | สาธารณะ | `200`, `422` — เข้าสู่ระบบด้วย passkey: ขอ challenge แล้วส่งคำตอบที่อุปกรณ์เซ็น |
| `GET /api/v1/me/passkeys`, `POST …/options`, `POST …`, `DELETE …/{id}` | Bearer | passkey ของผู้ใช้ การเพิ่มต้องใช้รหัสผ่าน |
| `POST /api/v1/auth/password/forgot` | สาธารณะ | `202` ทุกกรณี — ส่งลิงก์ถ้าอีเมลนั้นมีบัญชี |
| `POST /api/v1/auth/password/reset` | สาธารณะ | `204`, `422` — ตั้งรหัสผ่านใหม่ด้วย token จากลิงก์ และออกจากระบบทุกอุปกรณ์ |
| `POST /api/v1/auth/email/verify` | สาธารณะ | `204`, `422` — ยืนยันอีเมลด้วย token จากลิงก์ |
| `POST /api/v1/me/email/verification` | Bearer | `202` — ส่งลิงก์ยืนยันอีกครั้ง ไม่เกินนาทีละหนึ่งครั้ง |
| `POST /api/v1/auth/logout` | สาธารณะ | `204`, `403` — เพิกถอน refresh token และเคลียร์ cookie ของมัน (idempotent); ต้องการ `X-XSRF-TOKEN` |
| `GET /api/v1/me/sessions` | Bearer | `200` — อุปกรณ์ที่ผู้ใช้ลงชื่อเข้าใช้อยู่ |
| `DELETE /api/v1/me/sessions/{id}` | Bearer | `204`, `404` — ออกจากระบบหนึ่งอุปกรณ์ |
| `DELETE /api/v1/me/sessions` | Bearer | `204` — ออกจากระบบทุกอุปกรณ์ยกเว้นเครื่องนี้ |
| `GET /api/v1/wallets/me` | Bearer | `200`, `401` — ยอดคงเหลือและสถานะของ wallet ผู้ใช้ที่ผ่านการยืนยันแล้ว |
| `GET /api/v1/wallets/me/daily-limit` | Bearer | `200` — limit, ใช้แล้วและที่เหลือวันนี้ (`Asia/Bangkok` วัน) |
| `POST /api/v1/me/password` | Bearer | `204`, `422` — เปลี่ยนรหัสผ่าน; เพิกถอนทุก refresh token |
| `GET/POST /api/v1/me/aliases` · `DELETE /{id}` | Bearer | `201`, `409`, `422` — ผูกเบอร์โทรศัพท์พร้อมเพย์หรือบัญชีธนาคารกับกระเป๋าเงินของตนเอง (ข้อมูลจำลอง สูงสุด 5 รายการ) |
| `GET /api/v1/me/2fa` · `POST /2fa/setup` · `/2fa/enable` · `/2fa/disable` | Bearer | ตั้งค่า TOTP (QR URI `otpauth://`), รหัสกู้คืน 10 รหัส, ปิดด้วยรหัสผ่าน + รหัส |
| `GET /api/v1/banks` | Bearer | `200` — ธนาคารไทยที่รองรับพร้อมความยาวหมายเลขบัญชี |
| `POST /api/v1/recipients/lookup` | Bearer | `200`, `404`, `422` — ชื่อเจ้าของโทรศัพท์/บัญชีที่ซ่อนตัวอักษรบางส่วน |
| `GET/POST /api/v1/recipients/saved` · `DELETE /{id}` | Bearer | ผู้รับที่บันทึกไว้ (สูงสุด 50; บันทึกซ้ำจะเปลี่ยนชื่อ) |
| `POST /api/v1/topups` | Bearer + `Idempotency-Key` | `201`, `400`, `409`, `422` — การเติมเงินจำลอง THB |
| `POST /api/v1/transfers/otp` | Bearer | ขอวิธีการตรวจสอบสำหรับผู้รับและจำนวนเงินก่อนส่งการโอนเงิน |
| `POST /api/v1/transfers` | Bearer + `Idempotency-Key` | `201`, `403`, `404`, `409`, `422` — `recipient: { type: BANK_ACCOUNT\|PROMPTPAY_PHONE, bankCode, value }` (หรือรูปแบบเดิม `recipientEmail`) เมื่อเกินวงเงินรายวันจะได้ `422 DAILY_LIMIT_EXCEEDED` ให้ส่ง `otp` และหากใช้ email ให้ส่ง `otpChallengeId` |
| `GET /api/v1/transactions` | Bearer | `200` — `?from=&to=&type=&page=0&size=20` |
| `GET /api/v1/transactions/export.csv` | Bearer | `200 text/csv` — ตัวกรองเดียวกันทุกหน้า (สูงสุด 50,000 แถว), ปลอดภัยสำหรับ Excel |
| `GET /api/v1/transactions/statement.pdf` | Bearer | `200 application/pdf` — ใบแจ้งยอดรายเดือน PDF (`?month=YYYY-MM`, PDF 1.4 แบบ Java ล้วน) |
| `GET/DELETE /api/v1/cards` · `POST /api/v1/topups/card/intents` · `/3ds/verify` | Bearer (`USER`) | การเติมเงินด้วยบัตรเครดิต 3DS พร้อมบัตรที่บันทึกไว้ + OTP อีเมลจำลอง + การชำระผ่าน HMAC webhook |
| `POST /api/v1/webhooks/payment-gateway` | HMAC-SHA256 | การเรียกคืนเกตเวย์ชำระเงินที่ลงลายมือชื่อ (`X-Webhook-Timestamp`, `X-Webhook-Signature`) |
| `POST /api/v1/scheduled-transfers` | Bearer | `201`, `400`, `404`, `422` — `ONCE`/`DAILY`/`WEEKLY`/`MONTHLY` จาก `startAt` |
| `GET /api/v1/scheduled-transfers` | Bearer | `200` — ตารางเวลาของฉัน |
| `POST /api/v1/scheduled-transfers/{id}/pause` · `/resume` · `DELETE /{id}` | Bearer | `200`, `404`, `422` — การเปลี่ยนแปลงสถานะที่ idempotent |
| `GET /api/v1/admin/wallets` | `ADMIN` | `200`, `403` — `?email=&status=&page=&size=` |
| `PATCH /api/v1/admin/wallets/{id}/status` | `ADMIN` | `200`, `400`, `403`, `404` — `{ "status": "FROZEN", "reason": "..." }` |
| `GET /api/v1/admin/audit-logs` | `ADMIN` | `200`, `403` — `?action=&entityId=&from=&to=&page=&size=` |
| `GET /api/v1/admin/audit-archives` | `ADMIN` | `200` — เดือนที่ย้ายไป object storage แล้ว |
| `GET /api/v1/admin/audit-archives/{month}` | `ADMIN` | `200`, `404`, `503` — ตรวจและอ่านหนึ่งเดือน, `?entityId=&limit=` |
| `PUT /api/v1/admin/wallets/{id}/daily-limit` | `ADMIN` | `200` — `{ "dailyLimit": 20000.00 \| null, "reason": "..." }` |
| `POST /api/v1/admin/transfers/{id}/reversal` | `ADMIN` + `Idempotency-Key` | `201`, `409`, `422` — รายการบัญชีชดเชย; ครั้งเดียวต่อการโอน |
| `POST /api/v1/admin/reconciliation` | `ADMIN` | `200` — ยอดเงินในกระเป๋าดิจิทัลเทียบกับบัญชีคู่และกฎ invariants (`invariants[]`, `totalWalletBalance`, `totalTopups`) |
| `GET /api/v1/admin/transactions` | `ADMIN` | `200` — ตัวติดตามธุรกรรมของลูกค้าทั้งระบบ (`?email=&type=&page=&size=`) |
| `GET /api/v1/admin/webhooks` · `POST /{id}/retry` | `ADMIN` | `200` — ตรวจสอบการส่ง webhook การชำระเงินและเล่นซ้ำแบบ idempotent |
| `GET /api/v1/admin/risk-alerts` · `POST /{id}/dismiss` · `/{id}/freeze` | `ADMIN` | `200` — ตรวจสอบการแจ้งเตือนเรื่องความผิดปกติ/ความเร็วและปฏิเสธหรือแช่แข็งกระเป๋าดิจิทัลที่ถูกทำเครื่องหมาย |
| `GET /api/v1/summaries/daily` | Bearer | `200` — `?days=7` ยอดรวมการโอนเงินเข้า/ออกรายวัน (รองรับโดย Kafka) |
| `GET /api/v1/notifications/stream` | Bearer | `text/event-stream` — การแจ้งเตือน SSE แบบเรียลไทม์ `transfer-received` |
| `GET /api/v1/notifications` · `/unread-count` · `POST /{id}/read` · `/read-all` | Bearer | กล่องจดหมายถาวร (เงินที่ได้รับ, การย้อนกลับ) |
| `GET /api/v1/mailbox` | Bearer | อีเมลจำลอง เรียงตามใหม่ล่าสุด บริการแจ้งเตือนนี้และจุดปลายทางการแจ้งเตือนถูกให้บริการโดยบริการแจ้งเตือน |

[งบประมาณรายนาทีตามค่าเริ่มต้น](backend/src/main/resources/application.yml#L169-L174) อนุญาตให้เข้าสู่ระบบ 10 ครั้ง, ลงทะเบียน หรือเข้าสู่ระบบด้วย 2FA ต่อ IP และ 60 คำขอรีเฟรชหรือออกจากระบบต่อ IP ธุรกรรม, การเติมเงิน และการค้นหาผู้รับแต่ละรายการอนุญาตให้ทำ 30 ครั้งต่อผู้ใช้ การเปลี่ยนรหัสผ่านและ 2FA อนุญาตให้ทำ 10 ครั้งต่อผู้ใช้ ด้วย `RATE_LIMIT_STORE=redis` อินสแตนซ์หลังบ้านแบ่งปัน bucket และ [การจำกัดคำขอเฉพาะอินสแตนซ์เมื่อ Redis ล่ม](docs/th/concepts/rate-limit-fallback.md) ระหว่างการหยุดชะงัก คำขอเกินงบประมาณจะได้รับ `429 RATE_LIMITED` พร้อม `Retry-After`

Swagger UI (`dev` profile เท่านั้น): `http://localhost:8080/swagger-ui.html`

ตัวชี้วัด Prometheus: `GET /actuator/prometheus` (ไม่มีการตรวจสอบ — รักษาพอร์ตหลังบ้านให้ปลอดภัย) มาตรวัดที่กำหนดเอง: `wallet_transfers_completed_total`, `wallet_topups_completed_total`, `wallet_outbox_pending`, `wallet_outbox_oldest_pending_age_seconds`, `wallet_kafka_dlt_records_total`, `wallet_ratelimit_rejected_total`, `wallet_ratelimit_store_errors_total`, `wallet_reconciliation_mismatch_count`, `wallet_ledger_invariant_violations`, `wallet_reconciliation_last_run_seconds`, `wallet_ratelimit_circuit_state`, `wallet_ratelimit_fallback_decisions_total` การตรวจสอบ: `/actuator/health/readiness` (ฐานข้อมูล), `/actuator/health/liveness`, `/actuator/health/dependencies` (ฐานข้อมูล + Redis) กฎการแจ้งเตือน (ความไม่ตรงกันของ ledger / การละเมิด invariant, การปรับบัญชีที่ล้าสมัย, ล่าช้าใน outbox, บันทึก DLT, หลังบ้านหยุดทำงาน, อัตรา 5xx, ความหน่วง p95) มีชีวิตอยู่ใน [`infra/prometheus/alerts.yml`](infra/prometheus/alerts.yml); การแจ้งเตือนที่ทำงานจะแสดงในแดชบอร์ด Grafana

---

<a id="quick-start-local-development-with-demo-data"></a>

## เริ่มใช้งานบนเครื่องด้วยข้อมูลตัวอย่าง

เปิด Terminal สามหน้าต่าง ใช้หน้าต่างละหนึ่งคำสั่ง โปรไฟล์ `dev` สร้างข้อมูลตัวอย่างให้อัตโนมัติ จึงไม่ต้องใช้คำสั่งเพิ่มเติมหรือไฟล์ `.env`

<a id="0-one-time-setup"></a>

### 0. เตรียมระบบครั้งแรก
- เปิด **Docker Desktop** และทิ้งไว้ให้ทำงาน
- ติดตั้งการขึ้นอยู่ด้านหน้า:
  ```powershell
  cd frontend; npm.cmd install
  ```

<a id="1-terminal-1--postgresql-18-kafka-kraft--redis-in-docker"></a>

### 1. เทอร์มินัลที่ 1 — เปิด PostgreSQL 18, Kafka และ Redis ใน Docker
```powershell
docker compose up -d --wait
```
`--wait` คืนค่าเมื่อทุกคอนเทนเนอร์พร้อมใช้งาน; คอนเทนเนอร์ยังคงทำงานอยู่ในพื้นหลัง
- PostgreSQL 18: `localhost:5439` (ฐานข้อมูล `wallet`, ผู้ใช้ `wallet`, รหัสผ่าน `wallet`)
- PostgreSQL 18 ของบริการแจ้งเตือน: `localhost:5441` (ฐานข้อมูล, ผู้ใช้และรหัสผ่าน `notification`; `NOTIFICATION_DB_PORT` เปลี่ยนพอร์ต)
- Apache Kafka: `localhost:9092`
- Redis: `localhost:6379`

<a id="2-terminal-2--backend-dev-profile-seeds-the-demo-data"></a>

### 2. เทอร์มินัลที่ 2 — เปิด Backend ด้วยโปรไฟล์ `dev` เพื่อสร้างข้อมูลตัวอย่าง
```powershell
cd backend; .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```
*(Linux/macOS: `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`)*

รอให้ `Started ...Application` ทำงานที่พอร์ต `8080` เมื่อเริ่มต้น Flyway จะสร้าง schema จากนั้น `DevDataSeeder` จะเพิ่มผู้ใช้และธุรกรรมตัวอย่าง (`wallet.seed.enabled: true`, `transfer-count: 450` ใน `application-dev.yml`) ลงไป โดยจะเพิ่มข้อมูลเฉพาะครั้งเดียว: หาก `alice@wallet.demo` มีอยู่แล้วก็จะข้ามไป ทำให้การเริ่มต้นใหม่ไม่ซ้ำข้อมูล ส่วนโปรไฟล์ `dev` ยังให้ค่า `JWT_PRIVATE_KEY`, `TOTP_ENCRYPTION_KEY` และ `PAYMENT_WEBHOOK_SECRET` เฉพาะสำหรับ dev ด้วย Swagger UI: `http://localhost:8080/swagger-ui.html`

<a id="3-terminal-3--frontend"></a>

### 3. เทอร์มินัลที่ 3 — เปิด Frontend
```powershell
cd frontend; npm.cmd start
```
เปิด `http://localhost:4200` (ทำหน้าที่ proxy `/api/**` ไปยัง `http://localhost:8080`) แล้วล็อกอินด้วยบัญชีตัวอย่าง รหัสผ่าน **`DemoPass123!`**:

| อีเมล | บทบาท |
|---|---|
| `alice@wallet.demo` | `USER` |
| `bob@wallet.demo` | `USER` |
| `charlie@wallet.demo` | `USER` |
| `admin@wallet.demo` | `ADMIN` (เปิด `/admin`) |

ข้อมูลเพิ่มเติมเกี่ยวกับข้อมูลที่ถูกเพิ่มไว้: [ข้อมูลตัวอย่าง](#dev-mock-data-auto-seeded-in-dev-profile)

<a id="stop--reset"></a>

### การหยุดและรีเซ็ตระบบ
- หยุด: `Ctrl+C` ในเทอร์มินัล 2 และ 3 จากนั้น `docker compose down` (ข้อมูลในฐานข้อมูลยังคงอยู่ใน volume `postgres_data`)
- หากต้องการเริ่มด้วยข้อมูลตัวอย่างชุดใหม่ ให้หยุด Backend แล้วรัน `docker compose down -v` (**คำสั่งนี้ลบข้อมูลทั้งหมดในฐานข้อมูล**) จากนั้นเริ่มใหม่ตั้งแต่ขั้นตอนที่ 1

<a id="shortcut-one-command-scriptsstart-devps1"></a>

### ทางลัดด้วยคำสั่งเดียวผ่าน `scripts/start-dev.ps1`
รันขั้นตอน 0–3 ข้างต้นให้เอง (Windows PowerShell):
```powershell
.\scripts\start-dev.ps1
```
สิ่งที่ทำ:
1. ตรวจสอบว่า Docker ทำงานอยู่
2. รัน `npm install` ใน `frontend/` เมื่อ `node_modules` หายไป
3. รัน `docker compose up -d --wait` หากมี stack อื่นครอบครองพอร์ต `6379` อยู่แล้ว จะเผยแพร่ `digital-wallet-redis` ที่พอร์ตว่าง (`6380`–`6399`) เช่น `verify-all.ps1`
4. เปิดหน้าต่าง PowerShell สามบาน บานหนึ่งสำหรับ **notification service** ที่พอร์ต `8090`: **backend** (โปรไฟล์ `dev` พร้อม `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds` เพื่อหลีกเลี่ยงข้อความ "Unable to establish loopback connection" ของ Java บน Windows) และ **frontend** (`npm start`) บริการที่มีพอร์ต (`8080` / `8090` / `4200`) ถูกใช้งานอยู่แล้วจะไม่เริ่มซ้ำ
5. รอให้พอร์ตทั้งสามพร้อม พิมพ์ URL และบัญชีล็อกอินตัวอย่าง แล้วเปิด `http://localhost:4200`

ตัวเลือก: `-NoBrowser` (ไม่เปิดเบราว์เซอร์), `-TimeoutSeconds 600` (รอนานขึ้น; การสร้าง backend ครั้งแรกอาจใช้เวลาหลายนาที ค่าเริ่มต้น `300`)

หยุดแบบเดียวกับข้างต้น: `Ctrl+C` ในหน้าต่างทั้งสาม จากนั้น `docker compose down` สคริปต์จะไม่ลบข้อมูล

> สแต็กแบบ containerized ด้านล่าง (`--profile app`) ไม่ใช้โปรไฟล์ `dev` จึงเริ่มต้นด้วยฐานข้อมูลว่างและไม่มีบัญชีตัวอย่าง

<a id="alternative-whole-stack-in-containers--observability-prometheus--grafana"></a>

### อีกทางเลือกสำหรับรันทั้งระบบในคอนเทนเนอร์พร้อม Prometheus และ Grafana
```bash
cp .env.example .env   # then set JWT_PRIVATE_KEY, TOTP_ENCRYPTION_KEY, MESSAGE_ENCRYPTION_KEY, and PAYMENT_WEBHOOK_SECRET
docker compose --profile app up -d --build
docker compose --profile observability up -d   # Prometheus :9091, Alertmanager :9093, Grafana :3006 (admin/admin)
```
เปิด `http://localhost:8088` (ให้บริการผ่าน Nginx ที่ผ่านการเสริมความแข็งแกร่งพร้อม CSP และหัวเรื่องความปลอดภัย) ทำงานโดยไม่ต้องใช้โปรไฟล์ `dev` ดังนั้นจึงไม่มีข้อมูลสาธิตถูกเติมลงในระบบ เบื้องหลังแบบคอนเทนเนอร์ใช้ Redis สำหรับจำกัดอัตราการเรียกใช้และสรุปผลรายเดือน บริการแจ้งเตือนใช้มันสำหรับการถ่ายทอดสดและการจำกัดอัตราการเรียกใช้ของตัวเอง ตั้งค่า `REDIS_HOST_PORT` เพื่อเปลี่ยนการผูกโฮสต์หากพอร์ต 6379 ถูกใช้งานอยู่

<a id="load--concurrency-benchmark-k6"></a>

### การวัดโหลดและคำขอพร้อมกันด้วย k6
ดู [k6/README.md](k6/README.md) เพื่อรันการโอนพร้อมกันทิศทางตรงข้าม การเล่นซ้ำแบบไอดีโพเทนต์ และบัญชีแยกประเภทการปรับสมดุลหลังโหลดล่าสุดในการรันท้องถิ่น ([k6/RESULTS.md](k6/RESULTS.md)):

| ตัวชี้วัด | ผลลัพธ์ |
|---|---|
| โหลด | 10 VUs ทิศทางตรงข้าม + 2 VUs เล่นซ้ำ 3 รอบละ 35 วินาที แต่ละรอบมี 6,000 ถึง 12,000 คำขอ |
| ล็อกตาย/คำขอที่ล้มเหลว | **1** ใน 25 รอบ แก้ไขแล้วตั้งแต่ / **1** คำขอ |
| ความหน่วงเวลาในการโอน | p95 **92–202 ms** (เกณฑ์ < 750 ms) ขึ้นอยู่กับว่า PC ทำอะไรอื่นอีก |
| การเล่นซ้ำแบบไอดีโพเทนต์พร้อม `transferId` ที่เหมือนกัน | ทั้งหมด |
| การปรับสมดุลหลังโหลด | 0 กระเป๋าเงินไม่ตรงกัน คู่การโอน/ย้อนกลับสมดุล |
| ค่าใช้จ่ายของบริการแจ้งเตือน | รหัสที่ส่งทางอีเมลมาถึงหลังจากประมาณ 0.05–0.4 วินาที แทนที่จะเป็นทันที |

<a id="configuration"></a>

### การตั้งค่า
| ตัวแปรสภาพแวดล้อม | ค่าเริ่มต้น | หมายเหตุ |
|---|---|---|
| `JWT_PRIVATE_KEY` | ไม่มี (จำเป็น) | กุญแจ RSA (PKCS#8, base64) ที่ใช้ลงนามในโทเค็นการเข้าถึง; มีเพียงเบื้องหลังเท่านั้นที่มี `.env.example` แสดงวิธีสร้างหนึ่งตัว แทนที่ด้วย `rotate-key.ps1` (ด้านล่าง) โปรไฟล์ `dev` สร้างกุญแจใหม่ทุกครั้งที่เริ่ม ดังนั้นจึงมีเบื้องหลังหลายตัวที่ต้องตั้งค่านี้ |
| `TOTP_ENCRYPTION_KEY` | ไม่มี (จำเป็น) | base64 ของ 32 ไบต์; เข้ารหัสข้อมูลความลับ 2FA ที่เก็บไว้ ให้แทนที่ด้วย `rotate-key.ps1` เท่านั้น |
| `PII_ENCRYPTION_KEY` | ได้มาจาก `TOTP_ENCRYPTION_KEY` | base64 ของ >= 32 ไบต์; เข้ารหัสเบอร์โทรศัพท์และเลขบัญชีที่เก็บไว้ ให้แทนที่ด้วย `rotate-key.ps1` เท่านั้น |
| `MESSAGE_ENCRYPTION_KEY` | ไม่มี (จำเป็น) | base64 ของ 32 ไบต์, เหมือนกันทั้งฝั่ง backend และ notification service; เข้ารหัสอีเมล (รหัสครั้งเดียว) ใน outbox และ Kafka |
| `JWT_OTHER_PUBLIC_KEYS`, `TOTP_OTHER_KEYS`, `PII_OTHER_KEYS`, `MESSAGE_OTHER_KEYS` | ไม่มี | คีย์แบบ comma-separated ที่ยอมรับแต่ไม่ได้ใช้สำหรับค่าใหม่ ในขณะที่คีย์ถูกแทนที่ |
| `PII_INDEX_KEY` / `AUDIT_CHAIN_KEY` | ได้มาจาก | รักษา hash การค้นหาและ audit chain ให้คงที่เมื่อคีย์ต้นทางถูกแทนที่ ห้ามเปลี่ยนเลย |
| `REENCRYPTION_DELAY` | `PT5M` | ความถี่ที่ backend ค้นหาค่าที่ยังถูกเข้ารหัสด้วยคีย์เก่า |
| `KAFKA_REPLICATION_FACTOR` | `1` | คัดลอกของแต่ละหัวข้อ; `docker-compose.kafka-cluster.yml` ตั้งค่าเป็น 3 |
| `OUTBOX_PUBLISHER` | `app` | ผู้ส่งเหตุการณ์: แอปพลิเคชัน หรือ `cdc` สำหรับ Debezium (`docker-compose.cdc.yml`) |
| `BACKUP_INTERVAL_SECONDS`, `BACKUP_KEEP` | `21600`, `14` | ด้วย `docker-compose.backup.yml` เท่านั้น |
| `PAYMENT_WEBHOOK_SECRET` | ไม่มี (จำเป็น) | >= 32 ไบต์; HMAC-SHA256 secret สำหรับ payment gateway webhooks (`dev` จัดหาค่าเฉพาะ development) |
| `BACKEND_REPLICAS` / `NOTIFICATION_REPLICAS` | `1` | Compose: instances ของ backend / notification service |
| `NOTIFICATION_DB_PORT` | `5441` | Compose: host port ของฐานข้อมูลของ notification service |
| `RATE_LIMIT_ENABLED` | `true` | |
| `RATE_LIMIT_STORE` | `memory` | `redis` สำหรับหลาย instance (`REDIS_HOST`, `REDIS_PORT`, `REDIS_HEALTH_ENABLED`) |
| `TRANSFER_DAILY_LIMIT` | `50000.00` | ต่อ wallet ต่อ `Asia/Bangkok` วัน; admins สามารถ override ต่อ wallet ได้ |
| `TRANSFER_OTP_REQUIRED` | `true` | การโอนเงินที่ผู้ใช้เริ่มเองต้องการ TOTP สำหรับผู้ใช้ที่ลงทะเบียนแล้ว หรือ mock email challenge ที่ผูกกับผู้รับและจำนวนเงิน |
| `MFA_STEP_UP_AMOUNT` | `10000.00` | เมื่อ `TRANSFER_OTP_REQUIRED=false`, ผู้ใช้ที่ลงทะเบียนแล้วยังคงต้องการรหัสที่หรือสูงกว่าจำนวนเงินนี้ |
| `LOGIN_MAX_FAILED_ATTEMPTS` / `LOGIN_LOCK_DURATION` | `5` / `PT15M` | การล็อกบัญชีชั่วคราว |
| `RECONCILIATION_ENABLED` | `true` | ledger vs balance check ทุก 15 นาที |
| `SCHEDULED_TRANSFERS_ENABLED` | `true` | poller ทุก 30 วินาที |
| `OUTBOX_RETENTION_DAYS` | `7` | แถวใน outbox ที่เผยแพร่แล้วซึ่งเก่ากว่านี้จะถูกลบออกทุกคืน |
| `EXPIRED_DATA_CLEANUP_ENABLED` | `true` | การล้างข้อมูล OTP / ความท้าทาย MFA ที่หมดอายุและอีเมลจำลองเก่าทุกคืน |
| `CHALLENGE_CLEANUP_GRACE` / `MOCK_EMAIL_RETENTION` | `PT24H` / `P30D` | ระยะเวลาที่เก็บความท้าทายที่หมดอายุ (ฝั่งหลังบ้าน) / อีเมลจำลอง (บริการแจ้งเตือน) |
| `REDIS_HOST_PORT` | `6379` | พอร์ต Redis ที่เผยแพร่บน Docker host |
| `CACHE_STORE` | `memory` | รายงานรายเดือนแบบแคช แอป Compose เลือกโปรไฟล์ `redis` |
| `CACHE_TTL` | `PT6H` | อายุการใช้งานของรายงานที่เขียนลง Redis ในหน่วยความจำท้องถิ่นไม่มีอายุที่ตรงกัน |
| `REDIS_ENABLED` | `false` | บริการแจ้งเตือนเท่านั้น แอป Compose เปิดใช้งานการถ่ายทอดสดและงบประมาณคำขอแบบแบ่งปัน |
| `DB_CONNECTION_TIMEOUT_MS` | `3000` | Hikari: ล้มเหลวทันที (503) เมื่อไม่มี.connection |
| `DB_STATEMENT_TIMEOUT` / `DB_LOCK_TIMEOUT` | `30s` / `5s` | คุ้มครองต่อ connection Postgres (503 `DATABASE_BUSY`) |
| `OUTBOX_PUBLISH_AFTER_COMMIT` | `true` | ส่งเหตุการณ์ทันทีหลังจาก commit; `false`: เฉพาะในการสำรวจทุกวินาที |
| `RATE_LIMIT_AUTH_PER_MINUTE` | `10` | งบประมาณ login/register ต่อ IP (E2E stacks เพิ่มขึ้น) |
| `RATE_LIMIT_REFRESH_PER_MINUTE` | `60` | การต่ออายุ session ต่อ IP; ทุกครั้งโหลดหน้าเว็บต้องการหนึ่งครั้ง |
| `SESSION_MAX_SECONDS` | `43200` | หลังจากเวลานี้ผู้ใช้ต้องลงชื่อเข้าใช้อีกครั้งไม่ว่าจะ active อยู่หรือไม่ |
| `AUDIT_ARCHIVE_KEEP_MONTHS`, `AUDIT_ARCHIVE_RETENTION`, `AUDIT_ARCHIVE_CRON` | `12`, `P5Y`, `0 30 4 * * *` | ใช้กับ `docker-compose.archive.yml`: จำนวนเดือนของ audit log ที่อยู่ใน PostgreSQL ต่อ, ระยะเวลาที่ห้ามลบไฟล์ และเวลาที่ job ทำงาน |
| `PUBLIC_URL` | `http://localhost:8088` | ที่อยู่ของเว็บที่ใช้ในลิงก์ของอีเมล |
| `PASSKEY_ORIGINS` | `PUBLIC_URL` | หน้าเว็บที่ใช้ passkey ได้ คั่นด้วยจุลภาค |
| `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM` | Mailpit | mail server ที่ notification service ใช้ส่งอีเมลจริง |
| `OTHER_BANK_URL`, `OTHER_BANK_API_KEY` | ว่าง; Compose: ตัวจำลอง `other-bank` | ธนาคารอื่น ถ้าว่างจะปิดการโอนไปธนาคารอื่น |
| `OTHER_BANK_GIVE_UP_AFTER` | `PT10M` | ถ้าไม่ได้คำตอบภายในเวลานี้ จะขอให้ธนาคารอื่นยกเลิก |
| `MAILPIT_PORT` | `8025` | Compose: หน้าอ่านอีเมลเหล่านั้น http://localhost:8025 |
| `SESSION_IDLE` | `PT15M` | เซสชันที่ไม่มีการใช้งานจบหลังเวลานี้ หน้าเว็บมีขีดจำกัดเดียวกัน |
| `SECURE_COOKIES` | `true` | ฟลาก `Secure` บน cookie session; ตั้ง `false` เฉพาะสำหรับ HTTP ธรรมดาบน host อื่นที่ไม่ใช่ localhost |
| `RATE_LIMIT_REDIS_FAILURE_THRESHOLD` / `RATE_LIMIT_REDIS_OPEN_DURATION` | `3` / `PT30S` | วงจรตัดไฟจำกัด Redis |

---

<a id="backup-and-restore"></a>

### การสำรองและกู้คืนข้อมูล

```powershell
.\scripts\backup-db.ps1                                        # backups\wallet-<UTC time>.dump and its checksum
.\scripts\restore-db.ps1 -File backups\<file>.dump -DropAfter   # test it in a scratch database
```

สคริปต์ทั้งสองรับ `-Service notification` สำหรับเลือกฐานข้อมูลของบริการแจ้งเตือน

**หากอัปเกรดฐานข้อมูลจากรุ่นก่อน `V23`** ให้สำรองข้อมูล เปิดใช้งานรุ่นใหม่ แล้วรัน `.\scripts\move-notification-db.ps1` สคริปต์นี้
จะคัดลอก inbox และ mailbox ไปยังฐานข้อมูลใหม่แล้วตรวจสอบข้อมูล จากนั้น `-DropOld` จะลบตารางเก่าอย่างถาวร
ผู้ใช้จะเห็นกล่องแจ้งเตือนว่างจนกว่าจะรันสคริปต์ย้ายข้อมูล

สำรองข้อมูลก่อนอัปเกรดทุกครั้ง เพราะ migration เดินหน้าได้ทางเดียว หากต้องการกลับไปใช้รุ่นเดิม ให้หยุดแอปแล้วรัน
`restore-db.ps1 -File <file> -TargetDatabase wallet -Force` จากนั้นเปิดแอปรุ่นเดิม ข้อมูลทั้งหมดที่เขียนหลังการสำรอง
จะสูญหาย เก็บกุญแจเข้ารหัสที่ใช้กับชุดสำรองไว้ด้วย หากขาดกุญแจจะอ่านหมายเลขโทรศัพท์ เลขบัญชี และข้อมูลลับสำหรับ 2FA
ในชุดสำรองไม่ได้

<a id="operations"></a>

### การดูแลระบบ

หัวข้อต่อไปนี้เป็นแบบฝึกหัดแยกกัน เลือกทำได้โดยไม่มีผลต่อการเริ่มพัฒนาแอป

**อัปเดตโดยไม่หยุดให้บริการ** `rolling-update.ps1` เริ่ม instance ใหม่ควบคู่กับชุดเดิม รอจนชุดใหม่ผ่านการตรวจสุขภาพ
แล้วจึงหยุดชุดเดิมทีละ instance หากชุดใหม่ไม่ผ่าน ระบบจะนำชุดใหม่ออกและปล่อยให้ชุดเดิมทำงานต่อไป

```powershell
.\scripts\rolling-update.ps1 -Build                  # backend; -Service notification for the other one
```

ทั้งสองรุ่นใช้ฐานข้อมูลพร้อมกันชั่วคราว จึงต้องออกแบบ migration ให้รองรับรุ่นก่อนหน้าด้วย การอัปเดตเป็น `V24`
เป็นข้อยกเว้น เพราะรุ่นเก่าอ่านค่าที่ระบุชื่อกุญแจ (`v2:...`) ไม่ได้ การอัปเดตครั้งนี้ต้องหยุด Backend และบริการแจ้งเตือนก่อน

**เปลี่ยนกุญแจ** ทำสามขั้นตอนและทำ rolling update หลังแต่ละขั้น เพื่อให้ทุก instance รับกุญแจใหม่ได้ก่อนที่จะมี instance ใดเริ่มใช้
ผู้ใช้ยังอยู่ในระบบ Backend จะทยอยเข้ารหัสข้อมูลเดิมใหม่เป็นชุด ๆ ดูจำนวนที่เหลือได้จาก `wallet_encryption_old_values`

```powershell
.\scripts\rotate-key.ps1 -Key Jwt -Step Prepare      # then Switch, then Finish; keys: Jwt, Totp, Pii, Message
Get-Help .\scripts\rotate-key.ps1                    # when to go on to the next step
```

**กู้คืนข้อมูลตามเวลาที่กำหนด** เมื่อใช้ `docker-compose.pitr.yml` PostgreSQL จะเก็บสำเนา log ด้วย สคริปต์กู้คืนข้อมูลลงใน
container แยกแล้วตรวจยอดกับ ledger หากยังติดต่อฐานข้อมูลต้นทางได้ สคริปต์จะขอให้ต้นทางสลับไฟล์ WAL
ค่า archive timeout คือ 60 วินาที การกู้คืนต้องมี base backup และไฟล์ WAL ที่เก็บไว้อย่างต่อเนื่อง ดู [ทางเลือกการกู้คืนและความเข้ากันได้กับ PowerShell](docs/th/concepts.md#recovery-choices)

```powershell
docker compose -f docker-compose.yml -f docker-compose.pitr.yml up -d --wait
.\scripts\pitr-backup.ps1
# Choose a time after a completed base backup and within the archived WAL.
& {
    $PSNativeCommandArgumentPassing = 'Legacy'
    .\scripts\pitr-restore.ps1 -At '2026-12-23 10:29:59+07'
}
```

แบบฝึกหัดนี้ครอบคลุมเฉพาะฐานข้อมูลกระเป๋าเงิน และเก็บไฟล์สำรองไว้ในเครื่องเดียวกัน

**Kafka สาม broker** [cluster overlay](docker-compose.kafka-cluster.yml) ขอให้สร้าง topic ใหม่ของแอปโดยมีสาม replica และกำหนดให้มีอย่างน้อยสอง replica ที่ซิงก์ทัน เมื่อใช้ `acks=all` ตัว producer จะรอให้ทุก replica ที่ซิงก์ทันในขณะนั้นตอบรับการเขียน
ใช้คลัสเตอร์ใหม่สำหรับแบบฝึกหัดนี้ การเพิ่ม broker จะไม่ย้าย replica ของ topic เดิมให้อัตโนมัติ

| การทดลองบนเครื่องที่ใช้ทดสอบ | ผลที่วัดได้ |
|---|---|
| ทำ rolling update และเปลี่ยนกุญแจสามรายการขณะมีโหลด | โอน 6,700 รายการ ไม่มีคำขอล้มเหลว คำขอที่ช้าที่สุดใช้เวลา 3.9 วินาที |
| หยุด instance ของบริการแจ้งเตือนทันที | ผู้ใช้ที่เชื่อมต่อกับ instance นั้นรอรหัสประมาณ 15 วินาที ผู้ใช้อื่นไม่ได้รับผลกระทบ |
| หยุด broker ที่เป็นผู้นำพาร์ทิชัน Kafka | ไม่มีคำขอล้มเหลว รหัสที่มาถึงช้าที่สุดใช้เวลา 13 วินาที |
| หยุด broker สองตัวจากสามตัว | ยังรับคำขอได้ เหตุการณ์รอใน outbox และส่งครบภายใน 16 วินาทีหลัง broker กลับมาทำงาน |
| กู้คืนหลังลบแถว | ใช้เวลา 7 วินาทีกับฐานข้อมูลขนาดเล็ก |

**แบบฝึกหัดเพิ่มเติม** พร้อมการวัดผลและสิ่งที่แสดงไว้มีใน [docs/operations.md](docs/operations.md):

| | |
|---|---|
| `scripts/dead-letters.ps1` | รายการเหตุการณ์ที่ล้มเหลวและส่งอีกครั้ง |
| `docker-compose.backup.yml` | สำรองข้อมูลเป็นประจำ แต่ละครั้งได้รับการพิสูจน์ด้วยการกู้คืน |
| `docker-compose.replica.yml`, `scripts/postgres-replica.ps1` | เซิร์ฟเวอร์ PostgreSQL ตัวที่สองและการเปลี่ยนผ่าน |
| `docker-compose.cdc.yml` | Debezium ส่งกล่องออก |
| `scripts/k8s.ps1` | ทั้งหมดอยู่ในคลัสเตอร์ Kubernetes ในท้องถิ่น |
| `scripts/gitops.ps1` | คลัสเตอร์เดียวกัน แต่ปล่อยเวอร์ชันผ่าน Git ด้วย Argo CD |

[วัตถุประสงค์ระดับบริการ](docs/observability/slo.md) ระบุว่ายอมรับรายการที่ล้มเหลวหรือช้าได้มากแค่ไหน และแจ้งเตือนเมื่อ
มีการใช้ error budget เร็วเกินไป

**การแจ้งเตือน** ผ่าน Alertmanager (`:9093`) ไปยังกล่องข้อความจำลอง (`:9099`) ใน [runbook](docs/observability/runbook.md) มีคำแนะนำ
แยกตามการแจ้งเตือนแต่ละรายการ

<a id="dev-mock-data-auto-seeded-in-dev-profile"></a>

## ข้อมูลตัวอย่างที่สร้างอัตโนมัติในโปรไฟล์ `dev`
เมื่อเริ่มทำงานครั้งแรกด้วย `dev` profile (`wallet.seed.enabled=true`) `DevDataSeeder` ปลูกข้อมูลจำลองที่กำหนดค่าได้และทำงานซ้ำได้: **20 ผู้ใช้, 100 การเติมเงิน, 450 การโอนผ่าน 30 วัน (1,000 รายการในบัญชีแยกประเภท), 550 บันทึกตรวจสอบ, และ 353 แถวสรุปรายวัน**

- บัญชีสาธิตหลัก (รหัสผ่าน: **`DemoPass123!`**):
  - `alice@wallet.demo` (~199 แถวในบัญชีแยกประเภท / 20 หน้า)
  - `bob@wallet.demo` (~214 แถวในบัญชีแยกประเภท / 22 หน้า)
  - `charlie@wallet.demo`
  - `admin@wallet.demo` (บทบาท `ADMIN`)
- เพื่อล้างปริมาตร Docker และปลูกใหม่:
  ```bash
  docker compose down -v
  docker compose up -d --wait
  ```

---

<a id="verification--testing"></a>

## การตรวจสอบและการทดสอบ

<a id="local-verification-on-windows"></a>

### การตรวจสอบบน Windows

สคริปต์เริ่มต้นตรวจโครงสร้างพื้นฐาน แอป Java ทั้งสองตัว แอป Angular และการใช้งานผ่านเบราว์เซอร์ เปิดการตรวจความปลอดภัยด้วย `-Security` และเลือกใช้ `-DependencyCheck` เพิ่มเติมได้ สคริปต์ในเครื่องใช้โครงสร้างพื้นฐานร่วมกับสภาพแวดล้อมพัฒนาและเก็บ volume เดิมไว้ SonarQube Cloud ทำงานแยกต่างหาก ดู [การเปรียบเทียบขั้นตอนการทำงาน](docs/th/concepts.md#which-workflow-should-i-look-for)
```powershell
.\scripts\verify-all.ps1            # infra checks, backend verify + PIT, frontend checks, Docker E2E
.\scripts\verify-all.ps1 -SkipE2E   # faster loop; see the script header for all switches
```

<a id="backend-spotless-checkstyle-archunit-testcontainers-pg18--kafka-jacoco"></a>

### Backend ด้วย Spotless, Checkstyle, ArchUnit, Testcontainers และ JaCoCo
```bash
cd backend
./mvnw spotless:check checkstyle:check verify
./mvnw -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage   # PIT, report in target/pit-reports
```
`verify` รวม `OpenApiContractSnapshotTest`: เอกสาร OpenAPI ที่สร้างต้องเท่ากับ [docs/openapi.json](docs/openapi.json) และข้อความความล้มเหลวจะระบุการเปลี่ยนแปลงแบบทำลายล้างและการเพิ่ม หลังจากการเปลี่ยนแปลง API ที่ตั้งใจ: `./mvnw test -Dtest=OpenApiContractSnapshotTest -Dopenapi.snapshot.update=true` แล้วจึง `npm run api:generate` ใน `frontend/`
บน Windows หากการทดสอบที่ขับเคลื่อนด้วย Kafka ล้มเหลวด้วย `Unable to establish loopback connection` ให้ตั้งค่า `$env:JAVA_TOOL_OPTIONS='-Djdk.net.unixdomain.tmpdir=C:\tmp\jdkuds'` (สร้างโฟลเดอร์ก่อน) PIT ยังต้องการเส้นทางชั่วคราวสั้นๆ (`-Djava.io.tmpdir=C:\tmp\pit` และ `TEMP`/`TMP`); `verify-all.ps1` ตั้งค่าทั้งคู่

<a id="notification-service-1"></a>

### บริการแจ้งเตือน

รันคำสั่งนี้จากรากของรีโพสิทอรีเพื่อตรวจสอบบริการและด้านหนึ่งของเหตุการณ์และสัญญา OpenAPI

```bash
cd notification-service
./mvnw spotless:check checkstyle:check verify
```

<a id="frontend-eslint-prettier-vitest-production-build-playwright-e2e"></a>

### Frontend ด้วย ESLint, Prettier, Vitest, Production Build และ Playwright
```bash
cd frontend
npm run lint
npm run format:check
npm run api:check   # generated OpenAPI types up to date + hand-written models compatible
npm test -- --watch=false
npm run test:coverage  # alternative to the preceding command when collecting LCOV
npm run build
npm run e2e   # running test stack required, local frontend defaults to :4200, CI uses :8088
```
ตั้งค่า `E2E_ADMIN_EMAIL` / `E2E_ADMIN_PASSWORD` (เช่น `admin@wallet.demo` ของ dev seeder) เพื่อรวม admin backoffice ในการรัน accessibility

---

<a id="multi-agent--progress-tracking"></a>

## การประสานงานระหว่าง Agent และการติดตามความคืบหน้า
- กฎตัวแทนแบบมาตรฐาน: [AGENTS.md](AGENTS.md) ([CLAUDE.md](CLAUDE.md), [GEMINI.md](GEMINI.md))
- ดูความคืบหน้าการพัฒนาและประวัติ commit อย่างละเอียดที่ [PROGRESS.md](PROGRESS.md)
