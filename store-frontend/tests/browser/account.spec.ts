import { test, expect } from '@playwright/test';
import { createCustomer, login } from './accounts.ts';

test('sign up, edit profile, sign out and sign back in', async ({ page, context }) => {
  const { email, password } = await createCustomer(page);
  const cookie = (await context.cookies()).find(c => c.name === 'session');
  expect(cookie?.httpOnly).toBe(true);
  expect(cookie?.sameSite).toBe('Lax');
  expect(await page.content()).not.toContain(password);
  expect(await page.evaluate(() => document.cookie)).not.toContain('session');
  await page.getByLabel('Country').selectOption('Japan');
  await page.getByLabel('Delivery address').fill('12 Test Street, Tokyo');
  await page.getByRole('button', { name: 'Save details' }).click();
  await expect(page.getByText('Contact details saved.')).toBeVisible();
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page).toHaveURL('/');
  await page.goto('/account');
  await expect(page).toHaveURL(/sign-in/);
  await login(page, email, 'not-the-correct-password');
  await expect(page.getByRole('alert')).toContainText('Check your email');
  expect(await page.content()).not.toContain('not-the-correct-password');
  await login(page, email, password);
  await expect(page.getByLabel('Delivery address')).toHaveValue('12 Test Street, Tokyo');
});

test('an invalid session returns to sign-in and keeps the bag', async ({ page, context, baseURL }) => {
  await context.addCookies([
    { name: 'session', value: 'expired', url: baseURL! },
    { name: 'bag', value: '01-lounge%3A1', url: baseURL! }
  ]);
  await page.goto('/account');
  await expect(page).toHaveURL(/sign-in/);
  await expect(page.getByLabel('Shopping bag, 1')).toBeVisible();
  expect((await context.cookies()).some(c => c.name === 'session')).toBe(false);
});
