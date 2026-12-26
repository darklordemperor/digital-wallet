import { expect, test, type APIRequestContext, type Page, type TestInfo } from '@playwright/test';

/**
 * Page load latency & Core Web Vitals gate across every key screen.
 *
 * Captures TTFB, DOMContentLoaded (DCL), Load, LCP, CLS and time-to-ready (skeleton cleared)
 * for guest, authenticated user, and optional admin routes, printing a summary table and
 * attaching it to the Playwright report.
 */
interface PageLatencyRow {
  screen: string;
  path: string;
  ttfbMs: number;
  dclMs: number;
  loadMs: number;
  lcpMs: number;
  cls: number;
  readyMs: number;
}

const PASSWORD = 'StrongPassword123!';
const BUDGET = {
  ttfbMs: Number(process.env['E2E_BUDGET_TTFB_MS'] ?? 1500),
  lcpMs: Number(process.env['E2E_BUDGET_LCP_MS'] ?? 4000),
  cls: Number(process.env['E2E_BUDGET_CLS'] ?? 0.1),
  readyMs: Number(process.env['E2E_BUDGET_READY_MS'] ?? 5000),
};

async function installVitalsObservers(page: Page): Promise<void> {
  await page.addInitScript(() => {
    const win = window as unknown as {
      __walletVitals?: { lcp: number; cls: number };
    };
    win.__walletVitals = { lcp: 0, cls: 0 };
    try {
      new PerformanceObserver((list) => {
        const entries = list.getEntries();
        const last = entries[entries.length - 1];
        if (last && win.__walletVitals) {
          win.__walletVitals.lcp = Math.round(last.startTime);
        }
      }).observe({ type: 'largest-contentful-paint', buffered: true });
    } catch {
      // Browser without LCP observer support.
    }
    try {
      new PerformanceObserver((list) => {
        for (const entry of list.getEntries()) {
          const shift = entry as PerformanceEntry & { hadRecentInput?: boolean; value?: number };
          if (!shift.hadRecentInput && typeof shift.value === 'number' && win.__walletVitals) {
            win.__walletVitals.cls += shift.value;
          }
        }
      }).observe({ type: 'layout-shift', buffered: true });
    } catch {
      // Browser without CLS observer support.
    }
  });
}

async function measurePage(
  page: Page,
  screen: string,
  path: string,
  waitUntilReady: () => Promise<void>,
): Promise<PageLatencyRow> {
  const started = Date.now();
  await page.goto(path, { waitUntil: 'load' });
  await waitUntilReady();
  const readyMs = Date.now() - started;

  const metrics = await page.evaluate(() => {
    const nav = performance.getEntriesByType('navigation')[0] as
      PerformanceNavigationTiming | undefined;
    const vitals = (window as unknown as { __walletVitals?: { lcp: number; cls: number } })
      .__walletVitals ?? { lcp: 0, cls: 0 };
    return {
      ttfbMs: nav ? Math.max(0, Math.round(nav.responseStart - nav.requestStart)) : 0,
      dclMs: nav ? Math.max(0, Math.round(nav.domContentLoadedEventEnd - nav.startTime)) : 0,
      loadMs: nav ? Math.max(0, Math.round(nav.loadEventEnd - nav.startTime)) : 0,
      lcpMs: vitals.lcp,
      cls: Number(vitals.cls.toFixed(4)),
    };
  });

  const row: PageLatencyRow = { screen, path, ...metrics, readyMs };

  expect(row.ttfbMs, `${screen} TTFB exceeded ${BUDGET.ttfbMs}ms`).toBeLessThanOrEqual(
    BUDGET.ttfbMs,
  );
  expect(row.lcpMs, `${screen} LCP exceeded ${BUDGET.lcpMs}ms`).toBeLessThanOrEqual(BUDGET.lcpMs);
  expect(row.cls, `${screen} CLS exceeded ${BUDGET.cls}`).toBeLessThanOrEqual(BUDGET.cls);
  expect(row.readyMs, `${screen} ready time exceeded ${BUDGET.readyMs}ms`).toBeLessThanOrEqual(
    BUDGET.readyMs,
  );

  return row;
}

