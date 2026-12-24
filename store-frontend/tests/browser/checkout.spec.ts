import { expect, test, type Page } from '@playwright/test';
import { createCustomer, login } from './accounts.ts';

async function addItem(page: Page, name: string) {
  await page.goto('/shop');
  await page.getByRole('button', { name: 'Add ' + name + ' to bag' }).click();
  await expect(page).toHaveURL('/bag');
}

test('a guest can register with a full bag, pay on delivery and cancel before preparation', async ({ page }) => {
  await addItem(page, 'Sora Lounge Chair');
  await addItem(page, 'Lino Stripe Cushion');
  await page.getByRole('link', { name: 'Checkout', exact: true }).click();
  await expect(page).toHaveURL(/sign-in\?next=/);
  await page.getByRole('link', { name: 'Create account' }).click();
  await page.getByLabel('Full name').fill('Mira Grant');
  await page.getByLabel('Phone number').fill('0123456789');
  await page.getByLabel('Email address').fill(crypto.randomUUID() + '@example.test');
  await page.getByLabel('Password').fill(crypto.randomUUID());
  await page.getByRole('button', { name: 'Create account', exact: true }).click();
  await expect(page).toHaveURL('/checkout');
  await expect(page.getByRole('complementary')).toContainText('€699');
  await page.getByLabel('Country').selectOption('Morocco');
  await page.getByLabel('Delivery address').fill('14 Example St, Rabat');
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText(/Order received/)).toBeVisible();
  await expect(page.getByText('€699 due in cash on delivery.')).toBeVisible();
  await expect(page.getByText('14 Example St, Rabat, Morocco')).toBeVisible();
  await expect(page.getByLabel('Shopping bag, 0')).toBeVisible();
  await page.getByRole('link', { name: 'View all orders' }).click();
  await page.getByRole('link', { name: /Home delivery/ }).click();
  await page.getByText('Cancel order').click();
  await page.getByRole('button', { name: 'Confirm cancellation' }).click();
  await expect(page.getByRole('heading', { name: 'Cancelled' })).toBeVisible();
  await expect(page.getByText('No payment due.')).toBeVisible();
});

test('a session timeout preserves pickup and requires another explicit order confirmation', async ({ page, context }) => {
  const { email, password } = await createCustomer(page);
  await addItem(page, 'Miro Walnut Tray');
  await page.goto('/checkout?method=PICKUP');
  const key = await page.locator('input[name=requestId]').inputValue();
  await context.clearCookies({ name: 'session' });
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText(/Sign in to continue to checkout/)).toBeVisible();
  await login(page, email, password);
  await expect(page).toHaveURL('/checkout?method=PICKUP');
  await expect(page.locator('input[name=requestId]')).toHaveValue(key);
  await expect(page.getByLabel('Delivery address')).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Place order' })).toBeEnabled();
  await page.goto('/account');
  await expect(page.getByText('You haven’t placed an order yet.')).toBeVisible();
});

test('pickup, stale quote rejection and recovery after a lost response', async ({ page, context }) => {
  await createCustomer(page);
  await addItem(page, 'Miro Walnut Tray');
  await page.getByRole('link', { name: 'Checkout', exact: true }).click();
  await page.getByRole('link', { name: /Studio pickup/ }).click();
  await expect(page).toHaveURL(/method=PICKUP/);
  await expect(page.getByLabel('Delivery address')).toHaveCount(0);
  await expect(page.getByRole('complementary')).toContainText('€65');
  const cookies = (await context.cookies()).filter(cookie => ['bag', 'checkout'].includes(cookie.name));
  await page.locator('input[name=offer]').evaluate((input: HTMLInputElement) => {
    const quote = JSON.parse(input.value);
    quote.items['10-tray'].price = 50;
    input.value = JSON.stringify(quote);
  });
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByRole('alert')).toContainText('checkout changed');
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText('€65 due in cash at pickup.')).toBeVisible();
  const url = page.url();
  // Restore pre-submit cookies to simulate the server committing and the response being lost.
  await context.addCookies(cookies);
  await page.goto('/checkout');
  await expect(page).toHaveURL(url);
  await page.goto('/account');
  await expect(page.getByRole('link', { name: /Studio pickup/ })).toHaveCount(1);
});

