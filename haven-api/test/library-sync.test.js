const { test } = require('node:test');
const assert = require('node:assert/strict');
const { LibrarySyncStore, normalizeLibrary } = require('../src/services/library-sync.service');
const empty = () => ({ favorites: [], history: [], watched: [] });
const state = () => ({ ...empty(), favorites: [{ id: 'peliapi:movie:dune', title: 'Dune', imageUrl: 'https://example.com/image.jpg' }] });

test('two paired devices share one library, codes are single use and other libraries are isolated', async () => {
  const store = new LibrarySyncStore(); const a = await store.pairing(); const b = await store.join(a.code);
  await store.write(a.deviceToken, 0, state());
  assert.equal((await store.read(b.deviceToken)).state.favorites[0].title, 'Dune');
  await assert.rejects(store.join(a.code), { statusCode: 404 });
  const c = await store.pairing(); assert.deepEqual((await store.read(c.deviceToken)).state, empty());
});
test('stale revisions cannot overwrite another device, deletions persist and revoked tokens fail', async () => {
  const store = new LibrarySyncStore(); const a = await store.pairing(); const b = await store.join(a.code);
  await store.write(a.deviceToken, 0, state());
  await assert.rejects(store.write(b.deviceToken, 0, empty()), { statusCode: 409 });
  await store.write(b.deviceToken, 1, empty()); assert.deepEqual((await store.read(a.deviceToken)).state, empty());
  await store.unlink(b.deviceToken); await assert.rejects(store.read(b.deviceToken), { statusCode: 401 });
  assert.equal((await store.read(a.deviceToken)).revision, 2);
});
test('pairing expires and credentials are stored only as hashes', async () => {
  let time = 100; let saved;
  const store = new LibrarySyncStore({ now: () => time, persist: async data => { saved = data; } });
  const a = await store.pairing(); assert.ok(!saved.includes(a.deviceToken)); assert.ok(!saved.includes(a.code));
  time += 300001; await assert.rejects(store.join(a.code), { statusCode: 404 });
  await assert.rejects(store.read('invalid'), { statusCode: 401 });
});
test('portable data rejects adults, streams and oversized input and strips unsupported fields', () => {
  for (const id of ['movie:film', 'series@pelisplus:show:s2:e4', 'anime@animeflv:show:s1:e1']) {
    assert.equal(normalizeLibrary({ ...empty(), favorites: [{ id, title: 'Real ID' }] }).favorites[0].id, id);
  }
  assert.throws(() => normalizeLibrary({ ...empty(), favorites: [{ id: 'EXPLORE:movie:secret', title: 'Private' }] }), { statusCode: 400 });
  assert.throws(() => normalizeLibrary({ ...empty(), favorites: [{ id: 'explore:secret', title: 'Private' }] }), { statusCode: 400 });
  const value = state(); value.pin = '1234'; value.favorites[0].targetUrl = 'https://video.example/secret';
  value.favorites[0].imageUrl = 'https://example.com/poster?token=secret';
  const safe = normalizeLibrary(value); assert.equal(safe.pin, undefined); assert.equal(safe.favorites[0].targetUrl, undefined);
  assert.equal(safe.favorites[0].imageUrl, null);
  assert.throws(() => normalizeLibrary({ ...empty(), history: [{ mediaId: 'peliapi:movie:x', positionMs: -1, durationMs: 1, updatedAt: 1 }] }), { statusCode: 400 });
});
test('failed persistence does not publish an uncommitted library revision', async () => {
  let fail = false;
  const store = new LibrarySyncStore({ persist: async () => { if (fail) throw new Error('Disk unavailable'); } });
  const a = await store.pairing(); fail = true;
  await assert.rejects(store.write(a.deviceToken, 0, state()));
  assert.equal((await store.read(a.deviceToken)).revision, 0);
});
