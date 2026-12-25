import { expect, test } from '@playwright/test';
import { createCustomer, createStaff } from './accounts.ts';

test('a buyer without JavaScript reserves the last unit of a new product until staff cancel', async ({ page, browser, baseURL }) => {
  const name = 'Iris ' + crypto.randomUUID().slice(0, 8);
  await createStaff(page);
  await page.goto('/admin/products/new');
  await page.getByLabel('Product name').fill(name);
  await page.getByLabel('Category').fill('Powdery');
  await page.getByLabel('Price (EUR)').fill('16.20');
  await page.getByLabel('Available stock').fill('1');
  await page.getByRole('button', { name: 'Create product' }).click();
  await expect(page.getByText('Product saved.')).toBeVisible();
  const edit = page.url().split('?')[0];
  const context = await browser.newContext({ baseURL, javaScriptEnabled: false, viewport: { width: 360, height: 740 } });
  try {
    const buyer = await context.newPage();
    await createCustomer(buyer);
    await buyer.getByRole('link', { name: 'Browse the collection' }).click();
    await buyer.getByLabel('Search products').fill(name);
    await buyer.getByRole('button', { name: 'Apply' }).click();
    await buyer.getByRole('button', { name: 'Add ' + name + ' to bag' }).click();
    await buyer.getByRole('link', { name: 'Checkout' }).click();
    await buyer.getByRole('link', { name: /Studio pickup/ }).click();
    await buyer.getByRole('button', { name: 'Place order' }).click();
    await expect(buyer.getByText('€16.20 due in cash at pickup.')).toBeVisible();
    const receipt = new URL(buyer.url()).pathname;
    await page.goto(edit);
    await expect(page.getByLabel('Available stock')).toHaveValue('0');
    await page.getByText('Remove product', { exact: true }).click();
    await page.getByRole('button', { name: 'Confirm removal' }).click();
    await expect(page.getByRole('alert')).toContainText('reserved by an open order');
    await page.goto('/admin' + receipt);
    await page.getByRole('button', { name: 'Start preparing' }).click();
    await page.getByRole('button', { name: 'Mark ready' }).click();
    await page.getByText('Cancel order').click();
    await page.getByRole('button', { name: 'Confirm cancellation' }).click();
    await expect(page.getByRole('heading', { name: 'Cancelled' })).toBeVisible();
    await page.goto(edit);
    await expect(page.getByLabel('Available stock')).toHaveValue('1');
    await page.getByText('Remove product', { exact: true }).click();
    await page.getByRole('button', { name: 'Confirm removal' }).click();
    await expect(page.getByText('Product removed.')).toBeVisible();
    await buyer.reload();
    await expect(buyer.getByText(name)).toBeVisible();
    await expect(buyer.getByText('No payment due.')).toBeVisible();
  } finally {
    await context.close();
  }
});

test('staff manage a product while a shopper has it in the bag', async ({ page, browser, baseURL }) => {
  const name = 'Gardenia ' + crypto.randomUUID().slice(0, 8);
  const context = await browser.newContext({ baseURL });
  const staff = await context.newPage();
  try {
    await createStaff(staff);
    await staff.getByRole('link', { name: 'Products' }).click();
    await staff.getByRole('link', { name: 'Add product' }).click();
    await staff.getByLabel('Product name').fill(name);
    await staff.getByLabel('Category').fill('White florals');
    await staff.getByLabel('Price (EUR)').fill('48.25');
    await staff.getByLabel('Available stock').fill('2');
    await staff.getByLabel('Description').fill('A white floral perfume with notes of gardenia.');
    await staff.getByLabel('Image URL').fill('http://example.test');
    await staff.getByRole('button', { name: 'Create product' }).click();
    await expect(staff.getByRole('alert')).toContainText('HTTPS');
    await staff.getByLabel('Image URL').fill('/images/sahara.webp');
    await staff.getByRole('button', { name: 'Create product' }).click();
    await expect(staff.getByText('Product saved.')).toBeVisible();
    const edit = staff.url().split('?')[0];
    const stale = await context.newPage();
    await stale.goto(edit);
    await createCustomer(page);
    expect((await page.goto(edit))?.status()).toBe(403);
    await page.goto('/shop?category=White+florals');
    await page.getByRole('button', { name: 'Add ' + name + ' to bag' }).click();
    await expect(page.getByRole('complementary')).toContainText('€48.25');
    await page.getByRole('link', { name: 'Checkout' }).click();
    await page.getByRole('link', { name: /Studio pickup/ }).click();
    await expect(page).toHaveURL(/method=PICKUP/);
    await staff.getByLabel('Price (EUR)').fill('49');
    await staff.getByRole('button', { name: 'Save changes' }).click();
    await expect(staff.getByText('Product saved.')).toBeVisible();
    await stale.getByLabel('Available stock').fill('10');
    await stale.getByRole('button', { name: 'Save changes' }).click();
    await expect(stale.getByRole('alert')).toContainText('Product changed');
    await expect(stale.getByRole('button', { name: 'Save changes' })).toBeDisabled();
    await stale.getByText('Reload current values').click();
    await expect(stale.getByLabel('Price (EUR)')).toHaveValue('49');
    await page.getByRole('button', { name: 'Place order' }).click();
    await expect(page.getByRole('alert')).toContainText('checkout changed');
    await expect(page.getByRole('complementary')).toContainText('€49');
    await staff.getByLabel('Available stock').fill('0');
    await staff.getByRole('button', { name: 'Save changes' }).click();
    await expect(staff.getByText('Product saved.')).toBeVisible();
    await page.goto('/bag');
    await expect(page.getByRole('button', { name: 'Checkout' })).toBeDisabled();
    await staff.getByText('Remove product', { exact: true }).click();
    await staff.getByRole('button', { name: 'Confirm removal' }).click();
    await expect(staff.getByText('Product removed.')).toBeVisible();
    await page.reload();
    await expect(page.getByText('Unavailable perfume', { exact: true })).toBeVisible();
    await page.getByRole('button', { name: 'Remove Unavailable perfume' }).click();
    await expect(page.getByText('Your bag is empty')).toBeVisible();
  } finally {
    await context.close();
  }
});
