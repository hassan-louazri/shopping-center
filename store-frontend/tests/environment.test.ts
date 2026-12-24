import assert from 'node:assert/strict';
import { test } from 'node:test';
import { testShop } from './browser/environment.ts';

test('browser checks require all three verification endpoints before touching a shop', () => {
  const expected = {
    ORIGIN: 'http://127.0.0.1:15173',
    SHOP_API_URL: 'http://127.0.0.1:18080',
    SPRING_MONGODB_URI: 'mongodb://127.0.0.1:27079/shop_test_123?replicaSet=shop-local'
  };
  assert.equal(testShop(expected).uri, expected.SPRING_MONGODB_URI);
  assert.throws(() => testShop({}));
  for (const change of [
    { ORIGIN: 'http://127.0.0.1:5173' },
    { ORIGIN: 'https://public.example.test' },
    { SHOP_API_URL: 'http://127.0.0.1:8080' },
    { SPRING_MONGODB_URI: expected.SPRING_MONGODB_URI.replace('shop_test_123', 'shop_dev') },
    { SPRING_MONGODB_URI: expected.SPRING_MONGODB_URI.replace('27079', '27078') }
  ]) assert.throws(() => testShop({ ...expected, ...change }), /scripts\/check/);
});
