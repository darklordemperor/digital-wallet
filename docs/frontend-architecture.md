# Frontend Architecture (`frontend/src/app`)

Clean Architecture for the Angular client, modelled on the AIS Flutter customer-payment-billing modules
(`next-myais2-oda-presentation-customer-payment-billing`): **Entity, Repository, UseCase, Either, Adapter,
injection**. Dependencies point inwards and are enforced by the local ESLint rule `architecture/boundaries`
([`frontend/eslint/architecture-boundaries.js`](../frontend/eslint/architecture-boundaries.js)), the way
`ArchitectureTest` enforces the backend rules. `npm run lint` fails on any violation.

## Request flow

```
AIS:  Page -> BLoC -> Adapter -> UseCase -> Repository (abstract) -> RepositoryImpl -> Service -> BFF
here: Component -> Facade (adapter) -> UseCase -> Repository (abstract) -> RepositoryImpl -> *ApiService -> REST
```

1. The **component** calls its feature **facade** (`TransferFacade.transfer(...)`).
2. The facade (the AIS adapter) calls a **use case** (`SendTransferUseCase.execute({...})`) and unwraps its
   `Either` with `foldOrThrow()`: a success is emitted, a failure becomes the Observable error.
3. The use case (thin, one per business operation) calls the domain **repository** interface.
4. The **repository implementation** calls the `core/api` service, maps the DTO to an **entity**
   (`toTransferResultEntity`) and turns an HTTP error into a `FailureEntity` (`toEither`).

## Layers

```
src/app/
├── app.config.ts, app.routes.ts, injection.ts, injection.admin.ts, admin.routes.ts  ← composition root
├── domain/       ← entities, repository interfaces, use cases, Either, FailureEntity (plain TypeScript)
├── data/         ← repository implementations + DTO -> entity mappers
├── core/         ← infrastructure (api, models = DTOs, auth, errors, interceptors) and app-wide state
├── shared/       ← reusable UI and helpers used by several features
├── layout/       ← application shell
└── features/     ← one folder per screen area, lazy-loaded
```

| Layer | Holds | May import |
|---|---|---|
| root (`app.*`, `injection*.ts`, `admin.routes.ts`) | providers, routes, DI bindings | anything |
| `domain/` | entities, repository interfaces, use cases | `domain` only, and no `@angular/*` package (rxjs is fine) |
| `data/` | `*RepositoryImpl`, `*.repository.mapper.ts`, `toEither` | `data`, `domain`, `core` |
| `core/` | `api/` (HTTP), `models/` (DTOs), auth, errors, session, `state/` | `core`, `domain` |
| `shared/` | pipes, directives, small components, helpers | `core`, `shared`, `domain` |
| `layout/` | `AppShellComponent` | `core`, `shared`, `layout`, `domain` |
| `features/<name>/` | pages, `ui/`, facades, feature state | `core`, `shared`, `domain`, **its own feature only** |

Extra checks of the same rule:

- **`core/api` only from `data/`** (and `core`, the composition root, spec files). Components and facades go
  through use cases.
- **No DTOs in UI code**: features, shared and layout use domain entities, never `core/models`. Exception: the
  `auth` feature, because sign-in, tokens and the session (`AuthService`, interceptors) are core
  infrastructure, as the host app owns them in the AIS setup. The SSE stream (`LiveNotification`) is core too.
- **`domain/` stays framework-free**: no `@angular/*` import.

Spec files follow the layer rules but may import `core/api` and `core/models`, so they can keep mocking at the
HTTP-adapter boundary.

## Domain (`src/app/domain`, AIS `lib/domain`)

| Folder | AIS | Here |
|---|---|---|
| `entities/<area>/` | `*Entity extends Equatable` | `readonly` interfaces, e.g. `TransferResultEntity`, `BankEntity`, `TransactionEntity` |
| `shared/failure.entity.ts` | `*FailedEntity` (one per use case) | **one** `FailureEntity`: status, code, message, detail, requestId, retryAfter, fieldErrors, `outcomeUnknown`, `handledGlobally` |
| `shared/either.ts` | dartz `Either` | `Either<L, R>` with `fold`, plus `foldOrThrow()` for adapters |
| `repositories/` | `PaymentBillingRepository` (one per module) | **one per area**: Wallet, Transfer, Recipient, CardTopup, ScheduledTransfer, Mailbox, Account, Notification, Admin |
| `usecases/<area>/` | `*UseCase.execute(...)` | 57 thin use cases, `execute(request)` returning `Observable<Either<FailureEntity, T>>` |
| `shared/idempotency-key.provider.ts` | - | port for client-generated Idempotency-Keys |

Entities keep the backend's field names but are written independently of the DTOs; the mappers copy fields one by
one, so a renamed backend field fails the type check in `data/` instead of reaching a screen.

## Data (`src/app/data/repositories`, AIS `PaymentBillingRepositoryImpl`)

