import { MongoClient } from 'mongodb';
import { readFile } from 'node:fs/promises';
import { createInterface } from 'node:readline/promises';
import assert from 'node:assert/strict';

const input = createInterface({ input: process.stdin, output: process.stdout });
try {
  const mail = (await input.question('Exact email of your registered development account: ')).trim();
  assert.ok(mail.includes('@'), 'An email address is required');
  const pid = Number(await readFile(new URL('../../.shop/dev/db/mongod.lock', import.meta.url), 'utf8'));
  assert.ok(pid > 0, 'Start ./scripts/dev first');
  const host = '127.0.0.1:27078';
  const client = await MongoClient.connect('mongodb://' + host + '/perfumera_dev?directConnection=true', {
    serverSelectionTimeoutMS: 3500
  });
  try {
    const admin = client.db('admin');
    assert.equal((await admin.command({ serverStatus: 1 })).pid, pid, 'Unexpected local database');
    const hello = await admin.command({ hello: 1 });
    assert.equal(hello.setName, 'shop-local');
    assert.deepEqual(hello.hosts, [host]);
    const users = client.db().collection('users');
    const account = await users.findOne({ mail }, { projection: { _id: 1, role: 1 } });
    if (!account) throw new Error('Register this email in the local shop first.');
    if (account.role !== 'ADMIN') {
      const updated = await users.updateOne({ _id: account._id, mail, role: 'USER' }, { $set: { role: 'ADMIN' } });
      assert.equal(updated.modifiedCount, 1, 'The local account changed. Check it before retrying.');
    }
    console.log('Local administrator ready. Sign out and back in, then open /admin.');
  } finally {
    await client.close();
  }
} catch (cause) {
  console.error('Cannot set local administrator:', cause.code === 'ENOENT' ? 'Start ./scripts/dev first.' : cause.message);
  process.exitCode = 1;
} finally {
  input.close();
}
