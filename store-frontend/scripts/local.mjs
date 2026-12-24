import { MongoClient } from 'mongodb';
import assert from 'node:assert/strict';
import { execFileSync } from 'node:child_process';
import { isDeepStrictEqual } from 'node:util';
import { seed } from './demo.mjs';

const [mode, name, pid] = process.argv.slice(2);
assert.ok(['dev', 'test', 'verify-restore'].includes(mode));
assert.match(name, mode === 'dev' ? /^perfumera_dev$/ : /^shop_test_[0-9]+$/);
const host = '127.0.0.1:' + (mode === 'dev' ? 27078 : 27079);
const uri = 'mongodb://' + host;
const direct = await MongoClient.connect(uri + '/admin?directConnection=true', { serverSelectionTimeoutMS: 15000 });
try {
  const admin = direct.db('admin');
  assert.equal((await admin.command({ serverStatus: 1 })).pid, Number(pid), 'Unexpected MongoDB process');
  const hello = await admin.command({ hello: 1 });
  if (hello.isreplicaset && !hello.setName && mode !== 'verify-restore') {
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
  if (mode === 'verify-restore') {
    assert.equal(db.databaseName, name);
    await verifyRestore(db);
    await db.dropDatabase();
  } else {
    if (mode === 'test') assert.equal((await db.listCollections().toArray()).length, 0, 'Expected a fresh test database');
    await seed(db);
  }
} finally {
  await client.close();
}

// The caller has stopped all writers. Keep this small, synthetic archive in memory.
async function verifyRestore(source) {
  const restored = client.db(name + '_restored');
  assert.equal((await restored.listCollections().toArray()).length, 0, 'Refusing to restore into existing data');
  assert.equal(await source.collection('demo').countDocuments({ _id: 'seeded' }), 1);
  assert.ok(await source.collection('orders').countDocuments({ payment: 'PAID' }) >= 2);
  const options = ['--uri=' + uri + '/?replicaSet=shop-local', '--archive', '--gzip', '--quiet'];
  const archive = execFileSync('mongodump', [...options, '--db=' + name], { maxBuffer: 16 * 1024 * 1024 });
  execFileSync('mongorestore', [...options, '--stopOnError', '--nsFrom=' + name + '.*',
    '--nsTo=' + restored.databaseName + '.*'], { input: archive });

  const collections = async db => (await db.listCollections().toArray()).map(c => c.name).sort();
  const names = await collections(source);
  assert.deepEqual(names, ['demo', 'orders', 'products', 'users']);
  assert.deepEqual(await collections(restored), names);
  for (const collection of names) {
    const records = db => db.collection(collection).find({}, { raw: true }).sort({ _id: 1 }).toArray();
    const indexes = async db => (await db.collection(collection).indexes()).sort((a, b) => a.name.localeCompare(b.name));
    // Do not print account records or hashes in an assertion diff.
    assert.ok(isDeepStrictEqual(await records(source), await records(restored)), collection + ' documents differ');
    assert.ok(isDeepStrictEqual(await indexes(source), await indexes(restored)), collection + ' indexes differ');
  }
  await restored.dropDatabase();
  console.log('Restored the test archive into a fresh database. All documents and indexes matched.');
}
