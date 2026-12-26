# Canary releases

**English** · [ภาษาไทย](../../th/concepts/canary-release.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Docker and runtime operations

## How do 10% of the users protect the other 90%?

Health checks find a version that does not start. They do not find one that starts and answers wrongly. So a new version first gets a tenth of the users, and its measurements are compared with those of the old version at the same moment.

```mermaid
flowchart TD
    N0["New version ready"] --> N1["10% of users"] --> N2["compare with the old version"]
    N2 --> N3["as good"] --> N4["50%, then everybody"]
    N2 --> N5["twice worse"] --> N6["back to the old version"]
```

## How the wallet implements it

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

The old pods all stay until the end. Going back only changes the weights and needs no new pod.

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

The query subtracts the error rate of the old version from that of the new one. If the database is slow, both versions are, and going back would help nobody.

## What to check

Read the trials in [the operations guide](../../operations.md): a wrong transaction isolation level passed every health check and was gone 48 seconds after the first users got it. A canary does not protect against a bad database migration, because that hits both versions.

---

Previous · [GitOps with Argo CD](gitops.md) · Next · [Saga: a transfer to another bank](saga.md)
