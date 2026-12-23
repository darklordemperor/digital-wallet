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
    const visible = await page.evaluate(
      () => document.cookie + JSON.stringify(localStorage) + JSON.stringify(sessionStorage),
    );
    expect(visible).not.toContain(first!.value);
    // Access tokens are JWTs, which start like this. They exist only in memory.
    expect(visible).not.toContain('eyJ');

    // A reload loses the access token, so the app gets a new one through the cookie.
    const refreshed = page.waitForResponse('**/api/v1/auth/refresh');
    await page.reload();
    expect((await refreshed).status()).toBe(200);
    await expect(page).toHaveURL(/dashboard/);
    expect((await refreshCookie())!.value).not.toBe(first!.value);

    // Tabs share the cookie: renewing at the same moment must not look like a stolen token.
    const tabs = await Promise.all([context.newPage(), context.newPage(), context.newPage()]);
    await Promise.all(tabs.map((tab) => tab.goto('/dashboard')));
    for (const tab of tabs) {
      await expect(tab.getByRole('button', { name: 'Sign out' })).toBeVisible();
      await expect(tab).toHaveURL(/dashboard/);
    }
    // A user who reloads again and again cancels some of the refreshes.
    for (let i = 0; i < 4; i++) {
      await page.reload({ waitUntil: 'commit' });
    }
    // Not "networkidle": the live update stream stays open. A loaded wallet proves that the last refresh worked.
    const wallet = page.waitForResponse(
      (response) => response.url().endsWith('/api/v1/wallets/me') && response.status() === 200,
    );
    await page.reload();
    await wallet;
    await expect(page.getByRole('button', { name: 'Sign out' })).toBeVisible();
    await expect(page).toHaveURL(/dashboard/);

    const loggedOut = page.waitForResponse('**/api/v1/auth/logout');
    await page.getByRole('button', { name: 'Sign out' }).click();
    expect((await loggedOut).status()).toBe(204);
    await expect(page).toHaveURL(/auth\/login/);
    expect(await refreshCookie()).toBeUndefined();
  });
});
