# Language selection and URL handling

**English** · [ภาษาไทย](../../th/concepts/language-switching.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Localization and presentation

## Does switching language keep the current receipt open?

The language switcher loads the other build at the equivalent path. A receipt ID is part of the path, so the new application can request the receipt again. In-memory page state, query parameters and URL fragments have different lifetimes.

```mermaid
flowchart TD
    N0["Current route"] --> N1["Read pathname"] --> N2["Remove existing Thai prefix"] --> N3["Apply selected prefix"] --> N4["Load other build"]
    N5["Remembered preference"] --> N6["Startup check"] --> N7["Redirect at most once with session storage"]
```

## How the wallet implements it

[locale.service.ts · L17–25](../../../frontend/src/app/core/i18n/locale.service.ts#L17-L25)

```typescript
private readonly win = inject(BROWSER_WINDOW);
readonly current: AppLanguage = inject(LOCALE_ID).toLowerCase().startsWith('th') ? 'th' : 'en';

switchTo(language: AppLanguage): void {
  this.remember(language);
  if (language !== this.current) {
    this.win?.location.assign(this.urlFor(language));
  }
}
```

The service identifies the active language from LOCALE_ID and remembers the selected language. A different language causes a full document navigation. Unsaved edits held only in component memory can disappear.

[locale.service.ts · L28–42](../../../frontend/src/app/core/i18n/locale.service.ts#L28-L42)

```typescript
restorePreference(): void {
  const preferred = this.read();
  const session = this.sessionStorage();
  if (!preferred || preferred === this.current || session?.getItem(REDIRECT_GUARD)) {
    return;
  }
  session?.setItem(REDIRECT_GUARD, '1');
  this.win?.location.replace(this.urlFor(preferred));
}

urlFor(language: AppLanguage): string {
  const path = this.win?.location.pathname ?? '/';
  const route = path.replace(/^\/th(?=\/|$)/, '') || '/';
  return language === 'th' ? `/th${route === '/' ? '/' : route}` : route;
}
```

The startup check compares the remembered preference with the current build. A session-storage flag guards against repeating the startup redirect. Building the URL from pathname preserves the receipt path and leaves out query strings and fragments.

## What to check

Read [the locale tests](../../../frontend/src/app/core/i18n/locale.service.spec.ts#L21-L38). For example, /th/history becomes /history. Compare [the receipt browser test](../../../frontend/e2e/i18n.spec.ts#L126-L136) with [in-memory transfer drafts](transfer-draft.md) before assuming all state survives a language change.

---

Previous · [Translation extraction and XLIFF checks](translation-workflow.md) · Next · [Custom pipes and THB formatting](currency-pipe.md)
