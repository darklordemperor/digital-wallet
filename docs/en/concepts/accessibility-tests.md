# Automated accessibility checks with axe

**English** · [ภาษาไทย](../../th/concepts/accessibility-tests.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Browser and performance testing

## How can a working screen still be difficult to use?

A successful click does not tell us whether controls have usable names or whether a form is understandable with assistive technology. The project runs axe on rendered screens and classifies its findings by impact.

```mermaid
flowchart TD
    N0["Playwright reaches screen"] --> N1["Run selected axe checks"] --> N2["Classify impact"]
    N2 --> N3["Serious or critical"] --> N4["Fail test"]
    N2 --> N5["Minor or moderate"] --> N6["Log for review"]
```

## How the wallet implements it

[accessibility.spec.ts · L11–12](../../../frontend/e2e/accessibility.spec.ts#L11-L12)

```typescript
const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'];
const BLOCKING = new Set(['serious', 'critical']);
```

These tags select rules associated with WCAG 2.0 and 2.1 levels A and AA. The blocking set defines which reported impacts fail this project’s automatic check.

[accessibility.spec.ts · L15–24](../../../frontend/e2e/accessibility.spec.ts#L15-L24)

```typescript
async function expectAccessible(page: Page, screen: string): Promise<void> {
  const results = await new AxeBuilder({ page }).withTags(WCAG_TAGS).analyze();
  const blocking = results.violations.filter((v) => BLOCKING.has(v.impact ?? ''));
  const nonBlocking = results.violations.filter((v) => !BLOCKING.has(v.impact ?? ''));
  if (nonBlocking.length > 0) {
    console.log(
      `[a11y] ${screen}: ${nonBlocking.length} minor/moderate finding(s): ` +
        nonBlocking.map((v) => `${v.id} (${v.nodes.length})`).join(', '),
    );
  }
```

The helper scans the page in its current state and separates findings. The [final assertion](../../../frontend/e2e/accessibility.spec.ts#L35-L38) expects an empty blocking list. An unvisited dialog or a conditional admin screen may receive no scan.

## What to check

Read [the admin prerequisites](../../../frontend/e2e/accessibility.spec.ts#L4-L10). Check keyboard navigation, focus after a dialog closes and meaningful screen reader announcements manually. Passing the automated checks alone cannot establish full accessibility.

---

Previous · [Playwright browser tests](playwright.md) · Next · [k6 load testing](k6.md)
