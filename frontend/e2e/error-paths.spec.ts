import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

/**
 * Error paths the happy-path suite never sees. Real backend for sign-in; individual API calls are replaced with
 * Playwright route mocks to produce 500 / 429 / 403 / 423 / offline deterministically.
 */
const PASSWORD = 'StrongPassword123!';

async function signedIn(page: Page): Promise<void> {
  const email = `e2e-errors-${Date.now()}-${Math.floor(Math.random() * 10000)}@example.com`;
  const res = await page.request.post('/api/v1/auth/register', {
    data: { email, password: PASSWORD, fullName: 'Error Paths' },
  });
  expect(res.status()).toBe(201);
  await page.goto('/auth/login');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(PASSWORD);
  await page.getByRole('button', { name: /sign in/i }).click();
  await expect(page).toHaveURL(/\/dashboard$/);
  await expect(page.getByText('0.00 THB')).toBeVisible();
}

function problem(status: number, code: string, extra: Record<string, unknown> = {}) {
  return {
    status,
    contentType: 'application/problem+json',
    body: JSON.stringify({ status, code, detail: `Server says ${code}`, ...extra }),
  };
}

async function expectNoSeriousA11yViolations(page: Page): Promise<void> {
  const results = await new AxeBuilder({ page }).withTags(['wcag2a', 'wcag2aa']).analyze();
  const blocking = results.violations.filter(
    (v) => v.impact === 'serious' || v.impact === 'critical',
  );
  expect(blocking.map((v) => v.id)).toEqual([]);
}

test.describe('Error paths', () => {
  test('a 500 shows a toast with the requestId to quote, and the page stays usable', async ({
    page,
  }) => {
    await signedIn(page);
    await page.route('**/api/v1/transactions/feed?*', (route) =>
      route.fulfill(problem(500, 'INTERNAL_ERROR', { requestId: 'e2e-req-500' })),
    );

    await page.goto('/history');

    const toast = page.getByTestId('error-toast');
    await expect(toast).toContainText('Something went wrong on our side');
    await expect(toast).toContainText('e2e-req-500');
    await expectNoSeriousA11yViolations(page);
    await toast.getByRole('button', { name: 'Dismiss message' }).click();
    await expect(toast).toHaveCount(0);
  });

  test('a 429 starts a visible countdown from Retry-After', async ({ page }) => {
    await signedIn(page);
    await page.route('**/api/v1/topups', (route) =>
      route.fulfill({ ...problem(429, 'RATE_LIMITED'), headers: { 'Retry-After': '42' } }),
    );

    await page.getByLabel('Amount (THB)').fill('100');
    await page.getByRole('button', { name: /top up now/i }).click();

    await expect(page.getByTestId('rate-limit-banner')).toContainText(/Try again in (4[0-2]) s/);
  });

  test('a 403 FORBIDDEN is reported; a business 422 is shown inline by the form', async ({
    page,
  }) => {
    await signedIn(page);
    await page.route('**/api/v1/mailbox?*', (route) => route.fulfill(problem(403, 'FORBIDDEN')));
    await page.goto('/mailbox');
    await expect(page.getByTestId('error-toast')).toContainText('You do not have access');

    await page.goto('/dashboard');
    await page.route('**/api/v1/topups', (route) => route.fulfill(problem(422, 'WALLET_FROZEN')));
    await page.getByLabel('Amount (THB)').fill('100');
    await page.getByRole('button', { name: /top up now/i }).click();
    await expect(page.getByText('Server says WALLET_FROZEN')).toBeVisible();
  });

  test('a locked account shows the catalogued message on the login page', async ({ page }) => {
    await page.route('**/api/v1/auth/login', (route) =>
      route.fulfill({ ...problem(423, 'ACCOUNT_LOCKED'), headers: { 'Retry-After': '900' } }),
    );
    await page.goto('/auth/login');
    await page.getByLabel('Email address').fill('locked@example.com');
    await page.getByLabel('Password').fill(PASSWORD);
    await page.getByRole('button', { name: /sign in/i }).click();

    await expect(page.getByText('Too many failed attempts')).toBeVisible();
  });

  test('going offline shows a banner and a top-up reports an unknown result, never a double credit', async ({
    page,
    context,
  }) => {
    await signedIn(page);
    await context.setOffline(true);

    await page.getByLabel('Amount (THB)').fill('100');
    await page.getByRole('button', { name: /top up now/i }).click();

    await expect(page.getByTestId('offline-banner')).toBeVisible();
    await expect(page.getByText(/could not confirm the top-up/i)).toBeVisible();

    // Back online: pressing again with the same key credits exactly once.
    await context.setOffline(false);
    await page.getByRole('button', { name: /top up now/i }).click();
    await expect(page.getByText(/credited 100\.00 thb/i)).toBeVisible();
    await expect(page.getByTestId('offline-banner')).toHaveCount(0);
    await expect(page.getByText('100.00 THB').first()).toBeVisible();
  });
});
