import { expect, test } from '@playwright/test';

test('a passkey signs in without a password, until it is removed', async ({ page }) => {
  // A virtual device in Chrome that behaves like a phone whose owner always confirms.
  const chrome = await page.context().newCDPSession(page);
  await chrome.send('WebAuthn.enable');
  await chrome.send('WebAuthn.addVirtualAuthenticator', {
    options: {
      protocol: 'ctap2',
      transport: 'internal',
      hasResidentKey: true,
      hasUserVerification: true,
      isUserVerified: true,
      automaticPresenceSimulation: true,
    },
  });

  await page.goto('/auth/register');
  await page.getByLabel('Full name').fill('Pass Key');
  await page.getByLabel('Email address').fill(`passkey-${crypto.randomUUID()}@example.com`);
  await page.getByLabel(/Password/).fill('StrongPassword123!');
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/dashboard/);

  await page.goto('/account');
  const section = page.getByRole('region', { name: 'Passkeys' });
  await section.getByLabel('Your password').fill('WrongPassword!');
  await section.getByRole('button', { name: 'Add a passkey' }).click();
  await expect(section.getByRole('alert')).toBeVisible();
  await section.getByLabel('Your password').fill('StrongPassword123!');
  await section.getByRole('button', { name: 'Add a passkey' }).click();
  await expect(section.getByText('Not used yet')).toBeVisible();

  await section.getByLabel('Your password').fill('StrongPassword123!');
  await section.getByRole('button', { name: 'Add a passkey' }).click();
  await expect(section.getByRole('alert')).toContainText('already has a passkey');

  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await page.getByRole('button', { name: 'Use a passkey' }).click();
  await expect(page).toHaveURL(/dashboard/);

  await page.goto('/account');
  await expect(section.getByText(/Last used/)).toBeVisible();
  await section.getByRole('button', { name: /^Remove/ }).click();
  await expect(section.getByRole('listitem')).toHaveCount(0);

  await page.getByRole('button', { name: 'Sign out', exact: true }).click();
  await page.getByRole('button', { name: 'Use a passkey' }).click();
  await expect(page.getByRole('alert')).toContainText('was not accepted');
});
