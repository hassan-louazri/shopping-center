import { test } from 'node:test';
import assert from 'node:assert/strict';
import { filters, shopUrl, money } from '../src/lib/catalog.ts';

test('catalog filters round-trip as query parameters, keeping literal terms', () => {
  const values = { category: 'Lamps & more', q: '[light]', sort: 'low', available: true, page: 2 };
  assert.deepEqual(filters(new URL(shopUrl(values), 'https://shop.test').searchParams), values);
  assert.equal(shopUrl(filters(new URLSearchParams('sort=constructor&page=-1'))), '/shop');
});
test('money retains fractional prices and formats zero in shop currency', () => {
  assert.equal(money(0.1, 'EUR'), '€0.10');
  assert.equal(money(20.6 * 5, 'EUR'), '€103');
  assert.equal(money(0, 'EUR'), '€0');
});
