import assert from 'node:assert/strict';
import { test } from 'node:test';
import type { Db } from 'mongodb';
import { seed } from '../scripts/demo.mjs';

test('only a new Perfumera demo or isolated verification database receives sample perfumes', async () => {
  for (const databaseName of ['shop_dev', 'shop_test_', 'shop_test_1_restored', 'perfumera', 'production']) {
    await assert.rejects(seed({ databaseName } as Db), /local demo database/);
  }
  const products: { _id: string; featured: boolean; description: string; quantity: number }[] = [];
  let marker: { _id: string } | undefined;
  const db = {
    databaseName: 'perfumera_dev',
    collection: (name: string) => name === 'products'
      ? { findOne: () => products[0], insertMany: (rows: typeof products) => products.push(...rows) }
      : { findOne: () => marker, insertOne: (row: { _id: string }) => marker = row }
  } as unknown as Db;
  await seed(db);
  assert.equal(new Set(products.map(item => item._id)).size, 12);
  assert.equal(products.filter(item => item.featured).length, 4);
  for (const product of products) assert.match(product.description, /^Eau de parfum · 50 ml\n/);
  products[0].quantity = 0;
  await seed(db);
  assert.equal(products.length, 12);
  assert.equal(products[0].quantity, 0);
  products.length = 0;
  await seed(db);
  assert.equal(products.length, 0);
});
