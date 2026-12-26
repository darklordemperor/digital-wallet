# การออกเวอร์ชันแบบ Canary

[English](../../en/concepts/canary-release.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Docker และการทำงานของระบบ

## ผู้ใช้ 10% ช่วยปกป้องอีก 90% ได้อย่างไร?

health check จับเวอร์ชันที่เริ่มไม่ขึ้นได้ แต่จับเวอร์ชันที่เริ่มขึ้นแล้วตอบผิดไม่ได้ เวอร์ชันใหม่จึงได้ผู้ใช้หนึ่งในสิบก่อน แล้วเทียบค่าที่วัดได้กับเวอร์ชันเก่าในเวลาเดียวกัน

```mermaid
flowchart TD
    N0["เวอร์ชันใหม่พร้อม"] --> N1["ผู้ใช้ 10%"] --> N2["เทียบกับเวอร์ชันเก่า"]
    N2 --> N3["ดีเท่ากัน"] --> N4["50% แล้วทุกคน"]
    N2 --> N5["แย่กว่าสองครั้ง"] --> N6["กลับไปเวอร์ชันเก่า"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[backend.yaml · L21–38](../../../infra/helm/wallet/templates/backend.yaml#L21-L38)

```yaml
{{- if .Values.canary.enabled }}
canary:
  stableService: backend
  canaryService: backend-canary
  trafficRouting: {traefik: {weightedTraefikServiceName: backend}}
  # The pods of the old version all stay until the end, so going back takes a moment and no new pod.
  steps:
    {{- range .Values.canary.steps }}
    - setWeight: {{ .weight }}
    - pause: {duration: {{ .duration }}}
    {{- end }}
  # Runs beside all steps after the first weight.
  analysis:
    startingStep: 1
    templates: [{templateName: backend}]
    args:
      - {name: canary, valueFrom: {podTemplateHashValue: Latest}}
      - {name: stable, valueFrom: {podTemplateHashValue: Stable}}
```

pod เก่าอยู่ครบจนจบ การย้อนกลับจึงแค่เปลี่ยนน้ำหนัก ไม่ต้องสร้าง pod ใหม่

[canary.yaml · L51–69](../../../infra/helm/wallet/templates/canary.yaml#L51-L69)

```yaml
# Always against the old version at the same moment. If the database is down, both are bad, and going back to the old
# version would not help.
- name: errors
  # A JVM that has just started is slow for everybody.
  initialDelay: 30s
  interval: {{ .Values.canary.interval }}
  # The second bad answer ends it. One can be chance.
  failureLimit: 1
  # No traffic, no verdict: after a while the rollout stops and waits for a person.
  inconclusiveLimit: 6
  successCondition: len(result) > 0 && !isNaN(result[0]) && result[0] < {{ .Values.canary.maxMoreErrors }}
  failureCondition: len(result) > 0 && !isNaN(result[0]) && result[0] >= {{ .Values.canary.maxMoreErrors }}
  provider:
    prometheus:
      address: http://prometheus.{{ .Release.Namespace }}:9090
      query: |
        (sum(rate({{ printf $requests "canary" `,status=~"5.."` }})) or vector(0)) / sum(rate({{ printf $requests "canary" "" }}))
        - (sum(rate({{ printf $requests "stable" `,status=~"5.."` }})) or vector(0)) / sum(rate({{ printf $requests "stable" "" }}))
- name: slow
```

query เอาอัตรา error ของเวอร์ชันใหม่ลบด้วยของเวอร์ชันเก่า ถ้าฐานข้อมูลช้า ทั้งสองเวอร์ชันช้าเหมือนกัน การย้อนกลับไม่ช่วยใคร

## วิธีตรวจสอบ

อ่านผลการทดลองใน[คู่มือดูแลระบบ](../../operations.md): isolation level ที่ผิดผ่าน health check ทุกตัว แต่ถูกถอนใน 48 วินาทีหลังผู้ใช้กลุ่มแรกได้รับ canary ไม่ช่วยเรื่อง migration ฐานข้อมูลที่ผิด เพราะโดนทั้งสองเวอร์ชัน

---

ก่อนหน้า · [GitOps ด้วย Argo CD](gitops.md) · ถัดไป · [Saga: การโอนไปธนาคารอื่น](saga.md)
