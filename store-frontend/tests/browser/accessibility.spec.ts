import { expect, test, type Page } from '@playwright/test';
import axe from 'axe-core';
import { createCustomer, createStaff } from './accounts.ts';

declare global {
  interface Window { axe: typeof axe }
}

async function audit(page: Page) {
  await page.evaluate(() => document.fonts.ready);
  await page.evaluate(axe.source);
  const violations = await page.evaluate(async () => {
    const result = await window.axe.run(document, {
      runOnly: { type: 'tag', values: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'] }
    });
    return result.violations.map(v => ({ issue: v.id, examples: v.nodes.slice(0, 3).map(node => node.target) }));
  });
  expect.soft(violations, page.url()).toEqual([]);
  const viewport = await page.evaluate(() => [document.documentElement.scrollWidth, window.innerWidth]);
  expect.soft(viewport[0], page.url()).toBe(viewport[1]);
}

test('public pages fit a narrow viewport and pass automated accessibility checks', async ({ page }) => {
  await page.setViewportSize({ width: 320, height: 700 });
  await page.emulateMedia({ reducedMotion: 'reduce' });
  for (const route of ['/', '/shop', '/journal', '/journal/rose-three-ways', '/product/02-ward',
    '/sign-in?create=1', '/delivery', '/bag', '/saved', '/missing']) {
    await page.goto(route);
    await audit(page);
  }
});

test('account, checkout and operator screens pass automated accessibility checks', async ({ page }) => {
  await createCustomer(page);
  await audit(page);
  await page.goto('/product/02-ward');
  await page.getByRole('button', { name: 'Add to bag' }).click();
  await expect(page).toHaveURL('/bag');
  await audit(page);
  await page.getByRole('link', { name: 'Checkout' }).click();
  await expect(page).toHaveURL('/checkout');
  await audit(page);
  await page.setViewportSize({ width: 360, height: 800 });
  await page.getByRole('link', { name: /Studio pickup/ }).click();
  await expect(page).toHaveURL(/method=PICKUP/);
  await audit(page);
  await page.getByRole('button', { name: 'Place order' }).click();
  await expect(page.getByText(/Order received/)).toBeVisible();
  await audit(page);
  const id = new URL(page.url()).pathname;
  await page.getByText('Cancel order').click();
  await page.getByRole('button', { name: 'Confirm cancellation' }).click();
  await expect(page.getByRole('heading', { name: 'Cancelled' })).toBeVisible();
  await createStaff(page);
  await audit(page);
  for (const route of ['/admin' + id, '/admin/products', '/admin/products/new', '/admin/products/02-ward']) {
    await page.goto(route);
    await audit(page);
  }
});

test('keyboard access to the skip link, menu and search', async ({ page }) => {
  await page.setViewportSize({ width: 375, height: 820 });
  await page.goto('/');
  await page.keyboard.press('Tab');
  await expect(page.getByText('Skip to content')).toBeFocused();
  await page.keyboard.press('Tab');
  const menu = page.getByRole('button', { name: 'Open menu' });
  await expect(menu).toBeFocused();
  await page.keyboard.press('Enter');
  await expect(page.getByRole('navigation', { name: 'Main' })).toBeVisible();
  await page.keyboard.press('Escape');
  await expect(menu).toBeFocused();
  await page.keyboard.press('Tab');
  await page.keyboard.press('Tab');
  await page.keyboard.press('Enter');
  await expect(page.getByRole('searchbox')).toBeFocused();
  await page.keyboard.press('Escape');
  await expect(page.getByRole('button', { name: 'Search' })).toBeFocused();
});
