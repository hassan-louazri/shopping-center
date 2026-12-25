import { test } from 'node:test';
import assert from 'node:assert/strict';
import { filters, shopUrl, money, perfumeDetails } from '../src/lib/catalog.ts';

test('catalog filters round-trip as query parameters, keeping literal terms', () => {
  const values = { category: 'Oud & more', q: '[rose]', sort: 'low', available: true, page: 2 };
  assert.deepEqual(filters(new URL(shopUrl(values), 'https://shop.test').searchParams), values);
  assert.equal(shopUrl(filters(new URLSearchParams('sort=constructor&page=-1'))), '/shop');
});

test('bottle comparisons use only a whole ml size from the concentration line', () => {
  const item = { price: 49.50, description: 'Eau de parfum · 50 ml\r\nRose · Oud\r\n\r\nStory' };
  assert.deepEqual(perfumeDetails(item), { ml: 50, notes: 'Rose · Oud', per100: 99 });
  assert.deepEqual(perfumeDetails({ price: 22, description: 'Eau de toilette · 30 ml' }),
    { ml: 30, notes: '', per100: 73.33 });
  assert.equal(perfumeDetails({ price: 1.15, description: 'Parfum · 8 ml\nSome prose.' })?.per100, 14.38);
  for (const description of [null, '', 'A 50 ml bottle', 'Gift set · 50 ml', 'Eau de parfum · 50 ml + sample',
    'Eau de parfum · 0 ml', 'Parfum · 1.5 ml', 'Eau de parfum · 50 oz', 'An extract\nParfum · 10 ml']) {
    assert.equal(perfumeDetails({ ...item, description }), undefined);
  }
});
test('money retains fractional prices and formats zero in shop currency', () => {
  assert.equal(money(0.1, 'EUR'), '€0.10');
  assert.equal(money(20.6 * 5, 'EUR'), '€103');
  assert.equal(money(0, 'EUR'), '€0');
});
