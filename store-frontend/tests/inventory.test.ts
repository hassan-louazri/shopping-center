import { test } from 'node:test';
import assert from 'node:assert/strict';
import { productError, validImage } from '../src/lib/inventory.ts';

test('inventory inputs preserve precision and reject fractional stock and malformed images', () => {
  const product = { name: 'Lamp', price: '4.99', quantity: '0', category: 'Lighting', image: '', featured: false, description: '' };
  assert.equal(productError(product), undefined);
  for (const price of ['0', '-1', '2.123', '1e3', '10000000', 'Infinity', '']) {
    assert.ok(productError({ ...product, price }));
  }
  for (const quantity of ['-1', '1.2', '2147483648', '']) assert.ok(productError({ ...product, quantity }));
  for (const link of ['javascript:alert(1)', 'https://a:b@host.com', 'http://host.com', '/images/../bad.png', '/images/bad.svg']) {
    assert.equal(validImage(link), false);
  }
  assert.equal(validImage('/images/lamp-1.webp'), true);
  assert.equal(validImage('https://example.test/photos/lamp.jpg'), true);
});
