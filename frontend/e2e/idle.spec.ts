import { expect, test } from '@playwright/test';

test('an idle user is asked first and then signed out, in every tab', async ({ page, context }) => {
  await context.clock.install();
  await page.goto('/auth/register');
  await page.getByLabel('Full name').fill('Idle Tester');
  await page.getByLabel('Email address').fill(`idle-${Date.now()}@example.com`);
  await page.getByLabel(/Password/).fill('StrongPassword123!');
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/dashboard/);

  const warning = page.getByRole('alertdialog', { name: 'Are you still there?' });
  await context.clock.fastForward('14:10');
  await expect(warning).toBeVisible();
  await expect(page.getByRole('button', { name: 'Stay signed in' })).toBeFocused();
  await page.getByRole('button', { name: 'Stay signed in' }).click();
  await expect(warning).toBeHidden();
  await expect(page).toHaveURL(/dashboard/);

  // Movement is not an answer to the warning, but it keeps the session alive before it.
  await context.clock.fastForward('10:00');
  await page.mouse.move(50, 50);
  await context.clock.fastForward('10:00');
  await expect(warning).toBeHidden();

  const other = await context.newPage();
  await other.goto('/dashboard');
  await expect(other.getByRole('button', { name: 'Sign out' })).toBeVisible();

  const loggedOut = context.waitForEvent('response', (r) => r.url().endsWith('/auth/logout'));
  await context.clock.fastForward('15:01');
  expect((await loggedOut).status()).toBe(204);
  await expect(page).toHaveURL(/auth\/login/);
  await expect(other).toHaveURL(/auth\/login/);
  const cookies = await context.cookies();
  expect(cookies.find((cookie) => cookie.name === 'wallet_refresh_token')).toBeUndefined();
});
