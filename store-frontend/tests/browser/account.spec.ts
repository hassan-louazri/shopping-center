import { test, expect } from '@playwright/test';
import { changeRole, createCustomer, createStaff, login } from './accounts.ts';

test('an old tab cannot save contact details or place an order on a different account', async ({ page, context }) => {
  await createCustomer(page);
  const checkout = await context.newPage();
  await checkout.goto('/product/10-sahara');
  await checkout.getByRole('button', { name: 'Add to bag' }).click();
  await checkout.getByRole('link', { name: 'Checkout' }).click();
  await checkout.getByRole('link', { name: /Studio pickup/ }).click();
  await expect(checkout).toHaveURL(/method=PICKUP/);
  const privateName = 'First customer';
  await page.getByLabel('Full name').fill(privateName);
  await checkout.getByLabel('Full name').fill(privateName);

  const second = await context.newPage();
  const { email } = await createCustomer(second);
  await page.getByRole('button', { name: 'Save details' }).click();
  await expect(page.getByRole('alert')).toContainText('account changed');
  await expect(page.getByLabel('Full name')).toHaveValue('Alex Reed');
  await checkout.getByRole('button', { name: 'Place order' }).click();
  await expect(checkout.getByRole('alert')).toContainText('account changed');
  await expect(checkout.getByLabel('Full name')).toHaveValue('Alex Reed');
  await second.reload();
  await expect(second.getByText(email, { exact: false })).toBeVisible();
  await expect(second.getByLabel('Full name')).toHaveValue('Alex Reed');
  await expect(second.getByText('You haven’t placed an order yet.')).toBeVisible();
});

test('a demoted operator loses access on the next shop request', async ({ page, context }) => {
  const email = await createStaff(page);
  await changeRole(email, 'USER');
  await page.reload();
  await expect(page).toHaveURL(/\/sign-in\?/);
  expect((await context.cookies()).some(c => c.name === 'session')).toBe(false);
});

test('the shop preserves text entered before JavaScript loads', async ({ page }) => {
  let resume!: () => void;
  const ready = new Promise<void>(resolve => { resume = resolve; });
  await page.route('**/*', async route => {
    if (route.request().resourceType() === 'script') await ready;
    await route.continue();
  });
  const email = 'early@example.test';
  try {
    await page.goto('/sign-in?create=1', { waitUntil: 'commit' });
    await page.getByLabel('Full name').fill('Alex Reed');
    await page.getByLabel('Phone number').fill('0123456789');
    await page.getByLabel('Email address').fill(email);
  } finally {
    resume();
  }
  await page.waitForLoadState('load');
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  await expect(page.getByRole('searchbox')).toBeVisible();
  await expect(page.getByLabel('Full name')).toHaveValue('Alex Reed');
  await expect(page.getByLabel('Phone number')).toHaveValue('0123456789');
  await expect(page.getByLabel('Email address')).toHaveValue(email);
});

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
  await expect(page.getByLabel('Country')).toHaveValue('Japan');
  await expect(page.getByLabel('Delivery address')).toHaveValue('12 Test Street, Tokyo');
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
    { name: 'perfumera_bag', value: '01-layl%3A1', url: baseURL! }
  ]);
  await page.goto('/account');
  await expect(page).toHaveURL(/sign-in/);
  await expect(page.getByLabel('Shopping bag, 1')).toBeVisible();
  expect((await context.cookies()).some(c => c.name === 'session')).toBe(false);
});
