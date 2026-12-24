import { test, expect } from '@playwright/test';

test('browse, search, save, change quantities and remove an item', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', msg => { if (msg.type() === 'error') errors.push(msg.text()); });
  await page.goto('/');
  await expect(page.locator('article')).toHaveCount(4);
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  await page.getByRole('searchbox').fill('Lamp');
  await page.getByRole('searchbox').press('Enter');
  await expect(page.locator('article h3')).toHaveText(['Noma Table Lamp', 'Toma Side Table', 'Yori Paper Lamp']);
  await page.getByLabel('Sort by').selectOption('low');
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page.locator('article h3').first()).toHaveText('Yori Paper Lamp');
  await page.getByRole('button', { name: 'Save Noma Table Lamp' }).click();
  await expect(page.getByRole('button', { name: 'Unsave Noma Table Lamp' })).toBeVisible();
  await page.reload();
  await page.getByRole('link', { name: 'Saved pieces, 1' }).click();
  await page.getByRole('link', { name: 'Noma Table Lamp', exact: true }).click();
  await page.getByLabel('Quantity').fill('2');
  await page.getByRole('button', { name: 'Add to bag' }).click();
  await expect(page.getByRole('complementary')).toContainText('€330');
  await page.getByRole('button', { name: 'Increase Noma Table Lamp' }).click();
  await expect(page.getByRole('complementary')).toContainText('€495');
  await page.reload();
  await page.getByRole('button', { name: 'Remove Noma Table Lamp' }).click();
  await expect(page.getByText('Your bag is empty')).toBeVisible();
  expect(errors).toEqual([]);
});

test('mobile menu, filters, sold-out and missing products', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 });
  await page.goto('/');
  await page.getByRole('button', { name: 'Open menu' }).click();
  await page.getByRole('link', { name: 'Décor' }).click();
  await expect(page.locator('h1')).toHaveText('Décor');
  await expect(page.getByLabel('Category')).toHaveValue('Décor');
  await expect(page.getByText('Sold out')).toBeVisible();
  await page.getByLabel('In stock').check();
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page).toHaveURL(/available=true/);
  await expect(page.getByText('Sold out')).toHaveCount(0);
  await page.getByRole('searchbox').fill('unmatched');
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page.getByText('No matching pieces')).toBeVisible();
  expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(360);
  await page.getByText('Clear filters').click();
  await expect(page.getByRole('searchbox')).toHaveValue('');
  await expect(page.getByLabel('Category')).toHaveValue('');
  await expect(page.getByLabel('In stock')).not.toBeChecked();
  const missing = await page.goto('/product/not-in-catalog');
  expect(missing?.status()).toBe(404);
});

test('foreign origins cannot change the bag', async ({ request }) => {
  const result = await request.post('/shop?/changeBag', {
    headers: { origin: 'https://elsewhere.invalid' },
    form: { id: '02-dome', quantity: 1, intent: 'add' }
  });
  expect(result.status()).toBe(403);
  expect(result.headers()['set-cookie']).toBeUndefined();
});
