import { expect, test } from '@playwright/test';

test.describe('Session cookies', () => {
  test('page scripts cannot read the refresh token, and it still renews and ends the session', async ({
    page,
    context,
  }) => {
    await page.goto('/auth/register');
    await page.getByLabel('Full name').fill('Cookie Tester');
    await page.getByLabel('Email address').fill(`cookie-${Date.now()}@example.com`);
    await page.getByLabel(/Password/).fill('StrongPassword123!');
    await page.getByRole('button', { name: /create account/i }).click();
    await expect(page).toHaveURL(/dashboard/);

    const refreshCookie = async () =>
      (await context.cookies()).find((cookie) => cookie.name === 'wallet_refresh_token');
    const first = await refreshCookie();
    expect(first).toMatchObject({ httpOnly: true, secure: true, sameSite: 'Strict' });
    const csrf = (await context.cookies()).find((cookie) => cookie.name === 'XSRF-TOKEN');
    expect(csrf).toMatchObject({ httpOnly: false, secure: true, sameSite: 'Strict' });
    const visible = await page.evaluate(() => document.cookie + JSON.stringify(localStorage));
    expect(visible).not.toContain(first!.value);

    // An access token the server rejects makes the app renew the session through the cookie.
    await page.evaluate(() => {
      const key = 'digital_wallet_session_v2';
      const session = JSON.parse(localStorage.getItem(key)!);
      localStorage.setItem(key, JSON.stringify({ ...session, accessToken: 'expired' }));
    });
    const refreshed = page.waitForResponse('**/api/v1/auth/refresh');
    await page.reload();
    expect((await refreshed).status()).toBe(200);
    await expect(page).toHaveURL(/dashboard/);
    expect((await refreshCookie())!.value).not.toBe(first!.value);

    const loggedOut = page.waitForResponse('**/api/v1/auth/logout');
    await page.getByRole('button', { name: 'Sign out' }).click();
    expect((await loggedOut).status()).toBe(204);
    await expect(page).toHaveURL(/auth\/login/);
    expect(await refreshCookie()).toBeUndefined();
  });
});
