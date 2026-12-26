# Angular i18n and localized builds

**English** · [ภาษาไทย](../../th/concepts/angular-i18n.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Localization and presentation

## Why are the English and Thai wallets served from different paths?

The build produces localized application files. English is served from the root. Thai is under /th/. Angular uses message identifiers to associate a marked template with its translated text, so both versions share the same application logic.

```mermaid
flowchart TD
    N0["Marked English templates"] --> N1["Extract messages"] --> N2["Thai translations"] --> N3["Localized build"]
    N3 --> N4["English at root"]
    N3 --> N5["Thai under /th/"]
```

## How the wallet implements it

[angular.json · L120–131](../../../frontend/angular.json#L120-L131)

```json
"i18n": {
  "sourceLocale": {
    "code": "en-US",
    "subPath": ""
  },
  "locales": {
    "th": {
      "translation": "src/locale/messages.th.xlf",
      "subPath": "th"
    }
  }
}
```

The locale configuration names en-US as the source and identifies the Thai XLIFF file. The [production settings](../../../frontend/angular.json#L57-L59) enable localization and treat missing translations as errors.

[messages.th.xlf · L1757–1761](../../../frontend/src/locale/messages.th.xlf#L1757-L1761)

```xml
<trans-unit id="login.enter-a-valid-email-address" datatype="html">
  <source> Enter a valid email address. </source>
  <target state="translated">กรุณากรอกอีเมลให้ถูกต้อง</target>
  <context-group purpose="location">
    <context context-type="sourcefile">src/app/features/auth/forgot-password.component.ts</context>
```

The translation unit pairs the original email validation text with its Thai target. Its identifier matches the [login template](../../../frontend/src/app/features/auth/login.component.ts#L150-L154). The condition deciding whether to show the message is the same in both builds.

## What to check

Compare /auth/login and /th/auth/login on the built nginx frontend. Submit an empty form in each language. The browser should show a localized validation message, and the document language should match the selected build.

---

Previous · [NgRx DevTools and state masking](ngrx-devtools.md) · Next · [Translation extraction and XLIFF checks](translation-workflow.md)
