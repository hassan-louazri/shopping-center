import { expect, test } from '@playwright/test';

test('public readiness is minimal and shop pages prevent caching and framing', async ({ request }) => {
  const health = await request.get('/health');
  expect(health.status()).toBe(200);
  expect(await health.text()).toBe('Ready');
  expect(health.headers()['set-cookie']).toBeUndefined();
  expect(health.headers()['cache-control']).toContain('no-store');
  const response = await request.get('/sign-in');
  const headers = response.headers();
  expect(headers['cache-control']).toContain('no-store');
  expect(headers['content-security-policy']).toContain("frame-ancestors 'none'");
  expect(headers['referrer-policy']).toBe('same-origin');
  expect(headers['x-content-type-options']).toBe('nosniff');
});
