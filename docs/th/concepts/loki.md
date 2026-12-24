# การค้นหา Log ของคำขอด้วย Loki

[English](../../en/concepts/loki.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [LogQL และการเลือก Label](logql.md)

## จะค้นหาคำขอเดียวใน Log หลายพันบรรทัดได้อย่างไร?

ตัวเมตริกบอกคุณว่าการโอนหลายครั้งช้า ID คำขอช่วยค้นหาข้อความเกี่ยวกับความพยายามหนึ่ง Loki จะจำกัด stream log ก่อนโดยใช้ label เช่น service จากนั้น LogQL สามารถดึงฟิลด์ JSON จากบรรทัดที่เลือกได้

```mermaid
flowchart TD
    N0["บันทึกหลังพื้นหลัง"] --> N1["Alloy"] --> N2["Loki"] --> N3["กรองตามบริการ"] --> N4["แปลง JSON"] --> N5["ตรงกับ Request ID"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[config.alloy · L55–59](../../../infra/alloy/config.alloy#L55-L59)

```hcl
loki.write "wallet" {
  endpoint {
    url = "http://loki:3100/loki/api/v1/push"
  }
}
```

ผู้เขียนนี้ส่ง log ที่ประมวลผลไปยัง Loki ภายในเครือข่าย Compose ใน Grafana Explore เลือก Wallet Loki และใช้ `{service="backend"} | json | requestId="replace-with-request-id"` พร้อม ID คำขอจาก response

[loki.yml · L9–15](../../../infra/grafana/provisioning/datasources/loki.yml#L9-L15)

```yaml
jsonData:
  derivedFields:
    - name: TraceID
      matcherRegex: '"traceId"\s*:\s*"([0-9a-f]{32})"'
      datasourceUid: wallet-jaeger
      url: '$${__value.raw}'
      urlDisplayLabel: Open in Jaeger
```

Grafana ใช้ฟิลด์ที่สร้างใหม่เพื่อดึง trace ID จากบรรทัด JSON ที่ตรงกัน ลิงก์จะส่งค่าดังกล่าวไปยังแหล่งข้อมูล Jaeger ID คำขอจะค้นหาคำขอ ในขณะที่ trace ID สามารถเชื่อมต่อการทำงานข้ามบริการได้

## วิธีตรวจสอบ

ตั้งช่วงเวลาที่แคบรอบเหตุการณ์ หากตัวกรอง service คืนแถวแต่การเพิ่ม ID คำขอกลับคืนค่าว่าง ให้ตรวจสอบฟิลด์ JSON และตรวจสอบ ID อย่าวาง bearer token ลงในคำขอ

---

ก่อนหน้า · [การรวบรวม Log ด้วย Grafana Alloy](alloy.md) · ถัดไป · [การติดตามคำขอข้ามบริการด้วย Jaeger](jaeger.md)