test('a lost confirmation survives sign-out without exposing the receipt to another customer', async ({ page, context }) => {
  const { email, password } = await createCustomer(page);
  await addItem(page, 'Miro Walnut Tray');
  await page.goto('/checkout?method=PICKUP');
  const pending = (await context.cookies()).filter(c => ['bag', 'checkout'].includes(c.name));
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText(/Order received/)).toBeVisible();
  const receipt = page.url();

  // Simulate a lost response by retaining the cookies from before submission.
  await context.addCookies(pending);
  await page.goto('/account');
  await page.getByRole('button', { name: 'Sign out' }).click();
  await expect(page).toHaveURL('/');
  await createCustomer(page);
  await page.goto('/checkout');
  await expect(page.getByText(/sign back in with the original account/i)).toBeVisible();
  await expect(page.getByRole('button', { name: 'Place order' })).toHaveCount(0);
  expect(await page.content()).not.toContain(email);

  await page.goto('/sign-in');
  await login(page, email, password);
  await expect(page).toHaveURL('/account');
  await page.goto('/checkout');
  await expect(page).toHaveURL(receipt);
  await expect(page.getByLabel('Shopping bag, 0')).toBeVisible();
  await page.goto('/account');
  await expect(page.getByRole('link', { name: /Studio pickup/ })).toHaveCount(1);
});

test('comparing pickup and delivery preserves the edited address through to the receipt', async ({ page }) => {
  await createCustomer(page);
  await page.getByLabel('Country').selectOption('Japan');
  await page.getByLabel('Delivery address').fill('22 Sample Street, Tokyo');
  await page.getByRole('button', { name: 'Save details' }).click();
  await expect(page.getByText('Contact details saved.')).toBeVisible();

  await addItem(page, 'Miro Walnut Tray');
  await page.goto('/checkout');
  await expect(page.getByLabel('Delivery address')).toHaveValue('22 Sample Street, Tokyo');
  await page.getByLabel('Country').selectOption('Morocco');
  await page.getByLabel('Delivery address').fill('14 Example St, Rabat');
  await page.getByRole('link', { name: /Studio pickup/ }).click();
  await expect(page.getByLabel('Delivery address')).toHaveCount(0);
  await page.getByRole('link', { name: /Home delivery/ }).click();
  await expect(page.getByLabel('Delivery address')).toHaveValue('14 Example St, Rabat');
  await expect(page.getByLabel('Country')).toHaveValue('Morocco');
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText('14 Example St, Rabat, Morocco')).toBeVisible();
  await page.goto('/account');
  await expect(page.getByLabel('Delivery address')).toHaveValue('22 Sample Street, Tokyo');
});

test('switching accounts during pickup discards the previous delivery draft', async ({ page, context }) => {
  await createCustomer(page);
  await addItem(page, 'Miro Walnut Tray');
  await page.goto('/checkout');
  await page.getByLabel('Country').selectOption('Morocco');
  await page.getByLabel('Delivery address').fill('14 Example St, Rabat');
  await page.getByRole('link', { name: /Studio pickup/ }).click();
  await expect(page).toHaveURL('/checkout?method=PICKUP');
  await createCustomer(await context.newPage());
  await page.getByRole('link', { name: /Home delivery/ }).click();
  await expect(page.getByLabel('Delivery address')).toHaveValue('');
  await expect(page.getByLabel('Country')).toHaveValue('');
});

test('an unsupported profile address stays on file but cannot be used at checkout', async ({ page }) => {
  await page.goto('/delivery');
  await page.getByText('Where we deliver').click();
  await expect(page.getByText('France, Japan, Morocco')).toBeVisible();
  await createCustomer(page);
  await page.getByLabel('Country').selectOption('Canada');
  await page.getByLabel('Delivery address').fill('22 Sample Street, Toronto');
  await page.getByRole('button', { name: 'Save details' }).click();
  await expect(page.getByText('Contact details saved.')).toBeVisible();
  await addItem(page, 'Miro Walnut Tray');
  await page.goto('/checkout?method=PICKUP');
  await page.getByRole('link', { name: /Home delivery/ }).click();
  await expect(page.getByText(/outside our delivery area/)).toBeVisible();
  const country = page.getByLabel('Country');
  await expect(country.locator('option')).toHaveText(['Select a country', 'France', 'Japan', 'Morocco']);
  await expect(country).toHaveValue('');
  await expect(page.getByLabel('Delivery address')).toHaveValue('');

  // The API must also enforce the restriction if a form is modified or stale.
  await country.evaluate((select: HTMLSelectElement) => select.add(new Option('Canada', 'Canada')));
  await country.selectOption('Canada');
  await page.getByLabel('Delivery address').fill('22 Sample Street, Toronto');
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByRole('alert')).toContainText('supported delivery address');
  await page.goto('/account');
  await expect(page.getByLabel('Country')).toHaveValue('Canada');
  await expect(page.getByText('You haven’t placed an order yet.')).toBeVisible();
});
