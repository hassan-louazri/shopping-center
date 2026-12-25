import { test, expect } from '@playwright/test';

test('each card has one named link that also covers its illustration', async ({ page }) => {
  await page.goto('/');
  await expect(page).toHaveTitle(/^Perfumera \|/);
  await page.getByRole('link', { name: 'Shop perfumes' }).click();
  const card = page.getByRole('article').filter({ hasText: 'Ward Atlas' });
  await expect(card).toContainText('Rose · Pink pepper · Musk');
  await expect(card).toContainText('€58 / 50 ml');
  await expect(card.getByRole('link')).toHaveCount(1);
  await expect(card.getByRole('link')).toHaveAccessibleName('Ward Atlas');
  await expect(page.getByRole('link', { name: 'Bahar', exact: true })).toHaveAccessibleDescription('Sold out');
  await card.click({ position: { x: 48, y: 64 } });
  await expect(page).toHaveURL('/product/02-ward');
  await expect(page.getByText('€116 per 100 ml')).toBeVisible();
  await expect(page.getByText(/Eau de parfum · 50 ml/)).toBeVisible();
});

test('mobile navigation stays usable without client scripting', async ({ browser, baseURL }) => {
  const page = await browser.newPage({ baseURL, javaScriptEnabled: false, viewport: { width: 320, height: 740 } });
  try {
    await page.goto('/');
    const header = page.getByRole('banner');
    await expect(header.getByRole('button')).toHaveCount(0);
    await expect(header.getByRole('link', { name: 'My account' })).toBeVisible();
    await expect(header.getByRole('link', { name: 'Journal' })).toBeVisible();
    await expect(header.getByRole('link', { name: /Saved perfumes/ })).toBeVisible();
    expect(await page.evaluate(() => document.documentElement.scrollWidth)).toBe(320);
    await header.getByRole('link', { name: 'Shop all' }).click();
    await expect(page.getByLabel('Search products')).toBeVisible();
  } finally {
    await page.close();
  }
});

test('browse, search, save, change quantities and remove an item', async ({ page }) => {
  const errors: string[] = [];
  page.on('pageerror', error => errors.push(error.message));
  page.on('console', msg => { if (msg.type() === 'error') errors.push(msg.text()); });
  await page.goto('/');
  await expect(page.locator('article')).toHaveCount(4);
  await page.getByRole('button', { name: 'Search', exact: true }).click();
  await page.getByRole('searchbox').fill('Rose');
  await page.getByRole('searchbox').press('Enter');
  await expect(page.locator('article h3')).toHaveText(['Ward Atlas', 'Taif Nocturne', 'Yasmin El Nil']);
  await page.getByLabel('Sort by').selectOption('low');
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page.locator('article h3').first()).toHaveText('Yasmin El Nil');
  await page.getByRole('button', { name: 'Save Ward Atlas' }).click();
  await expect(page.getByRole('button', { name: 'Unsave Ward Atlas' })).toBeVisible();
  await page.reload();
  await page.getByRole('link', { name: 'Saved perfumes, 1' }).click();
  await page.getByRole('link', { name: 'Ward Atlas', exact: true }).click();
  await page.getByLabel('Quantity').fill('2');
  await page.getByRole('button', { name: 'Add to bag' }).click();
  await expect(page.getByRole('complementary')).toContainText('€116');
  await page.getByRole('button', { name: 'Increase Ward Atlas' }).click();
  await expect(page.getByRole('complementary')).toContainText('€174');
  await page.reload();
  await page.getByRole('button', { name: 'Remove Ward Atlas' }).click();
  await expect(page.getByText('Your bag is empty')).toBeVisible();
  expect(errors).toEqual([]);
});

test('mobile menu, filters, sold-out and missing products', async ({ page }) => {
  await page.setViewportSize({ width: 360, height: 780 });
  await page.goto('/');
  await page.getByRole('button', { name: 'Open menu' }).click();
  await page.getByRole('link', { name: 'Fresh' }).click();
  await expect(page.locator('h1')).toHaveText('Fresh');
  await expect(page.getByLabel('Category')).toHaveValue('Fresh');
  await expect(page.getByText('Sold out')).toBeVisible();
  await page.getByLabel('In stock').check();
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page).toHaveURL(/available=true/);
  await expect(page.getByText('Sold out')).toHaveCount(0);
  await page.getByRole('searchbox').fill('unmatched');
  await page.getByRole('button', { name: 'Apply' }).click();
  await expect(page.getByText('No matching perfumes')).toBeVisible();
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
    form: { id: '02-ward', quantity: 1, intent: 'add' }
  });
  expect(result.status()).toBe(403);
  expect(result.headers()['set-cookie']).toBeUndefined();
});

