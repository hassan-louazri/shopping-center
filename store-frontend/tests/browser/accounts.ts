import { expect, type Page } from '@playwright/test';
import { randomUUID } from 'node:crypto';

export async function createCustomer(page: Page, next = '/account') {
  const email = randomUUID() + '@example.test';
  const password = randomUUID();
  await page.goto('/sign-in?create=1&next=' + encodeURIComponent(next));
  await page.getByLabel('Full name').fill('Alex Reed');
  await page.getByLabel('Phone number').fill('+212 600-123-456');
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Create account', exact: true }).click();
  await expect(page).toHaveURL(new RegExp(next + '$'));
  return { email, password };
}

export async function login(page: Page, email: string, password: string) {
  await page.getByLabel('Email address').fill(email);
  await page.getByLabel('Password').fill(password);
  await page.getByRole('button', { name: 'Sign in', exact: true }).click();
}
