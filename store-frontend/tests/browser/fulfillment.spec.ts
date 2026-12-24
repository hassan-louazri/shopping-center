import { expect, test } from '@playwright/test';
import { createCustomer, createStaff } from './accounts.ts';

for (const method of ['pickup', 'delivery']) {
  test('a shop can fulfill a ' + method + ' order and record cash once', async ({ page, browser, baseURL }) => {
    await createCustomer(page);
    expect((await page.goto('/admin'))?.status()).toBe(403);
    await page.goto('/product/09-paper');
    await page.getByRole('button', { name: 'Add to bag' }).click();
    await page.getByRole('link', { name: 'Checkout' }).click();
    if (method === 'pickup') {
      await page.getByRole('link', { name: /Studio pickup/ }).click();
      await expect(page).toHaveURL(/method=PICKUP/);
    } else {
      await page.getByLabel('Country').selectOption('France');
      await page.getByLabel('Delivery address').fill('12 Test Lane, Paris');
    }
    await page.getByRole('button', { name: 'Place order' }).click();
    await expect(page.getByText(/Order received/)).toBeVisible();
    const ref = (await page.locator('h1').innerText()).split(' ')[1];
    const context = await browser.newContext({ baseURL, viewport: { width: 390, height: 844 } });
    try {
      const staff = await context.newPage();
      await createStaff(staff);
      await staff.getByRole('link', { name: new RegExp(ref) }).click();
      await expect(staff.getByText('Yori Paper Lamp')).toBeVisible();
      await expect(staff.getByText('+212 600-123-456')).toBeVisible();
      await expect(staff.locator('time')).toHaveCount(0);
      await staff.emulateMedia({ media: 'print' });
      await expect(staff.getByRole('banner')).toHaveCount(0);
      await expect(staff.getByText('Start preparing')).toBeHidden();
      await expect(staff.getByText('Cancel order')).toBeHidden();
      await expect(staff.getByText('Yori Paper Lamp')).toBeVisible();
      await expect(staff.getByText('Order total')).toBeVisible();
      await staff.emulateMedia({ media: 'screen' });
      if (method === 'delivery') await expect(staff.getByText('12 Test Lane, Paris, France')).toBeVisible();
      expect(await staff.evaluate(() => document.documentElement.scrollWidth)).toBe(390);
      const second = await context.newPage();
      await second.goto(staff.url());
      await staff.getByRole('button', { name: 'Start preparing' }).click();
      await expect(staff.getByRole('heading', { name: 'Preparing' })).toBeVisible();
      await second.getByRole('button', { name: 'Start preparing' }).click();
      await expect(second.getByRole('alert')).toContainText('order has changed');
      await page.reload();
      await expect(page.getByText('Cancel order')).toHaveCount(0);
      await staff.getByRole('button', { name: 'Mark ready' }).click();
      await staff.getByLabel(/I received/).check();
      await staff.getByRole('button', { name: 'Record payment and complete' }).click();
      await expect(staff.getByText('Paid in cash')).toBeVisible();
      await expect(staff.getByText('Record payment and complete')).toHaveCount(0);
      await staff.getByText('Back to open orders').click();
      await expect(staff).toHaveURL('/admin');
      await expect(staff.getByRole('link', { name: new RegExp(ref) })).toHaveCount(0);
      await staff.getByRole('link', { name: 'Completed', exact: true }).click();
      await expect(staff.getByRole('link', { name: new RegExp(ref) })).toBeVisible();
      await page.reload();
      await expect(page.getByRole('heading', { name: 'Completed' })).toBeVisible();
      await expect(page.getByText('Paid in cash')).toBeVisible();
      await expect(page.locator('time')).toHaveText(/at \d\d:\d\d UTC$/);
      await expect(page.getByRole('button', { name: 'Print order' })).toBeVisible();
      await page.emulateMedia({ media: 'print' });
      await expect(page.getByText('Print order')).toBeHidden();
      await expect(page.getByText(/Receipt ID co-/)).toBeVisible();
      await expect(page.getByText('Paid in cash')).toBeVisible();
    } finally {
      await context.close();
    }
  });
}
