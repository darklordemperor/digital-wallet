# Angular architecture lint rules

**English** · [ภาษาไทย](../../th/concepts/eslint-boundaries.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Architecture and contracts

## What prevents a domain use case from importing Angular services?

The frontend has a custom ESLint rule that checks dependencies based on the source file’s location. It can reject an import even when TypeScript can resolve it and the application still builds.

```mermaid
flowchart TD
    N0["Angular source file"] --> N1["Classify layer"] --> N2["Inspect import"]
    N2 --> N3["Allowed"] --> N4["Continue"]
    N2 --> N5["Boundary violation"] --> N6["Lint error"]
```

## How the wallet implements it

[eslint.config.js · L39–46](../../../frontend/eslint.config.js#L39-L46)

```javascript
{
  // Layer boundaries (frontend counterpart of the backend ArchitectureTest): docs/frontend-architecture.md
  files: ['src/app/**/*.ts'],
  plugins: { architecture },
  rules: {
    'architecture/boundaries': 'error',
  },
},
```

The configuration enables the local architecture plugin on application TypeScript files. The error setting makes a reported violation fail the lint step in Frontend CI.

[architecture-boundaries.js · L178–187](../../../frontend/eslint/architecture-boundaries.js#L178-L187)

```javascript
if (!source.value.startsWith('.')) {
  if (from.layer === 'domain' && !isSpec && source.value.startsWith('@angular/')) {
    context.report({
      node: source,
      messageId: 'domainFramework',
      data: { pkg: source.value },
    });
  }
  return;
}
```

For a non-relative import, the rule specifically detects Angular packages inside production domain files. Specs have a separate allowance. Relative imports follow the rule’s layer and feature checks elsewhere in the file.

## What to check

Run `npm run lint` from `frontend/`. Compare a domain use case with the registrations in [injection.ts](../../../frontend/src/app/injection.ts). Framework-specific provider wiring belongs in the composition root.

---

Previous · [SQL table ownership tests](table-ownership.md) · Next · [OpenAPI snapshots and TypeScript contracts](openapi-tests.md)
