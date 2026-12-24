import { expect, type Page } from '@playwright/test';
import { randomUUID } from 'node:crypto';
import { MongoClient } from 'mongodb';
import { testShop } from './environment.ts';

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

export async function changeRole(email: string, role: 'USER' | 'ADMIN') {
  const { uri } = testShop(process.env);
  const client = await MongoClient.connect(uri);
  try {
    const update = await client.db().collection('users').updateOne(
      { mail: email, role: role === 'ADMIN' ? 'USER' : 'ADMIN' }, { $set: { role } });
    expect(update.modifiedCount).toBe(1);
  } finally {
    await client.close();
  }
}

export async function createStaff(page: Page) {
  const { email, password } = await createCustomer(page);
  await changeRole(email, 'ADMIN');
  await page.getByRole('button', { name: 'Sign out' }).click();
  await page.goto('/sign-in');
  await login(page, email, password);
  await page.getByRole('link', { name: 'Manage shop' }).click();
  await expect(page).toHaveURL('/admin');
  return email;
}
