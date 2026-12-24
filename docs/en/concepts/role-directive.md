# Structural directives and effects

**English** · [ภาษาไทย](../../th/concepts/role-directive.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Forms and component communication

## Why do administrators and customers see different navigation links?

A structural directive decides whether a portion of the template exists. The wallet applies its role directive to groups of navigation links. A change in the signed-in role can remove one group and create another without duplicating the role comparison in every link.

```mermaid
flowchart TD
    N0["Role signal"] --> N1["Directive effect"]
    N2["Allowed roles input"] --> N1
    N1 --> N3["Allowed"] --> N4["Create embedded view once"]
    N1 --> N5["Disallowed"] --> N6["Clear existing view"]
```

## How the wallet implements it

[app-shell.component.ts · L56–63](../../../frontend/src/app/layout/app-shell.component.ts#L56-L63)

```typescript
<!-- Desktop & Tablet Navigation (>= md) -->
<nav
  class="hidden md:flex items-center gap-1"
  aria-label="Main navigation"
  i18n-aria-label="@@app-shell.main-navigation"
>
  <ng-container *appHasRole="'ADMIN'">
    <a
```

The shell places the role requirement on a template container. Angular supplies the directive with the template and a location where it can create a view. The [customer branch](../../../frontend/src/app/layout/app-shell.component.ts#L105-L109) uses the same directive.

[has-role.directive.ts · L21–35](../../../frontend/src/app/shared/directives/has-role.directive.ts#L21-L35)

```typescript
constructor() {
  effect(() => {
    const wanted = this.appHasRole();
    const allowed: readonly UserRole[] = Array.isArray(wanted) ? wanted : [wanted as UserRole];
    const role = this.auth.role();
    const show = role !== null && allowed.includes(role);
    if (show && !this.rendered) {
      this.container.createEmbeddedView(this.template);
      this.rendered = true;
    } else if (!show && this.rendered) {
      this.container.clear();
      this.rendered = false;
    }
  });
}
```

The effect reads the allowed roles and the current role. It creates the view only on a transition to visible and clears it on a transition to hidden. The rendered flag avoids creating duplicate views when the result stays true.

## What to check

Compare a hidden link with a [route guard](route-guards.md). The directive controls rendered content. The router decides navigation, and Spring decides whether a protected request is authorized.

---

Previous · [Signal inputs, outputs and two-way binding](component-bindings.md) · Next · [HttpClient query parameters](http-client.md)