test('quantity buttons in an older tab adjust the current bag without removing the last unit', async ({ page, context }) => {
  await page.goto('/product/10-sahara');
  await page.getByRole('button', { name: 'Add to bag' }).click();
  const quantity = page.getByLabel('Quantity of Sahara Gold');
  await expect(quantity).toHaveText('1');
  const other = await context.newPage();
  await other.goto('/product/10-sahara');
  await other.getByLabel('Quantity').fill('3');
  await other.getByRole('button', { name: 'Add to bag' }).click();
  const otherQuantity = other.getByLabel('Quantity of Sahara Gold');
  await expect(otherQuantity).toHaveText('4');

  await page.getByRole('button', { name: 'Increase Sahara Gold' }).click();
  await expect(quantity).toHaveText('5');
  await other.reload();
  await expect(otherQuantity).toHaveText('5');
  const decrease = other.getByRole('button', { name: 'Decrease Sahara Gold' });
  for (const count of [4, 3, 2, 1]) {
    await decrease.click();
    await expect(otherQuantity).toHaveText(String(count));
  }
  await page.getByRole('button', { name: 'Decrease Sahara Gold' }).click();
  await expect(quantity).toHaveText('1');
  await expect(page.getByRole('button', { name: 'Decrease Sahara Gold' })).toBeDisabled();
});

test('repeating Save and Unsave in older tabs keeps the requested state', async ({ page, context }) => {
  const other = await context.newPage();
  const tabs = [page, other];
  for (const tab of tabs) await tab.goto('/product/10-sahara');
  for (const tab of tabs) {
    await tab.getByRole('button', { name: 'Save Sahara Gold', exact: true }).click();
    await expect(tab.getByRole('button', { name: 'Unsave Sahara Gold' })).toBeVisible();
  }
  for (const tab of tabs) {
    await tab.getByRole('button', { name: 'Unsave Sahara Gold' }).click();
    await expect(tab.getByRole('button', { name: 'Save Sahara Gold', exact: true })).toBeVisible();
  }
  await page.goto('/saved');
  await expect(page.getByText('Find something you love')).toBeVisible();
});

test('overlapping additions from two tabs keep both products', async ({ page, context }) => {
  const other = await context.newPage();
  await Promise.all([page.goto('/product/10-sahara'), other.goto('/product/02-ward')]);
  // Start both submissions together while both tabs still show an empty bag.
  await Promise.all([page, other].map(tab => tab.getByRole('button', { name: 'Add to bag' }).click()));
  await Promise.all([page, other].map(tab => expect(tab).toHaveURL('/bag')));
  await page.reload();
  await expect(page.getByLabel('Quantity of Sahara Gold')).toHaveText('1');
  await expect(page.getByLabel('Quantity of Ward Atlas')).toHaveText('1');
});

test('overlapping saves from two tabs keep both products', async ({ page, context }) => {
  const other = await context.newPage();
  await Promise.all([page.goto('/product/10-sahara'), other.goto('/product/02-ward')]);
  await Promise.all([page, other].map(tab => tab.getByRole('button', { name: /^Save / }).click()));
  await Promise.all([page, other].map(tab => expect(tab.getByRole('button', { name: /^Unsave / })).toBeVisible()));
  await page.goto('/saved');
  await expect(page.locator('article')).toHaveCount(2);
});

test('sequential shopping still works without Web Locks', async ({ page }) => {
  await page.addInitScript(() => Object.defineProperty(navigator, 'locks', { value: undefined }));
  await page.goto('/product/10-sahara');
  await page.getByRole('button', { name: 'Save Sahara Gold', exact: true }).click();
  await expect(page.getByRole('button', { name: 'Unsave Sahara Gold' })).toBeVisible();
  await page.getByRole('button', { name: 'Add to bag' }).click();
  await expect(page.getByLabel('Quantity of Sahara Gold')).toHaveText('1');
});

test('a previous demo bag and saved list stay separate from the perfume catalog', async ({ context, page, baseURL }) => {
  await context.addCookies(['bag', 'saved'].map(name => ({ name, value: '01-lounge%3A1', url: baseURL! })));
  await page.goto('/bag');
  await expect(page.getByText('Your bag is empty')).toBeVisible();
  await page.goto('/saved');
  await expect(page.getByText('Find something you love')).toBeVisible();
  expect((await context.cookies()).filter(c => c.name === 'bag' || c.name === 'saved')).toHaveLength(2);
});
