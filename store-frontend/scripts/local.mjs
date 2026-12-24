import { MongoClient } from 'mongodb';
import assert from 'node:assert/strict';
import { seed } from './demo.mjs';

const [mode, name, pid] = process.argv.slice(2);
assert.ok(['dev', 'test', 'clean'].includes(mode));
assert.match(name, mode === 'dev' ? /^shop_dev$/ : /^shop_test_[0-9]+$/);
const host = '127.0.0.1:' + (mode === 'dev' ? 27078 : 27079);
const uri = 'mongodb://' + host;
const direct = await MongoClient.connect(uri + '/admin?directConnection=true', { serverSelectionTimeoutMS: 15000 });
try {
  const admin = direct.db('admin');
  assert.equal((await admin.command({ serverStatus: 1 })).pid, Number(pid), 'Unexpected MongoDB process');
  const hello = await admin.command({ hello: 1 });
  if (hello.isreplicaset && !hello.setName && mode !== 'clean') {
    await admin.command({ replSetInitiate: { _id: 'shop-local', members: [{ _id: 0, host }] } });
  } else {
    assert.equal(hello.setName, 'shop-local');
    assert.deepEqual(hello.hosts, [host]);
  }
} finally {
  await direct.close();
}

const client = await MongoClient.connect(uri + '/' + name + '?replicaSet=shop-local');
try {
  const db = client.db();
  if (mode === 'clean') {
    assert.equal(db.databaseName, name);
    await db.dropDatabase();
  } else {
    await seed(db);
  }
} finally {
  await client.close();
}
