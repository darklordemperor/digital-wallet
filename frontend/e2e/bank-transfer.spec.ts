import { expect, test, type Page } from '@playwright/test';

async function send(page: Page, accountNumber: string, amount: string): Promise<void> {
  const panel = page.getByRole('region', { name: 'To another bank' });
  await panel.getByLabel(/Account at the other bank/).fill(accountNumber);
  await panel.getByLabel(/Amount to send/).fill(amount);
  await panel.getByRole('button', { name: 'Send to the other bank' }).click();
  await page.getByTestId('otp-email-banner').getByRole('button', { name: 'Fill code' }).click();
  await panel.getByRole('button', { name: 'Confirm and send' }).click();
}

// infra/other-bank/server.mjs decides by the last four digits of the account.
test('money reaches another bank, and comes back when that bank refuses it', async ({ page }) => {
  await page.goto('/auth/register');
  await page.getByLabel('Full name').fill('Bank Tester');
  await page.getByLabel('Email address').fill(`bank-${crypto.randomUUID()}@example.com`);
  await page.getByLabel(/Password/).fill('StrongPassword123!');
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/dashboard/);
  await page.getByLabel('Amount (THB)').fill('1000');
  await page.getByRole('button', { name: /top up now/i }).click();
  await expect(page.getByText(/credited 1,000\.00 thb/i)).toBeVisible();

  await page.getByRole('link', { name: 'Transfer' }).first().click();
  const transfers = page.getByTestId('bank-transfer');
  await send(page, '1234567890', '100');
  await expect(transfers.first()).toContainText('Arrived', { timeout: 20_000 });

  await send(page, '1234560001', '250');
  await expect(transfers).toHaveCount(2);
  await expect(transfers.first()).toContainText('Money returned', { timeout: 20_000 });
  await expect(transfers.first()).toContainText('Account closed');

  await page.getByRole('link', { name: 'History' }).first().click();
  await expect(page.getByText('Returned by the other bank').first()).toBeVisible();
  await page.getByRole('link', { name: 'Dashboard' }).first().click();
  await expect(page.getByText('900.00').first()).toBeVisible();
});
