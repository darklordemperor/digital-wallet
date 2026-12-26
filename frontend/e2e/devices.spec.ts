import { expect, test } from '@playwright/test';

test('a device can be signed out from another one', async ({ page, browser }) => {
  const email = `devices-${Date.now()}@example.com`;
  await page.goto('/auth/register');
  await page.getByLabel('Full name').fill('Device Tester');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel(/Password/).fill('StrongPassword123!');
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/dashboard/);

  const otherContext = await browser.newContext({
    userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) Version/18.5 Safari/604.1',
  });
  const phone = await otherContext.newPage();
  await phone.goto('/auth/login');
  await phone.getByLabel('Email address').fill(email);
  await phone.getByLabel(/Password/).fill('StrongPassword123!');
  await phone.getByRole('button', { name: /sign in/i }).click();
  await expect(phone).toHaveURL(/dashboard/);

  await page.goto('/account');
  const devices = page.getByRole('region', { name: 'Signed-in devices' });
  await expect(devices.getByRole('listitem')).toHaveCount(2);
  await devices.getByRole('button', { name: 'Sign out Safari, iPhone' }).click();
  await expect(devices.getByRole('listitem')).toHaveCount(1);
  await expect(devices.getByText('This device')).toBeVisible();

  // Its access token would be valid for 15 more minutes; the session is not.
  await phone.getByRole('link', { name: 'History' }).first().click();
  await expect(phone).toHaveURL(/auth\/login/);

  // The phone's failed renewal is not taken for a theft.
  await page.reload();
  await expect(devices.getByRole('listitem')).toHaveCount(1);
  await otherContext.close();
});
