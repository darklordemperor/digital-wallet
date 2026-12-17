import { expect, test } from '@playwright/test';

test.describe('Digital Wallet Phase 1 E2E', () => {
  test('register, top up, transfer with confirm step, and filter history', async ({
    page,
    request,
  }) => {
    const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
    const senderEmail = `e2e-sender-${suffix}@example.com`;
    const recipientEmail = `e2e-recipient-${suffix}@example.com`;
    const password = 'StrongPassword123!';

    // Seed recipient account via backend API (proxied through /api)
    const recipientRes = await request.post('/api/v1/auth/register', {
      data: {
        email: recipientEmail,
        password,
        fullName: 'Recipient E2E',
      },
    });
    expect(recipientRes.status()).toBe(201);

    // 1. Register sender through UI
    await page.goto('/auth/register');
    await page.getByLabel('Full name').fill('Sender E2E');
    await page.getByLabel('Email address').fill(senderEmail);
    await page.getByLabel(/Password/).fill(password);
    await page.getByRole('button', { name: /create account/i }).click();

    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByText('0.00')).toBeVisible();

    // 2. Top up 1,000.00 THB on Dashboard
    await page.getByLabel('Amount (THB)').fill('1000');
    await page.getByRole('button', { name: /top up now/i }).click();
    await expect(page.getByText(/credited 1000\.00 thb/i)).toBeVisible();
    await expect(page.getByText('1,000.00').first()).toBeVisible();

    // 3. Transfer 250.50 THB to recipient with Confirm step
    await page.getByRole('link', { name: /send money/i }).click();
    await expect(page).toHaveURL(/\/transfer$/);

    await page.getByLabel('Recipient email').fill(recipientEmail);
    await page.getByLabel('Amount (THB)').fill('250.50');
    await page.getByLabel('Note (optional)').fill('E2E Coffee');
    await page.getByRole('button', { name: /review transfer/i }).click();

    // Verify Confirm step details
    await expect(page.getByRole('heading', { name: /confirm transfer details/i })).toBeVisible();
    await expect(page.getByText(recipientEmail)).toBeVisible();
    await expect(page.getByText('250.50 THB')).toBeVisible();
    await expect(page.getByText('E2E Coffee')).toBeVisible();

    await page.getByRole('button', { name: /confirm & send/i }).click();
    await expect(page.getByRole('heading', { name: /transfer completed/i })).toBeVisible();
    await expect(page.getByRole('definition').filter({ hasText: '749.50 THB' })).toBeVisible();

    // 4. Filter History
    await page.goto('/history');
    await expect(page.getByRole('heading', { name: /transaction history/i })).toBeVisible();
    await expect(page.getByText('E2E Coffee').first()).toBeVisible();

    await page
      .getByRole('group', { name: /filter by type/i })
      .getByRole('button', { name: 'Top Up' })
      .click();
    await expect(page.getByText(/showing 1 of 1/i)).toBeVisible();

    await page.getByRole('button', { name: 'Reset' }).click();
    await expect(page.getByText(/showing 2 of 2/i)).toBeVisible();
  });

  test('renders mobile bottom navigation and stacked layout cleanly on small viewports', async ({
    page,
    request,
  }) => {
    const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
    const email = `e2e-mobile-${suffix}@example.com`;
    const password = 'StrongPassword123!';

    const regRes = await request.post('/api/v1/auth/register', {
      data: { email, password, fullName: 'Mobile Tester' },
    });
    expect(regRes.status()).toBe(201);

    await page.setViewportSize({ width: 390, height: 844 });
    await page.goto('/auth/login');
    await page.getByLabel('Email address').fill(email);
    await page.getByLabel('Password').fill(password);
    await page.getByRole('button', { name: /sign in/i }).click();

    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('navigation', { name: /mobile navigation/i })).toBeVisible();

    const hasHorizontalOverflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
    );
    expect(hasHorizontalOverflow).toBe(false);
  });
});
