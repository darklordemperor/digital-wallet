# OpenAPI snapshots and TypeScript contracts

**English** · [ภาษาไทย](../../th/concepts/openapi-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Architecture and contracts

## How can a renamed API field be caught before a browser request fails?

The project keeps reviewed API descriptions for both Spring applications. The Java tests compare the generated descriptions with those snapshots. The Angular check then verifies the generated types and the project’s type compatibility checks.

```mermaid
flowchart TD
    N0["Spring endpoints"] --> N1["Generated OpenAPI"] --> N2["Compare reviewed snapshot"]
    N3["Reviewed snapshot"] --> N4["Check generated TypeScript"] --> N5["Compile contract tests"]
    N2 --> N6["Review differences"]
```

## How the wallet implements it

[OpenApiContractSnapshotTest.java · L72–79](../../../backend/src/test/java/com/example/wallet/OpenApiContractSnapshotTest.java#L72-L79)

```java
    assertThat(SNAPSHOT)
            .as("Missing %s. Create it with -Dopenapi.snapshot.update=true", SNAPSHOT.toAbsolutePath())
            .exists();
    JsonNode snapshot = normalize(JSON.readTree(readSnapshot()));
    if (!snapshot.equals(current)) {
        throw new AssertionError(describeDiff(snapshot, current));
    }
}
```

The backend test normalizes the snapshot and compares it with the current document. A difference produces an assertion describing what changed. A changed snapshot deserves review because updating it changes the expected contract.

[package.json · L15–16](../../../frontend/package.json#L15-L16)

```json
"api:generate": "npx -y openapi-typescript@7.13.0 ../docs/openapi.json -o src/app/core/models/api-schema.d.ts && npx -y openapi-typescript@7.13.0 ../docs/openapi-notification.json -o src/app/core/models/api-notification-schema.d.ts",
"api:check": "npx -y openapi-typescript@7.13.0 ../docs/openapi.json -o src/app/core/models/api-schema.d.ts --check && npx -y openapi-typescript@7.13.0 ../docs/openapi-notification.json -o src/app/core/models/api-notification-schema.d.ts --check && tsc -p tsconfig.contract.json",
```

The generate command writes definitions. The check command verifies both API snapshots against generated files and runs the contract TypeScript project. These checks can catch stale definitions even when a component test uses a mock response.

## What to check

Run `npm run api:check` in `frontend/`. Compare [frontend path filters](../../../.github/workflows/frontend-ci.yml#L7-L15) with [notification CI](../../../.github/workflows/notification-ci.yml#L7-L17). A change only to the notification snapshot triggers notification CI but is absent from the frontend path list.

---

Previous · [Angular architecture lint rules](eslint-boundaries.md) · Next · [Kafka event contract tests](event-contracts.md)
