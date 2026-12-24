# Playwright browser tests

**English** · [ภาษาไทย](../../th/concepts/playwright.md) · [Languages](../../../README.md)

[README](../../../README.en.md#testing-and-continuous-integration) · [Guide](../concepts.md#testing-and-continuous-integration) · Browser and performance testing

## Can a customer actually reach and use the dashboard on a narrow screen?

A component test can check a value while a layout still pushes an important control off screen. Playwright runs a browser against the application. The CI job targets the Compose frontend at port 8088 through the same proxy used for API requests.

```mermaid
flowchart TD
    N0["Playwright"] --> N1["Chromium"] --> N2["Frontend proxy"] --> N3["Application services"]
    N1 --> N4["Check navigation and layout"]
```

## How the wallet implements it

[playwright.config.ts · L3–19](../../../frontend/playwright.config.ts#L3-L19)

```typescript
export default defineConfig({
  testDir: './e2e',
  fullyParallel: true,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 2 : 0,
  reporter: 'html',
  use: {
    baseURL: process.env['PLAYWRIGHT_BASE_URL'] ?? 'http://localhost:4200',
    trace: 'on-first-retry',
  },
  projects: [
    {
      name: 'chromium',
      use: { ...devices['Desktop Chrome'] },
    },
  ],
});
```

The configured project uses Chromium. The local default is port 4200 unless overridden. CI allows two retries and collects a trace on the first retry. A retry can reveal timing problems, so inspect the first failure even if a later attempt passes.

[wallet-phase1.spec.ts · L129–136](../../../frontend/e2e/wallet-phase1.spec.ts#L129-L136)

```typescript
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByRole('navigation', { name: /mobile navigation/i })).toBeVisible();

  const hasHorizontalOverflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(hasHorizontalOverflow).toBe(false);
});
```

The mobile scenario waits for the dashboard, locates the navigation by its accessible role and compares document width with viewport width. A wider document would force horizontal scrolling.

## What to check

Check [the E2E workflow](../../../.github/workflows/e2e.yml#L28-L32) before reproducing a failure. From `frontend/`, `npm run e2e` expects a running application and creates test data. Use a disposable test environment.

---

Previous · [Angular TestBed and Vitest](vitest.md) · Next · [Automated accessibility checks with axe](accessibility-tests.md)
