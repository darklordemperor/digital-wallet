# GitOps with Argo CD

**English** · [ภาษาไทย](../../th/concepts/gitops.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Docker and runtime operations

## Who changes the cluster if nobody runs kubectl?

A Git repository describes what should run. Argo CD compares it with the cluster all the time and removes the difference. A release is a commit, and going back is a revert. Git also answers who changed what and when.

```mermaid
flowchart TD
    N0["Commit"] --> N1["Argo CD compares"]
    N1 --> N2["same"] --> N3["nothing to do"]
    N1 --> N4["different"] --> N5["change the cluster"] --> N6["compares again"]
```

## How the wallet implements it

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

The project narrows down what Argo CD may do: one repository, one namespace, and no secrets. Secrets never go into Git.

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

selfHeal undoes changes that somebody made by hand, and prune removes what is gone from Git. ignoreDifferences leaves fields alone that another controller changes on purpose.

## What to check

Run scripts/gitops.ps1 with -Action Up, scale the backend by hand and watch the number return. Then release a version that does not exist: the old pods stay, because the new ones never become ready. Results are in [the operations guide](../../operations.md).

---

Previous · [Old audit months in object storage](cold-storage.md) · Next · [Canary releases](canary-release.md)
