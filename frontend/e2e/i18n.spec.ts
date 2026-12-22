import { APIRequestContext, expect, test } from '@playwright/test';

/**
 * Thai build (/th/) end to end: Login -> Transfer -> Receipt in Thai, switch back to English on the same
 * route, and no horizontal overflow on a phone-sized screen. Needs the production build (nginx stack on
 * :8088); the dev server serves English only, so the suite skips itself there.
 */
const password = 'StrongPassword123!';

async function thaiBuildAvailable(request: APIRequestContext): Promise<boolean> {
  const res = await request.get('/th/');
  return res.ok() && (await res.text()).includes('lang="th"');
}

async function seed(request: APIRequestContext) {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
  const recipient = await request.post('/api/v1/auth/register', {
    data: { email: `i18n-recipient-${suffix}@example.com`, password, fullName: 'Recipient Thai' },
  });
  expect(recipient.status()).toBe(201);
  // Random digits: tests run in parallel and an account can be linked only once.
  const account = Array.from({ length: 10 }, () => Math.floor(Math.random() * 10)).join('');
  const alias = await request.post('/api/v1/me/aliases', {
    headers: { Authorization: `Bearer ${(await recipient.json()).accessToken}` },
    data: { type: 'BANK_ACCOUNT', bankCode: '014', value: account },
  });
  expect(alias.status()).toBe(201);

  const senderEmail = `i18n-sender-${suffix}@example.com`;
  const sender = await request.post('/api/v1/auth/register', {
    data: { email: senderEmail, password, fullName: 'Sender Thai' },
  });
  expect(sender.status()).toBe(201);
  const topup = await request.post('/api/v1/topups', {
    headers: {
      Authorization: `Bearer ${(await sender.json()).accessToken}`,
      'Idempotency-Key': `i18n-${suffix}`,
    },
    data: { amount: 500 },
  });
  expect(topup.ok()).toBe(true);
  return { senderEmail, account };
}

