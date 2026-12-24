import { test } from 'node:test';
import assert from 'node:assert/strict';
import { destination, contactFields, contactError } from '../src/lib/account.ts';

test('sign-in can only return to a known local page', () => {
  for (const value of ['//outside.test', '/\\outside.test', '/checkout?next=//other',
    '/checkout?method=PICKUP&next=//other', '/orders/../bad', '', null]) {
    assert.equal(destination(value), '/account');
  }
  assert.equal(destination('/checkout'), '/checkout');
  assert.equal(destination('/checkout?method=PICKUP'), '/checkout?method=PICKUP');
  assert.equal(destination('/admin/products/123-abc'), '/admin/products/123-abc');
});

test('pickup excludes address data and delivery requires a country and address', () => {
  const form = new FormData();
  form.set('name', ' Lee ');
  form.set('phone', '+212 600-123-456');
  form.set('country', 'Morocco');
  assert.ok(contactError(contactFields(form)));
  form.set('address', 'Street');
  assert.equal(contactError(contactFields(form), true), undefined);
  const pickup = contactFields(form, true);
  assert.equal(pickup.name, 'Lee');
  assert.equal(pickup.country, null);
  assert.equal(pickup.address, null);
  assert.equal(contactError(pickup), undefined);
  assert.ok(contactError(pickup, true));
  assert.ok(contactError({ ...pickup, phone: '+33--4321' }));
});