- `<area>.repository.impl.ts`: `@Injectable()` class extending the domain repository; calls `core/api`.
- `<area>.repository.mapper.ts`: `toXEntity(dto)` functions (AIS does this in `Entity.fromJson`).
- `to-either.ts`: `toEither(mapper)` = `Right(mapper(dto))`, or `Left(FailureEntity)` for an `HttpErrorResponse`
  (built by `toFailureEntity` in `core/errors/http-error.ts`). Any other error is a bug and is re-thrown, so it
  reaches the global error handler instead of being shown as a business failure.
  `withoutTrailingUndefined(...)` keeps the API call's arity (optional parameters stay unset, API defaults apply).

## Composition root (`injection.ts`, AIS `injection.dart`)

`provideDomain()` binds every repository to its implementation and registers every use case with
`useCase(UseCaseClass, Repository)` (`useFactory`, because use cases carry no Angular decorator). It is added in
`app.config.ts`. The admin area is registered by its lazy route instead (`injection.admin.ts` +
`admin.routes.ts`), so the admin repository, use cases and `AdminFacade` stay out of the initial bundle.

Unit tests get the same providers from `src/test-providers.ts` (angular.json `test.options.providersFile`), so a
spec only provides mocks for the `core/api` services it cares about.

## Errors across the layers

`FailureEntity` carries what the screens need to react exactly as before: `outcomeUnknown` (connection dropped
or gateway timeout: re-send with the same Idempotency-Key), `handledGlobally` (the error interceptor already
showed it), `code` / `detail` for business errors. The helpers in `core/errors/http-error.ts`
(`describeHttpError`, `problemOf`, `isHandledGlobally`, `isOutcomeUnknown`) and `ToastService.reportUnlessGlobal`
accept a `FailureEntity` as well as an `HttpErrorResponse`, and `GlobalErrorHandler` treats it like an HTTP
error. Retries, timeouts and token refresh stay in the HTTP interceptors below the API services.

## Inside a feature

```
features/transfer/
├── transfer.component.ts            ← container: UI state in signals, forms, calls the facade
├── scheduled-transfers.component.ts
├── ui/                              ← presentational: input() / model() in, output() out, no services
│   ├── transfer-confirm.component.ts
│   ├── transfer-otp-modal.component.ts
│   └── otp-email-banner.component.ts
├── domain/                          ← screen rules as pure functions over entities (no Angular)
│   ├── transfer-rules.ts            ← needsCode, otpRecoveryFor, isSavedRecipient, ...
│   ├── schedule-time.ts
│   └── initials.ts
└── data-access/                     ← adapters (facades) over use cases, per-user session services
    ├── transfer.facade.ts
    ├── scheduled-transfers.facade.ts
    └── transfer-session.service.ts
```

| Folder | Holds | Rule of thumb |
|---|---|---|
| `<feature>.component.ts` | Container (page) | Owns state and orchestration; the only component that injects facades |
| `ui/` | Presentational components | Inputs, `model()` for values the child edits, outputs for intents; no `inject()` of services |
| `domain/` | Screen rules as pure functions | No Angular imports, no I/O; pass `now` instead of calling `new Date()` inside |
| `data-access/` | Facades (adapters), NgRx store, session services | Injects use cases, never `core/api` |

| Feature | `data-access/` |
|---|---|
| `account` | `AccountFacade` (profile, password, 2FA), `LinkedAccountsFacade` (own aliases) |
| `admin` | `AdminFacade` (provided by the lazy admin route) |
| `dashboard` | `DashboardFacade`, `CardTopupFacade`, `FavoritesFacade`, `CardTopupSessionService` |
| `history` | NgRx store (effects call `ViewTransactionFeedUseCase`) + `HistoryFacade`, `HistoryFilesFacade` |
| `mailbox` | `MailboxFacade` |
| `receipt` | `ReceiptFacade` |
| `transfer` | `TransferFacade`, `ScheduledTransfersFacade`, `TransferSessionService` |
| `shared/notifications` | `NotificationsFacade` |
| `shared/recipient` | `SavedRecipientsFacade` |

`core/state/wallet` (the balance shared by several features) loads through `ViewWalletUseCase` the same way.

## Rules of thumb

- **State that several features read lives in `core/state/`**, not in one of the features.
- **Core never reaches up into a feature.** When core has to trigger feature behaviour, invert it: the feature
  registers with a core service (`SessionCleanupService` for logout).
- **Something used by one feature only stays inside that feature.** Move it to `shared/` only when a second
  feature needs it.
- **Components read state through a facade**; they never dispatch NgRx actions or call use cases directly.
- **The balance is never computed on the client.** After money moves, dispatch `moneyMoved()` and reload.
- **A new backend call** = DTO in `core/models` + method in `core/api` -> entity in `domain/entities` ->
  repository method (domain) + implementation and mapper (data) -> use case -> registration in `injection.ts`
  -> facade method.

## When the rule fires

```
'features/dashboard' must not import from 'features/transfer'
(allowed: core, shared, domain, features/dashboard). See docs/frontend-architecture.md.
```

Fix it by moving the shared piece down a layer, or by inverting the dependency as described above. Do not
disable the rule inline.

## Roadmap

1. A lint rule that `ui/` components do not `inject()` services.
2. The same container / `ui/` split for the next largest components (`history`, `receipt`,
   `scheduled-transfers`) when they are next changed.
3. Move sign-in to the domain as well (an `AuthRepository`) if the session handling is ever reworked.
