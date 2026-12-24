import { defineConfig } from '@playwright/test';
import { testShop } from './tests/browser/environment.ts';

const { baseURL } = testShop(process.env);

export default defineConfig({
  testDir: './tests/browser',
  workers: 1,
  forbidOnly: !!process.env.CI,
  use: { baseURL, locale: 'en-IE', timezoneId: 'UTC' },
  reporter: 'list',
  timeout: 30000
});
