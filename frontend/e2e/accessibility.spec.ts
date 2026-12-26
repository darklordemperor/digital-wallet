import AxeBuilder from '@axe-core/playwright';
import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

/**
 * Accessibility gate: every key screen must have zero `serious` / `critical` axe violations
 * against WCAG 2.1 A/AA. Minor/moderate findings are printed but do not fail the run.
 *
 * Admin screens run only when E2E_ADMIN_EMAIL / E2E_ADMIN_PASSWORD are set
 * (the dev profile seeds admin@wallet.demo; the containerized stack has no admin).
 */
const WCAG_TAGS = ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa'];
const BLOCKING = new Set(['serious', 'critical']);
const PASSWORD = 'StrongPassword123!';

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
  const report = blocking
    .map(
      (v) =>
        `${v.impact} ${v.id}: ${v.help}\n` +
        v.nodes
          .slice(0, 5)
          .map((n) => `    ${n.target.join(' ')} -> ${n.failureSummary?.split('\n').join(' ')}`)
          .join('\n'),
    )
    .join('\n');
  expect(
    blocking.map((v) => v.id),
    `${screen} has serious/critical a11y violations:\n${report}`,
  ).toEqual([]);
}

async function registerViaApi(request: APIRequestContext, prefix: string) {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
  const email = `${prefix}-${suffix}@example.com`;
  const res = await request.post('/api/v1/auth/register', {
    data: { email, password: PASSWORD, fullName: `A11y ${prefix}` },
  });
  expect(res.status()).toBe(201);
  return { email, token: (await res.json()).accessToken as string };
}

async function login(page: Page, email: string, password: string): Promise<void> {
  await page.goto('/auth/login');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: /sign in/i }).click();
}

test.describe('Accessibility (axe, WCAG 2.1 AA)', () => {
  test('guest screens: login and register', async ({ page }) => {
    await page.goto('/auth/login');
    await expect(page.getByRole('button', { name: /sign in/i })).toBeVisible();
    await expectAccessible(page, 'login');

    await page.goto('/auth/register');
    await expect(page.getByRole('button', { name: /create account/i })).toBeVisible();
    await expectAccessible(page, 'register');
    await page.goto('/auth/forgot');
    await expect(page.getByLabel('Email address')).toBeVisible();
    await expectAccessible(page, 'forgotten password');
  });

  test('user screens: dashboard, transfer confirm + OTP modal, history, account', async ({
    page,
    request,
  }) => {
    const recipient = await registerViaApi(request, 'a11y-recipient');
    const account = String(Date.now()).slice(-10).padStart(10, '2');
    const alias = await request.post('/api/v1/me/aliases', {
      headers: { Authorization: `Bearer ${recipient.token}` },
      data: { type: 'BANK_ACCOUNT', bankCode: '014', value: account },
    });
    expect(alias.status()).toBe(201);
    const sender = await registerViaApi(request, 'a11y-sender');

    await login(page, sender.email, PASSWORD);
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByText('0.00 THB')).toBeVisible();
    await expectAccessible(page, 'dashboard');

    await page.getByLabel('Amount (THB)').fill('500');
    await page.getByRole('button', { name: /top up now/i }).click();
    await expect(page.getByText(/credited 500\.00 thb/i)).toBeVisible();

    await page.goto('/transfer');
    await expect(page.getByRole('button', { name: /review transfer/i })).toBeVisible();
    await expectAccessible(page, 'transfer form');

    await page.getByRole('button', { name: 'Select bank' }).click();
    await page.getByRole('option', { name: 'Siam Commercial Bank' }).click();
    await page.getByLabel('Account number').fill(account);
    await page.getByLabel('Amount (THB)').fill('100');
    await page.getByRole('button', { name: /review transfer/i }).click();
    await expect(page.getByRole('heading', { name: /confirm transfer details/i })).toBeVisible();
    await expectAccessible(page, 'transfer confirm');

    await page.getByRole('button', { name: 'Confirm', exact: true }).click();
    await expect(page.getByTestId('otp-box')).toBeVisible();
    await expectAccessible(page, 'transfer OTP modal');

    await page.goto('/history');
    await expect(page.getByRole('heading', { name: /transaction history/i })).toBeVisible();
    await expectAccessible(page, 'history');

    await page.goto('/account');
    await expect(page.getByRole('heading').first()).toBeVisible();
    await expectAccessible(page, 'account');
  });

  test('admin backoffice', async ({ page }) => {
    const email = process.env['E2E_ADMIN_EMAIL'];
    const password = process.env['E2E_ADMIN_PASSWORD'];
    test.skip(
      !email || !password,
      'Set E2E_ADMIN_EMAIL and E2E_ADMIN_PASSWORD to check admin screens',
    );

    await login(page, email!, password!);
    await expect(page).toHaveURL(/\/admin/);
    await expect(page.getByRole('heading', { name: /ledger reconciliation/i })).toBeVisible();
    await expectAccessible(page, 'admin');
  });
});
