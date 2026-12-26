import { expect, test, type APIRequestContext } from '@playwright/test';

/** Mailpit: the real emails the notification service sent. */
const MAIL_URL = process.env['E2E_MAIL_URL'] ?? 'http://localhost:8025';

async function linkFromEmail(
  request: APIRequestContext,
  email: string,
  subject: string,
): Promise<string> {
  let link = '';
  await expect
    .poll(
      async () => {
        const query = encodeURIComponent(`to:${email} subject:"${subject}"`);
        const found = await (await request.get(`${MAIL_URL}/api/v1/search?query=${query}`)).json();
        if (found.messages.length === 0) {
          return '';
        }
        const message = await (
          await request.get(`${MAIL_URL}/api/v1/message/${found.messages[0].ID}`)
        ).json();
        link = /https?:\/\/\S+#token=\S+/.exec(message.Text)?.[0] ?? '';
        return link;
      },
      { timeout: 20_000 },
    )
    .not.toBe('');
  return link;
}

test('a new user confirms the address, forgets the password and sets a new one', async ({
  page,
  request,
}) => {
  const email = `links-${crypto.randomUUID()}@example.com`;
  await page.goto('/auth/register');
  await page.getByLabel('Full name').fill('Link Tester');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel(/Password/).fill('StrongPassword123!');
  await page.getByRole('button', { name: /create account/i }).click();
  await expect(page).toHaveURL(/dashboard/);
  await page.goto('/account');
  await expect(page.getByTestId('email-unverified')).toBeVisible();

  await page.goto(await linkFromEmail(request, email, 'Confirm your email address'));
  await page.getByRole('button', { name: 'Confirm my email address' }).click();
  await expect(page.getByRole('status')).toContainText('is confirmed');
  await expect(page).toHaveURL(/\/auth\/verify$/);
  await page.goto('/account');
  await expect(page.getByLabel('First name')).toHaveValue('Link');
  await expect(page.getByTestId('email-unverified')).toHaveCount(0);

  // Links that open the account must not be readable on a device that is signed in.
  await page.goto('/mailbox');
  await expect(page.getByRole('heading', { name: 'Mailbox' })).toBeVisible();
  await expect(page.getByText('Confirm your email address')).toHaveCount(0);

  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.getByRole('link', { name: 'Forgotten password?' }).click();
  // The sign-in page has a field with the same label.
  await expect(page.getByRole('heading', { name: 'Forgotten password' })).toBeVisible();
  await page.getByLabel('Email address').fill(email);
  await page.getByRole('button', { name: 'Send link' }).click();
  await expect(page.getByRole('status')).toContainText('If this address has an account');

  const link = await linkFromEmail(request, email, 'Set a new password');
  await page.goto(link);
  await page.getByLabel(/New password/).fill('AnotherPassword456!');
  await page.getByRole('button', { name: 'Save password' }).click();
  await expect(page).toHaveURL(/auth\/login/);
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill('AnotherPassword456!');
  await page.getByRole('button', { name: /sign in/i }).click();
  await expect(page).toHaveURL(/dashboard/);

  await page.goto(link);
  await page.getByLabel(/New password/).fill('ThirdPassword789!');
  await page.getByRole('button', { name: 'Save password' }).click();
  await expect(page.getByRole('alert')).toContainText('expired or was used already');
});
