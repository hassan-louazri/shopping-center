import { test } from 'node:test';
import assert from 'node:assert/strict';
import { parseBag, pack, subtotal, canOrder, MAX_LINES } from '../src/lib/bag.ts';

test('basket cookie round-trips legitimate lines and discards malformed and duplicate ones', () => {
  const lines = parseBag('p1:2,p1:1,p2:1,../:2,$bad:3,p3:0,p4:100,p5:2.3,p6:2:5');
  assert.equal(pack(lines), 'p1:2,p2:1');
  assert.equal(parseBag(Array.from({length: 40}, (_, i) => i + ':1').join(',')).length, MAX_LINES);
});

test('the bag totals cents and blocks unavailable items', () => {
  const product = { id:'p1', price:0.1, name:'Test', image:null, category:null, version:0,
    quantity:3, description:null, featured:false };
  const lines = [{ id:'p1', product, quantity:3 }];
  assert.equal(subtotal(lines), 0.3);
  assert.equal(canOrder(lines), true);
  assert.equal(canOrder([]), false);
  assert.equal(canOrder([{...lines[0], quantity:4}]), false);
  assert.equal(canOrder([{...lines[0], product:null}]), false);
});
