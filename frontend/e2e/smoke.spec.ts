import { expect, test } from '@playwright/test';

test('loads digital wallet login shell', async ({ page }) => {
  await page.goto('/');
  await expect(page).toHaveTitle(/Digital Wallet/i);
  await expect(page.getByRole('heading', { name: /welcome back/i })).toBeVisible();
});
