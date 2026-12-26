# Dependency injection

**English** · [ภาษาไทย](../../th/concepts/dependency-injection.md) · [Languages](../../../README.md)

[README](../../../README.en.md#how-the-wallet-works) · [Guide](../concepts.md) · Architecture

## How does Angular know which repository to use?

Opening the payment screen creates a chain of dependencies. One file, the composition root, decides which concrete classes supply those dependencies. This keeps the decision out of each screen.

```mermaid
flowchart TD
    N0["TransferFacade requests a use case"] --> N1["Provider factory"] --> N2["SendTransferUseCase"]
    N3["Repository token"] --> N4["TransferRepositoryImpl"] --> N1
```

## How the wallet implements it

[injection.ts · L92](../../../frontend/src/app/injection.ts#L92)

```typescript
{ provide: TransferRepository, useClass: TransferRepositoryImpl },
```

The repository type is a runtime token. When Angular resolves that token it constructs the registered implementation, which can inject the API client.

[injection.ts · L172–177](../../../frontend/src/app/injection.ts#L172-L177)

```typescript
export function useCase<TUseCase, TRepository>(
  type: new (repository: TRepository) => TUseCase,
  repository: abstract new (...args: never[]) => TRepository,
): Provider {
  return { provide: type, useFactory: (repo: TRepository) => new type(repo), deps: [repository] };
}
```

The helper asks Angular to resolve one dependency through `deps`. It passes the result into a plain TypeScript constructor. The registration `useCase(SendTransferUseCase, TransferRepository)` uses this helper for the payment flow.

## What to check

Open the provider file and search for `SendTransferUseCase`. In a unit test, a replacement repository can satisfy the same constructor without opening a network connection.

---

Previous · [Clean Architecture](clean-architecture.md) · Next · [Modular monolith](modular-monolith.md)
