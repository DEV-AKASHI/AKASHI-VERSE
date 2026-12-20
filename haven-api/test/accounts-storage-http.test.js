const { test } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const fs = require('node:fs/promises');
const os = require('node:os');
const path = require('node:path');
const { once } = require('node:events');
const express = require('express');
const { IdentityStore } = require('../src/services/identity-store');
const { accountsRoutes, configuredService } = require('../src/routes/accounts.routes');
const { errorHandler } = require('../src/middlewares/error-handler');
const { SupabaseAccounts } = require('../src/services/supabase-account.service');

test('account grants are encrypted at rest and survive restart; wrong keys never reset the store', async t => {
  const dir = await fs.mkdtemp(path.join(os.tmpdir(), 'haven-identity-')); t.after(() => fs.rm(dir, { recursive: true, force: true }));
  const file = path.join(dir, 'sessions.enc'); const key = crypto.randomBytes(32);
  const first = new IdentityStore({ file, key });
  await first.transaction(data => { data.accounts.alice = { access_token: 'private-access', refresh_token: 'private-refresh' }; });
  const encoded = await fs.readFile(file, 'utf8'); assert.ok(!encoded.includes('private-access')); assert.ok(!encoded.includes('alice'));
  const restarted = new IdentityStore({ file, key });
  assert.equal(await restarted.transaction(data => data.accounts.alice.refresh_token), 'private-refresh');
  await assert.rejects(new IdentityStore({ file, key: crypto.randomBytes(32) }).transaction(() => {}), { statusCode: 503 });
  assert.equal(await fs.readFile(file, 'utf8'), encoded);
});
test('HTTP account config is safe when deployment is not configured; JSON and auth errors are explicit', async t => {
  const app = express(); app.use(express.json({ limit: '32kb' }));
  app.use('/accounts', accountsRoutes(configuredService({}))); app.use(errorHandler);
  const server = app.listen(0, '127.0.0.1'); await once(server, 'listening');
  t.after(() => { server.closeAllConnections(); server.close(); });
  const url = `http://127.0.0.1:${server.address().port}/accounts`;
  const response = await fetch(url + '/config'); assert.equal(response.headers.get('cache-control'), 'no-store');
  assert.deepEqual(await response.json(), { success: true, enabled: false, googleClientId: null });
  assert.equal((await fetch(url + '/google/challenge', { method: 'POST' })).status, 503);
  assert.equal((await fetch(url + '/google/sign-in', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{broken' })).status, 400);
});
test('Supabase adapter sends raw nonce to Auth and binds every database request to the user JWT', async () => {
  const requests = [];
  const api = new SupabaseAccounts({ url: 'https://supabase.example', anonKey: 'public-anon', fetchImpl: async (url, options) => {
    requests.push({ url, ...options }); return new Response(JSON.stringify({ ok: true }), { status: 200 });
  } });
  await api.signIn('google-id-token', 'raw-nonce');
  assert.deepEqual(JSON.parse(requests[0].body), { provider: 'google', id_token: 'google-id-token', nonce: 'raw-nonce' });
  await api.profiles({ access_token: 'user-jwt' });
  assert.equal(requests[1].headers.Authorization, 'Bearer user-jwt'); assert.equal(requests[1].headers.apikey, 'public-anon');
  assert.equal(requests[1].redirect, 'error'); assert.ok(requests[1].signal);
});
test('Supabase errors do not expose upstream token or database diagnostics', async () => {
  const api = new SupabaseAccounts({ url: 'https://supabase.example', anonKey: 'public', fetchImpl: async () =>
    new Response(JSON.stringify({ message: 'private upstream diagnostic secret', code: 'unknown' }), { status: 500 }) });
  await assert.rejects(api.profiles({ access_token: 'token' }), error => error.statusCode === 503 && !error.message.includes('secret'));
});
test('configuredService allows HTTPS and same-host loopback in production, rejecting remote HTTP', () => {
  const base = {
    NODE_ENV: 'production',
    HAVEN_SUPABASE_ANON_KEY: 'anon-key',
    HAVEN_GOOGLE_WEB_CLIENT_ID: '12345-abc.apps.googleusercontent.com',
    HAVEN_ACCOUNT_SESSION_KEY: crypto.randomBytes(32).toString('base64'),
  };
  assert.equal(configuredService({ ...base, HAVEN_SUPABASE_URL: 'https://supabase.example.com' }).config().enabled, true);
  assert.equal(configuredService({ ...base, HAVEN_SUPABASE_URL: 'http://127.0.0.1:8000' }).config().enabled, true);
  assert.equal(configuredService({ ...base, HAVEN_SUPABASE_URL: 'http://192.168.1.223:8000' }).config().enabled, false);
});
