# JWKS และการหมุนเวียนกุญแจลงนาม

[English](../../en/concepts/jwks.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · การยืนยันตัวตนและสิทธิ์

## บริการแจ้งเตือนยืนยันตัวตนผู้ใช้กระเป๋าเงินได้อย่างไร?

ส่วนหลังบ้านลงนามโทเค็นด้วยคีย์ส่วนตัวของตน และเผยแพร่คีย์การตรวจสอบสาธารณะเป็นชุด JSON Web Key Set หรือ JWKS บริการที่สองสามารถตรวจสอบลายเซ็นได้โดยไม่ต้องรับความลับการลงนาม

```mermaid
flowchart TD
    N0["คีย์การลงนามของแบ็กเอนด์"] --> N1["โทเค็นที่ลงนามแล้ว"] --> N2["ตัวถอดรหัสการแจ้งเตือน"]
    N3["คีย์สาธารณะปัจจุบันและเพิ่มเติม"] --> N4["จุดปลายทาง JWKS"] --> N2 --> N5["ผู้รับข้อมูลแบบยืนยันตัวตน"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[JwtTokenService.java · L41–45](../../../backend/src/main/java/com/example/wallet/identity/adapter/out/security/JwtTokenService.java#L41-L45)

```java
this.signingKey = JwtSigningKey.from(properties);
acceptedKeys.put(signingKey.id(), signingKey.publicJwk());
properties.jwtOtherPublicKeys().stream()
        .map(JwtSigningKey::parsePublicKey)
        .forEach(key -> acceptedKeys.put(key.getId(), key));
```

ชุดที่ยอมรับประกอบด้วยคีย์สาธารณะปัจจุบันและคีย์สาธารณะเพิ่มเติมที่กำหนดไว้ใดๆ ในระหว่างการเปลี่ยนคีย์ ชุดอาจรวมถึงคีย์การตรวจสอบก่อนหน้านี้ในขณะที่โทเค็นที่ลงนามด้วยคีย์นั้นยังคงมีผลบังคับใช้ [จุดปลายทางสาธารณะ](../../../backend/src/main/java/com/example/wallet/identity/adapter/in/web/JwksController.java#L20-L23) เผยแพร่ชุดนั้น

[AccessTokens.java · L37–48](../../../notification-service/src/main/java/com/example/notification/config/AccessTokens.java#L37-L48)

```java
JwtDecoder jwtDecoder(@Value("${notification.jwks-uri}") String jwksUri) throws MalformedURLException {
    var keys = JWKSourceBuilder.<SecurityContext>create(
                    URI.create(jwksUri).toURL(), new DefaultResourceRetriever(1000, 2000, 50 * 1024))
            // Tokens with made-up key ids must not make this service call the wallet all the time.
            .rateLimited(5_000)
            .outageTolerantForever()
            .build();
    DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
    processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, keys));
    // Spring checks the lifetime and reports it better.
    processor.setJWTClaimsSetVerifier((claims, context) -> {});
    return new NimbusJwtDecoder(processor);
```

บริการแจ้งเตือนกำหนดแหล่งคีย์ระยะไกล จำกัดการดูซ้ำ และเลือกคีย์การตรวจสอบ RS256 ตัวประมวลผลมอบหมายการตรวจสอบอายุการใช้งานให้ Spring คีย์ที่ดึงไว้ก่อนหน้านี้สามารถช่วยได้ในช่วงเวลาหยุดทำงาน ตัวอย่างใหม่ยังคงต้องการวิธีในการรับคีย์ของตน

## วิธีตรวจสอบ

[การทดสอบสัญญาด้วยคีย์สาธารณะ](../../../backend/src/test/java/com/example/wallet/AuthAndWalletIntegrationTest.java#L171-L178) ตรวจสอบการตอบสนองสำหรับมอดุลัส RSA สาธารณะและขาดเลขชี้กำลังส่วนตัว หลีกเลี่ยงการสับสนระหว่างจุดปลายทางสาธารณะกับจุดปลายทางที่ออกโทเค็น

---

ก่อนหน้า · [การใช้ JWT เป็น Access Token](jwt.md) · ถัดไป · [การกำหนดสิทธิ์ตามบทบาท](rbac.md)