test.describe('Thai and English builds', () => {
  test.beforeEach(async ({ request }) => {
    test.skip(
      !(await thaiBuildAvailable(request)),
      'Thai build is only served by the production stack',
    );
  });

  test('both locales use fresh style nonces and share security headers with bundles', async ({
    page,
    request,
  }) => {
    await page.addInitScript(() => {
      document.addEventListener('securitypolicyviolation', (event) => {
        document.documentElement.dataset['blockedDirective'] = event.effectiveDirective;
      });
    });
    const nonces = new Set<string>();
    for (const path of ['/auth/login', '/th/auth/login', '/auth/login']) {
      const response = await page.goto(path);
      if (!response) throw new Error(`No document response for ${path}`);
      const headers = response.headers();
      const policy = headers['content-security-policy'];
      expect(policy).not.toContain('unsafe-inline');
      const nonce = policy.match(/'nonce-([a-f0-9]{32})'/)?.[1];
      if (!nonce) throw new Error(`Missing CSP style nonce for ${path}`);
      nonces.add(nonce);
      expect(headers['cache-control']).toContain('no-store');
      expect(headers['cross-origin-embedder-policy']).toBe('require-corp');
      expect(headers['cross-origin-opener-policy']).toBe('same-origin');
      await expect(page.locator('input[type=password]')).toBeVisible();
      const styles = await page.locator('style').evaluateAll((nodes) => nodes.map((n) => n.nonce));
      expect(styles.length).toBeGreaterThan(0);
      expect(styles.every((value) => value === nonce)).toBe(true);
      expect(await page.locator('html').getAttribute('data-blocked-directive')).toBeNull();
      const script = await page
        .locator('script[src*="main-"]')
        .evaluate((node: HTMLScriptElement) => node.src);
      const bundle = await request.get(script);
      expect(bundle.ok()).toBe(true);
      expect(bundle.headers()['cache-control']).toContain('immutable');
      expect(bundle.headers()['permissions-policy']).toContain('camera=()');
      expect(bundle.headers()['cross-origin-embedder-policy']).toBe('require-corp');
      expect(bundle.headers()['cross-origin-resource-policy']).toBe('same-origin');
    }
    expect(nonces.size).toBe(3);
  });

  test('login, transfer and receipt in Thai, then the same receipt in English', async ({
    page,
    request,
  }) => {
    const { senderEmail, account } = await seed(request);

    await page.goto('/th/auth/login');
    await expect(page.locator('html')).toHaveAttribute('lang', 'th');
    await expect(page.getByRole('heading', { name: 'ยินดีต้อนรับกลับ' })).toBeVisible();
    await page.getByLabel('อีเมล').fill(senderEmail);
    await page.getByLabel('รหัสผ่าน').fill(password);
    await page.getByRole('button', { name: 'เข้าสู่ระบบ', exact: true }).click();

    await expect(page).toHaveURL(/\/th\/dashboard$/);
    await expect(page.getByText('ยอดเงินที่ใช้ได้')).toBeVisible();

    await page.goto('/th/transfer');
    await expect(page.getByRole('heading', { name: 'โอนเงิน', exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'เลือกธนาคาร' }).click();
    await page.getByRole('option', { name: 'Siam Commercial Bank' }).click();
    await page.getByLabel('เลขบัญชี').fill(account);
    await page.getByLabel('จำนวนเงิน (THB)').fill('120');
    await page.getByRole('button', { name: 'ตรวจสอบการโอน' }).click();

    await expect(page.getByRole('heading', { name: 'ยืนยันรายละเอียดการโอน' })).toBeVisible();
    await page.getByRole('button', { name: 'ยืนยัน', exact: true }).click();
    await page.getByRole('button', { name: 'ดูอีเมลจำลอง' }).click();
    const mail = await page.getByTestId('mock-email').innerText();
    const code = /one-time code is (\d{6})/.exec(mail)?.[1];
    expect(code).toBeTruthy();
    await page.getByLabel('รหัสใช้ครั้งเดียวจากอีเมล').fill(code!);
    await page.getByRole('button', { name: 'ยืนยันและโอนเงิน' }).click();

    await expect(page).toHaveURL(/\/th\/transfer\/receipt\//);
    await expect(page.getByRole('heading', { name: 'โอนเงินสำเร็จ' })).toBeVisible();
    await expect(page.getByTestId('receipt-amount')).toHaveText('120.00 THB');
    await expect(page.getByText('ค่าธรรมเนียม')).toBeVisible();

    // Same route in the English build; the session is shared (same origin storage).
    await page.getByRole('button', { name: 'EN' }).click();
    await expect(page).toHaveURL(/^[^?#]*\/transfer\/receipt\/[^/]+$/);
    expect(new URL(page.url()).pathname.startsWith('/th/')).toBe(false);
    await expect(page.locator('html')).toHaveAttribute('lang', 'en-US');
    await expect(page.getByRole('heading', { name: 'Transfer successful' })).toBeVisible();
  });

  test('Thai pages do not overflow horizontally on a phone', async ({ page, request }) => {
    const { senderEmail } = await seed(request);
    await page.setViewportSize({ width: 375, height: 812 });
    await page.goto('/th/auth/login');
    await page.getByLabel('อีเมล').fill(senderEmail);
    await page.getByLabel('รหัสผ่าน').fill(password);
    await page.getByRole('button', { name: 'เข้าสู่ระบบ', exact: true }).click();
    await expect(page).toHaveURL(/\/th\/dashboard$/);

    for (const path of ['/th/dashboard', '/th/transfer', '/th/history', '/th/account']) {
      await page.goto(path);
      // Not networkidle: the SSE notification stream keeps a request open.
      await expect(page.locator('h1').first()).toBeVisible();
      const overflow = await page.evaluate(
        () => document.documentElement.scrollWidth - document.documentElement.clientWidth,
      );
      expect(overflow, `${path} overflows by ${overflow}px`).toBeLessThanOrEqual(1);
    }
  });
});
