# Translation extraction and XLIFF checks

**English** · [ภาษาไทย](../../th/concepts/translation-workflow.md) · [Languages](../../../README.md)

[README](../../../README.en.md#angular-frontend) · [Guide](../concepts.md#angular-frontend) · Localization and presentation

## How does a new English label reach the Thai build?

The project maintains Thai translations in a dictionary keyed by message ID. Angular extracts the source messages. A repository script combines the extracted units with that dictionary and writes the Thai XLIFF consumed by the build.

```mermaid
flowchart TD
    N0["Template markers"] --> N1["Extract messages.xlf"] --> N2["Match message IDs"]
    N3["Thai dictionary"] --> N2 --> N4["Restore placeholders"] --> N5["Check missing and stale entries"] --> N6["Write Thai XLIFF"]
```

## How the wallet implements it

[build-th-xlf.mjs · L21–29](../../../frontend/scripts/build-th-xlf.mjs#L21-L29)

```javascript
// {INTERPOLATION}, {ICU}, {START_TAG_SPAN}… in th.json stand for the source's <x id="…"/> placeholders.
const placeholders = Object.fromEntries(
  [...body.matchAll(/<x id="([^"]+)"[^>]*\/>/g)].map((m) => [m[1], m[0]]),
);
const target = escape(thai).replace(
  /\{([A-Za-z][A-Za-z0-9_]*)\}/g,
  (token, name) => placeholders[name] ?? token,
);
return `<trans-unit id="${id}"${attrs}>${body}</source>\n        <target state="translated">${target}</target>`;
```

A message may contain an interpolated value or markup. The script maps placeholder names to the source XML elements and puts the corresponding elements back into the translated text. Translators can place a value where Thai word order requires it.

[build-th-xlf.mjs · L32–39](../../../frontend/scripts/build-th-xlf.mjs#L32-L39)

```javascript
const stale = Object.keys(dictionary).filter((id) => !ids.has(id));
if (missing.length || stale.length) {
  if (missing.length) console.error(`Missing Thai translations: ${missing.join(', ')}`);
  if (stale.length) console.error(`Entries in th.json no longer used: ${stale.join(', ')}`);
  process.exit(1);
}
writeFileSync('src/locale/messages.th.xlf', output);
console.log(`messages.th.xlf: ${ids.size} messages translated`);
```

The script rejects missing translations and dictionary entries that no longer match extracted IDs. This makes deleting or renaming a marker visible during regeneration. A passing ID check cannot guarantee that the translated wording is clear.

## What to check

After changing a marker, run `npm run i18n:th` in `frontend/` and review the generated changes. The [script definition](../../../frontend/package.json#L17) runs extraction first. The regular production build uses the existing translation file.

---

Previous · [Angular i18n and localized builds](angular-i18n.md) · Next · [Language selection and URL handling](language-switching.md)
