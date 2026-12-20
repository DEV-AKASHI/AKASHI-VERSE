const { test } = require('node:test');
const assert = require('node:assert/strict');
const express = require('express');
const { once } = require('node:events');
const { mkdtemp, rm } = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { librarySyncRoutes } = require('../src/routes/library-sync.routes');
const { LibrarySyncStore } = require('../src/services/library-sync.service');

test('HTTP contract: bearer protection, pairing, conflict, no-store and revocation', async t => {
  const app = express(); app.use(express.json({ limit: '1mb' }));
  app.use('/sync', librarySyncRoutes(new LibrarySyncStore()));
  app.use((err, _req, res, _next) => res.status(err.statusCode || 500).json({ success: false, message: err.message }));
  const server = app.listen(0, '127.0.0.1'); await once(server, 'listening');
  t.after(() => { server.closeAllConnections(); server.close(); });
  const url = `http://127.0.0.1:${server.address().port}/sync`;
  const call = (route, method = 'GET', token, body) => fetch(url + route, { method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    ...(body ? { body: JSON.stringify(body) } : {}) });
  assert.equal((await call('/state')).status, 401);
  assert.equal((await call('/join', 'POST', null, { code: 'bad' })).status, 400);
  const response = await call('/pairings', 'POST'); assert.equal(response.headers.get('cache-control'), 'no-store');
  const a = await response.json(); const b = await (await call('/join', 'POST', null, { code: a.code })).json();
  assert.ok(b.deviceToken);
  const state = { favorites: [{ id: 'peliapi:movie:qa', title: 'QA' }], history: [], watched: [] };
  assert.equal((await call('/state', 'PUT', a.deviceToken, { revision: 0, state })).status, 200);
  assert.equal((await call('/state', 'PUT', b.deviceToken, { revision: 0, state })).status, 409);
  assert.equal((await (await call('/state', 'GET', b.deviceToken)).json()).state.favorites[0].title, 'QA');
  assert.equal((await call('/device', 'DELETE', b.deviceToken)).status, 200);
  assert.equal((await call('/state', 'GET', b.deviceToken)).status, 401);
  assert.equal((await call('/join', 'POST', null, { code: a.code })).status, 404);
  assert.equal((await call('/join', 'POST', null, { code: a.code })).status, 404);
  assert.equal((await call('/join', 'POST', null, { code: a.code })).status, 429);
});

test('disk restart preserves library and token hashes; unused pairing codes are not persisted', async t => {
  const dir = await mkdtemp(path.join(os.tmpdir(), 'haven-sync-test-'));
  t.after(() => rm(dir, { recursive: true, force: true }));
  const file = path.join(dir, 'library.json');
  const first = new LibrarySyncStore({ file }); const a = await first.pairing();
  await first.write(a.deviceToken, 0, { favorites: [], history: [], watched: [] });
  const restarted = new LibrarySyncStore({ file });
  assert.equal((await restarted.read(a.deviceToken)).revision, 1);
  await assert.rejects(restarted.join(a.code), { statusCode: 404 });
});

test('failed device registration rolls back tokens and preserves the pairing code', async () => {
  let fail = false;
  const store = new LibrarySyncStore({ persist: async () => { if (fail) throw new Error('Disk unavailable'); } });
  const a = await store.pairing(); fail = true;
  await assert.rejects(store.join(a.code)); fail = false;
  const b = await store.join(a.code);
  assert.equal((await store.read(b.deviceToken)).revision, 0);
});
