import { test, expect } from '@playwright/test';

test('each journal story links to the relevant category', async ({ page }) => {
  await page.goto('/journal');
  for (const title of ['Rose, three ways', 'How to choose a woody perfume', 'Orange blossom in the courtyard']) {
    await page.getByRole('link', { name: new RegExp(title) }).click();
    await expect(page.locator('h1')).toHaveText(title);
    await page.getByRole('link', { name: /Explore/ }).click();
    await expect(page).toHaveURL(/shop\?category=/);
    await expect(page.locator('article').first()).toBeVisible();
    await page.getByRole('navigation', { name: 'Main' }).getByText('Journal').click();
  }
});