function formatSummaryTable(rows: readonly PageLatencyRow[]): string {
  const header =
    '| Screen | Path | TTFB (ms) | DCL (ms) | Load (ms) | LCP (ms) | CLS | Ready (ms) |';
  const divider = '| --- | --- | ---: | ---: | ---: | ---: | ---: | ---: |';
  const body = rows.map(
    (r) =>
      `| ${r.screen} | ${r.path} | ${r.ttfbMs} | ${r.dclMs} | ${r.loadMs} | ${r.lcpMs} | ${r.cls} | ${r.readyMs} |`,
  );
  return [header, divider, ...body].join('\n');
}

async function reportSummary(testInfo: TestInfo, rows: readonly PageLatencyRow[]): Promise<void> {
  const table = formatSummaryTable(rows);
  console.log(`\n[latency] Page Load & Core Web Vitals Summary\n${table}\n`);
  await testInfo.attach('page-latency-summary.md', {
    body: Buffer.from(table, 'utf8'),
    contentType: 'text/markdown',
  });
}

async function registerViaApi(request: APIRequestContext, prefix: string): Promise<string> {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
  const email = `${prefix}-${suffix}@example.com`;
  const res = await request.post('/api/v1/auth/register', {
    data: { email, password: PASSWORD, fullName: `Latency ${prefix}` },
  });
  expect(res.status()).toBe(201);
  return email;
}

async function login(page: Page, email: string, password: string): Promise<void> {
  await page.goto('/auth/login');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: /sign in/i }).click();
  await expect(page).toHaveURL(/\/(dashboard|admin)$/);
}

test.describe('Page load latency & Core Web Vitals', () => {
  test('guest screens: login and register', async ({ page }, testInfo) => {
    await installVitalsObservers(page);
    const rows: PageLatencyRow[] = [];

    rows.push(
      await measurePage(page, 'Login', '/auth/login', async () => {
        await expect(page.getByRole('button', { name: /sign in/i })).toBeVisible();
      }),
    );

    rows.push(
      await measurePage(page, 'Register', '/auth/register', async () => {
        await expect(page.getByRole('button', { name: /create account/i })).toBeVisible();
      }),
    );

    await reportSummary(testInfo, rows);
  });

  test('authenticated user screens: dashboard, transfer, history, mailbox, account', async ({
    page,
    request,
  }, testInfo) => {
    await installVitalsObservers(page);
    const email = await registerViaApi(request, 'latency-user');
    await login(page, email, PASSWORD);

    const rows: PageLatencyRow[] = [];

    rows.push(
      await measurePage(page, 'Dashboard', '/dashboard', async () => {
        await expect(page.getByText('0.00 THB')).toBeVisible();
      }),
    );

    rows.push(
      await measurePage(page, 'Transfer', '/transfer', async () => {
        await expect(page.getByRole('button', { name: /review transfer/i })).toBeVisible();
      }),
    );

    rows.push(
      await measurePage(page, 'History', '/history', async () => {
        await expect(page.getByRole('heading', { name: /transaction history/i })).toBeVisible();
      }),
    );

    rows.push(
      await measurePage(page, 'Mailbox', '/mailbox', async () => {
        await expect(page.getByRole('heading', { name: /mock mailbox/i })).toBeVisible();
      }),
    );

    rows.push(
      await measurePage(page, 'Account', '/account', async () => {
        await expect(page.getByRole('heading').first()).toBeVisible();
      }),
    );

    await reportSummary(testInfo, rows);
  });

  test('admin backoffice screen', async ({ page }, testInfo) => {
    const email = process.env['E2E_ADMIN_EMAIL'];
    const password = process.env['E2E_ADMIN_PASSWORD'];
    test.skip(
      !email || !password,
      'Set E2E_ADMIN_EMAIL and E2E_ADMIN_PASSWORD to measure the admin backoffice.',
    );

    await installVitalsObservers(page);
    await login(page, email!, password!);

    const rows: PageLatencyRow[] = [
      await measurePage(page, 'Admin', '/admin', async () => {
        await expect(page.getByRole('heading', { name: /wallets/i })).toBeVisible();
      }),
    ];

    await reportSummary(testInfo, rows);
  });
});
