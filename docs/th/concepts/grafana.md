# แดชบอร์ดและหน้า Explore ของ Grafana

[English](../../en/concepts/grafana.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#observability) · [สารบัญ](../concepts.md#finding-a-delay) · Related · [Histogram และเวลา HTTP ที่เปอร์เซ็นไทล์ 95](http-histograms.md)

## จะเชื่อมกราฟ Log และ Trace เข้าด้วยกันในหน้าจอเดียวได้อย่างไร?

คำขอ Grafana แยกแหล่งข้อมูล Dashboard สามารถเปิดเผยเมื่อ latency เพิ่มขึ้น Explore ช่วยให้เจ้าหน้าที่ลดช่วงเวลานั้น ตรวจสอบ logs และติดตาม trace โดยไม่ต้องคัดลอก ID ระหว่างเครื่องมือ

```mermaid
flowchart TD
    N0["Prometheus"] --> N1["แผงควบคุม Grafana"] --> N2["เลือกช่วงเวลา"] --> N3["สำรวจบันทึก"]
    N4["Loki"] --> N3 --> N5["เปิดการติดตาม"]
    N6["Jaeger"] --> N5 --> N7["บันทึกที่เกี่ยวข้อง"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[dashboards.yml · L3–11](../../../infra/grafana/provisioning/dashboards/dashboards.yml#L3-L11)

```yaml
providers:
  - name: Digital Wallet Dashboards
    orgId: 1
    folder: Digital Wallet
    type: file
    disableDeletion: false
    editable: true
    options:
      path: /var/lib/grafana/dashboards
```

ผู้ให้บริการไฟล์โหลด dashboards เข้าโฟลเดอร์ Digital Wallet Compose mount นิยาม dashboard ของ repository ที่เส้นทางที่กำหนด การแก้ไขหน้าจอเฉพาะที่เพียงอย่างเดียวไม่อัปเดตไฟล์แหล่งข้อมูลเหล่านั้น

[jaeger.yml · L9–15](../../../infra/grafana/provisioning/datasources/jaeger.yml#L9-L15)

```yaml
jsonData:
  tracesToLogsV2:
    datasourceUid: wallet-loki
    spanStartTimeShift: '-30s'
    spanEndTimeShift: '30s'
    customQuery: true
    query: '{service=~"frontend|backend|notification"} |= "$${__span.traceId}"'
```

แหล่งข้อมูล Jaeger เชื่อมกลับไปยัง Loki คำขอรวมถึง logs ของ frontend backend และ notification และขยายหน้าต่างเวลา 30 วินาทีในแต่ละด้าน ซึ่งช่วยค้นหาบันทึกใกล้เคียงจาก trace เดียวกัน

## วิธีตรวจสอบ

ใช้ [การสาธิตการตรวจสอบ](../../observability/p1.md) เพื่อเปิด trace จาก log แบบมีโครงสร้าง แล้วกลับไปยัง logs ที่เกี่ยวข้อง ลิงก์ที่เสียหายอาจบ่งชี้ความไม่ตรงกันของ UID แหล่งข้อมูล แม้ทั้งสองที่เก็บข้อมูลจะมีข้อมูลอยู่

---

ก่อนหน้า · [การติดตามคำขอข้ามบริการด้วย Jaeger](jaeger.md) · ถัดไป · [กฎการแจ้งเตือนและ Alertmanager](alertmanager.md)
