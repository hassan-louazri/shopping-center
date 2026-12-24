import { test } from 'node:test';
import assert from 'node:assert/strict';
import { paymentTime, quote, validRequestId } from '../src/lib/orders.ts';

test('payment date and time use the same explicit time zone across midnight', () => {
  assert.equal(paymentTime('2026-09-02T01:34:15+03:00'), '1 Sept 2026 at 22:34 UTC');
});

test('quotes keep line prices and only charge for delivery', () => {
  const shop = { currency: 'EUR', shipping: 8.75, pickup: 'At the desk', categories: [] };
  const product = { id: 'one', name: 'Pot', quantity: 50, price: 12.30, image: null, category: null,
    featured: false, version: 0, description: null };
  const lines = [{ id: product.id, quantity: 2, product }];
  const pickup = quote(lines, shop, 'PICKUP');
  assert.equal(pickup.shippingCost, 0);
  assert.equal(pickup.pickup, shop.pickup);
  assert.deepEqual(pickup.items.one, { name: 'Pot', quantity: 2, price: 12.30 });
  const delivery = quote(lines, shop, 'DELIVERY');
  assert.equal(delivery.shippingCost, 8.75);
  assert.equal(delivery.pickup, null);
});

test('receipt recovery accepts only UUID v4 checkout IDs', () => {
  assert.equal(validRequestId(crypto.randomUUID()), true);
  assert.equal(validRequestId('..'), false);
  assert.equal(validRequestId(), false);
});
