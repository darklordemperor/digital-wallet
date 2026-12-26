# Standalone components and bootstrap

**English** · [ภาษาไทย](../../th/concepts/angular-bootstrap.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Angular startup and routing

## What runs before the first wallet screen appears?

A browser loads the Angular build for the selected language. The entry point starts the root component with one set of application providers. A standalone component declares the template dependencies it needs directly in its imports.

```mermaid
flowchart TD
    N0["Browser loads main"] --> N1["bootstrapApplication"]
    N2["App configuration"] --> N1 --> N3["Root App"]
    N3 --> N4["Router outlet"]
    N3 --> N5["Toast host"]
    N3 --> N6["Idle warning"]
```

## How the wallet implements it

[main.ts · L1–5](../../../frontend/src/main.ts#L1-L5)

```typescript
import { bootstrapApplication } from '@angular/platform-browser';
import { appConfig } from './app/app.config';
import { App } from './app/app';

bootstrapApplication(App, appConfig).catch((err) => console.error(err));
```

The entry point passes App and appConfig together. The [application providers](../../../frontend/src/app/app.config.ts#L28-L45) register routing, HTTP, domain services and NgRx. The initializer also checks the remembered language during startup.

[app.ts · L6–13](../../../frontend/src/app/app.ts#L6-L13)

```typescript
@Component({
  selector: 'app-root',
  imports: [RouterOutlet, ToastHostComponent, IdleWarningComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './app.html',
  styleUrl: './app.scss',
})
export class App {}
```

The root component imports the router outlet, toast host and idle warning. Its [template](../../../frontend/src/app/app.html#L1-L3) places them side by side. A route change can replace the active page while the global message host stays mounted.

## What to check

Trace a login error from the [HTTP error handler](http-errors.md) to the toast host. A screen can use the shared host without declaring another one in each feature.

---

Previous · [Point-in-time recovery](pitr.md) · Next · [Nested routes and router outlets](angular-routing.md)
