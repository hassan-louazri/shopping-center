import { defineConfig } from '@playwright/test';

const baseURL = process.env.ORIGIN || 'http://127.0.0.1:5173';
if (!/^http:\/\/127\.0\.0\.1:\d+$/.test(baseURL)) throw new Error('Browser tests require a local shop');

export default defineConfig({
  testDir: './tests/browser',
  workers: 1,
  forbidOnly: !!process.env.CI,
  use: { baseURL, locale: 'en-IE', timezoneId: 'UTC' },
  reporter: 'list',
  timeout: 30000
});
