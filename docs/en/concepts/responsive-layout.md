# Responsive navigation with Tailwind

**English** · [ภาษาไทย](../../th/concepts/responsive-layout.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Responsive design and accessibility

## Why is navigation at the top on desktop and at the bottom on a phone?

The shell declares two navigation regions. Tailwind breakpoint classes choose which is visible. The router and the active account stay the same as the viewport changes. No separate mobile application is involved.

```mermaid
flowchart TD
    N0["Shared application shell"] --> N1["Viewport below md"] --> N2["Bottom navigation"]
    N0 --> N3["Viewport at md or wider"] --> N4["Header navigation"]
    N2 --> N5["Same child outlet"]
    N4 --> N5
```

## How the wallet implements it

[app-shell.component.ts · L56–61](../../../frontend/src/app/layout/app-shell.component.ts#L56-L61)

```typescript
<!-- Desktop & Tablet Navigation (>= md) -->
<nav
  class="hidden md:flex items-center gap-1"
  aria-label="Main navigation"
  i18n-aria-label="@@app-shell.main-navigation"
>
```

The header navigation starts hidden and switches to a flex layout at the medium breakpoint. An accessible name identifies it as the main navigation. The template applies role checks inside the navigation area.

[app-shell.component.ts · L266–271](../../../frontend/src/app/layout/app-shell.component.ts#L266-L271)

```typescript
<!-- Mobile Bottom Navigation (< md) -->
<nav
  aria-label="Mobile navigation"
  i18n-aria-label="@@app-shell.mobile-navigation"
  class="md:hidden fixed bottom-0 inset-x-0 z-30 bg-white/95 backdrop-blur-md border-t border-slate-200 shadow-[0_-4px_16px_rgba(15,23,42,0.06)] pb-[env(safe-area-inset-bottom)]"
>
```

The mobile region uses the inverse visibility rule. It stays fixed to the bottom and includes the device safe-area inset. The [main content](../../../frontend/src/app/layout/app-shell.component.ts#L227-L231) uses extra bottom padding on small screens so controls can remain reachable above the navigation.

## What to check

Resize across the breakpoint while staying on the same route. Check visible links, keyboard focus and the last item on a long page. See [the mobile navigation test](../../../frontend/e2e/wallet-phase1.spec.ts#L129-L135) for the overflow assertion.

---

Previous · [Custom pipes and THB formatting](currency-pipe.md) · Next · [Responsive tables and transaction cards](responsive-history.md)
