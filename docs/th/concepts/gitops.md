# GitOps ด้วย Argo CD

[English](../../en/concepts/gitops.md) · **ภาษาไทย** · [เลือกภาษา](../../../README.md)

[README](../../../README.th.md#how-the-wallet-works) · [สารบัญ](../concepts.md) · Docker และการทำงานของระบบ

## ถ้าไม่มีใครสั่ง kubectl แล้วใครเปลี่ยน cluster?

Git repository บรรยายว่าอะไรควรรันอยู่ Argo CD เทียบกับ cluster ตลอดเวลาแล้วแก้ส่วนที่ต่าง การออกเวอร์ชันคือ commit การย้อนกลับคือ revert และ Git ตอบได้ด้วยว่าใครเปลี่ยนอะไรเมื่อไร

```mermaid
flowchart TD
    N0["Commit"] --> N1["Argo CD เทียบ"]
    N1 --> N2["เหมือนกัน"] --> N3["ไม่ต้องทำอะไร"]
    N1 --> N4["ต่างกัน"] --> N5["แก้ cluster"] --> N6["เทียบใหม่"]
```

## ระบบกระเป๋าเงินทำงานส่วนนี้อย่างไร

[application.yaml · L2–10](../../../infra/gitops/application.yaml#L2-L10)

```yaml
apiVersion: argoproj.io/v1alpha1
kind: AppProject
metadata: {name: wallet, namespace: argocd}
spec:
  sourceRepos: [git://git-server.argocd/deploy.git]
  destinations: [{server: https://kubernetes.default.svc, namespace: wallet}]
  # No objects outside of a namespace, and no secrets: those never go into Git.
  clusterResourceWhitelist: []
  namespaceResourceBlacklist: [{group: "", kind: Secret}]
```

project จำกัดสิ่งที่ Argo CD ทำได้: repository เดียว namespace เดียว และห้ามแตะ secret เพราะ secret ไม่อยู่ใน Git

[application.yaml · L22–36](../../../infra/gitops/application.yaml#L22-L36)

```yaml
destination: {server: https://kubernetes.default.svc, namespace: wallet}
# Argo Rollouts changes these during a canary release: who gets which version.
ignoreDifferences:
  - {group: traefik.io, kind: TraefikService, name: backend, jqPathExpressions: ['.spec.weighted.services[].weight']}
  - {kind: Service, name: backend, jsonPointers: [/spec/selector/rollouts-pod-template-hash]}
  - {kind: Service, name: backend-canary, jsonPointers: [/spec/selector/rollouts-pod-template-hash]}
syncPolicy:
  automated:
    # What is gone from Git goes from the cluster.
    prune: true
    # What somebody changes by hand goes back to what Git says.
    selfHeal: true
  # Without the second option, a sync would write the fields below although their difference is ignored.
  syncOptions: [ServerSideApply=true, RespectIgnoreDifferences=true]
  retry: {limit: 5, backoff: {duration: 5s, factor: 2, maxDuration: 1m}}
```

selfHeal ย้อนสิ่งที่คนแก้ด้วยมือ ส่วน prune ลบสิ่งที่หายไปจาก Git แล้ว ignoreDifferences เว้น field ที่ controller ตัวอื่นตั้งใจเปลี่ยนไว้

## วิธีตรวจสอบ

รัน scripts/gitops.ps1 ด้วย -Action Up แล้วลองเปลี่ยนจำนวน pod ด้วยมือ ดูมันกลับมาเท่าเดิม จากนั้นออกเวอร์ชันที่ไม่มีจริง pod เก่าจะยังอยู่ เพราะ pod ใหม่ไม่เคยพร้อม ผลการทดลองอยู่ใน[คู่มือดูแลระบบ](../../operations.md)

---

ก่อนหน้า · [การย้าย audit log เก่าไป object storage](cold-storage.md) · ถัดไป · [การออกเวอร์ชันแบบ Canary](canary-release.md)
