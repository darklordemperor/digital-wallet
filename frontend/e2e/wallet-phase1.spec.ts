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
    const recipientToken = (await recipientRes.json()).accessToken as string;
    // The recipient links a mock bank account so others can pay them by account number.
    const recipientAccount = String(Date.now()).slice(-10).padStart(10, '1');
    const aliasRes = await request.post('/api/v1/me/aliases', {
      headers: { Authorization: `Bearer ${recipientToken}` },
      data: { type: 'BANK_ACCOUNT', bankCode: '014', value: recipientAccount },
    });
    expect(aliasRes.status()).toBe(201);

    // 1. Register sender through UI
    await page.goto('/auth/register');
    await page.getByLabel('Full name').fill('Sender E2E');
    await page.getByLabel('Email address').fill(senderEmail);
    await page.getByLabel(/Password/).fill(password);
    await page.getByRole('button', { name: /create account/i }).click();

    await expect(page).toHaveURL(/\/dashboard$/);
    // Target the balance card: the 7-day chart totals also render "0.00" once the summary loads.
    await expect(page.getByText('0.00 THB')).toBeVisible();

    // 2. Top up 1,000.00 THB on Dashboard
    await page.getByLabel('Amount (THB)').fill('1000');
    await page.getByRole('button', { name: /top up now/i }).click();
    await expect(page.getByText(/credited 1,000\.00 thb/i)).toBeVisible();
    await expect(page.getByText('1,000.00').first()).toBeVisible();

    // 3. Transfer 250.50 THB to recipient with Confirm step
    await page.getByRole('link', { name: /send money/i }).click();
    await expect(page).toHaveURL(/\/transfer$/);

    await page.getByRole('button', { name: 'Select bank' }).click();
    await page.getByRole('option', { name: 'Siam Commercial Bank' }).click();
    await page.getByLabel('Account number').fill(recipientAccount);
    await page.getByLabel('Amount (THB)').fill('250.50');
    await page.getByLabel('Note (optional)').fill('E2E Coffee');
    await page.getByRole('button', { name: /review transfer/i }).click();

    // Verify Confirm step details
    await expect(page.getByRole('heading', { name: /confirm transfer details/i })).toBeVisible();
    // The sender sees the masked name and account, never the recipient's email.
    await expect(page.getByTestId('recipient-name')).toHaveText('Recipient E***');
    await expect(page.getByText(`xxx-x-x${recipientAccount.slice(5, 9)}-x`)).toBeVisible();
    await expect(page.getByText('250.50 THB')).toBeVisible();
    await expect(page.getByText('E2E Coffee')).toBeVisible();

    // Click Confirm to send OTP and open the verification modal; confirm is blocked until code is entered.
    await page.getByRole('button', { name: 'Confirm', exact: true }).click();
    const confirm = page.getByRole('button', { name: /confirm & send/i });
    await expect(page.getByTestId('otp-box')).toContainText('e***@example.com');
    await expect(confirm).toBeDisabled();
    await page.getByRole('button', { name: 'View mock email' }).click();
    const mail = await page.getByTestId('mock-email').innerText();
    const code = /one-time code is (\d{6})/.exec(mail)?.[1];
    expect(code).toBeTruthy();
    await page.getByLabel(/one-time code from your email/i).fill(code!);
    await confirm.click();

    // Receipt page, then save it as a favorite.
    await expect(page).toHaveURL(/\/transfer\/receipt\//);
    await expect(page.getByRole('heading', { name: /transfer successful/i })).toBeVisible();
    await expect(page.getByTestId('receipt-amount')).toHaveText('250.50 THB');
    await expect(page.getByRole('definition').filter({ hasText: '749.50 THB' })).toBeVisible();
    const download = page.waitForEvent('download');
    await page.getByRole('button', { name: 'Save as image' }).click();
    expect((await download).suggestedFilename()).toMatch(/^receipt-[0-9A-F]{12}\.png$/);
    await page.getByRole('button', { name: /add to favorites/i }).click();
    await page.getByLabel('Nickname').fill('Coffee fund');
    await page.getByRole('button', { name: 'Save', exact: true }).click();
    await expect(page.getByText('★ In favorites')).toBeVisible();

    await page.getByRole('link', { name: 'Dashboard', exact: true }).first().click();
    await expect(page.getByRole('link', { name: 'Transfer again: Coffee fund' })).toBeVisible();

    // 4. Filter History
    await page.goto('/history');
    await expect(page.getByRole('heading', { name: /transaction history/i })).toBeVisible();
    await expect(page.getByText('E2E Coffee').first()).toBeVisible();

    await page
      .getByRole('group', { name: /filter by type/i })
      .getByRole('button', { name: 'Top Up' })
      .click();
    await expect(page.getByText(/showing 1 transaction/i)).toBeVisible();

    await page.getByRole('button', { name: 'Reset' }).click();
    await expect(page.getByText(/showing 2 transactions/i)).toBeVisible();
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
