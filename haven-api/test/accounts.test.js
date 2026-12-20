const { test } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { AccountService } = require('../src/services/accounts.service');
const { IdentityStore } = require('../src/services/identity-store');

function fixture() {
  let time = 1000;
  const profiles = new Map(); const libraries = new Map();
  const supabase = {
    async signIn(token, nonce) {
      assert.ok(nonce.length >= 32);
      if (!['alice', 'bob'].includes(token)) throw Object.assign(new Error('Bad identity'), { statusCode: 401 });
      const id = token === 'alice' ? '11111111-1111-4111-8111-111111111111' : '22222222-2222-4222-8222-222222222222';
      return { user: { id, email: `${token}@example.com` }, access_token: `access-${token}`, refresh_token: `refresh-${token}`, expires_in: 3600 };
    },
    async refresh() { throw new Error('Unexpected refresh'); },
    async ensureProfile(auth) { if (!profiles.has(auth.user.id)) profiles.set(auth.user.id, [{ id: crypto.randomUUID(), name: 'Principal', avatar_id: 'orbit' }]); },
    async profiles(auth) { return structuredClone(profiles.get(auth.user.id)); },
    async library(auth, profileId) {
      assert.ok(profiles.get(auth.user.id).some(p => p.id === profileId));
      return libraries.get(profileId) || { revision: 0, state: { favorites: [], history: [], watched: [] } };
    },
    async putLibrary(auth, profileId, revision, state) {
      const before = await this.library(auth, profileId);
      if (before.revision !== revision) throw Object.assign(new Error('Conflict'), { statusCode: 409 });
      const value = { revision: revision + 1, state }; libraries.set(profileId, value); return value;
    },
  };
  const store = new IdentityStore({ key: crypto.randomBytes(32) });
  const service = new AccountService({ supabase, store, now: () => time, googleClientId: 'web-client.apps.googleusercontent.com', enabled: true });
  async function login(who = 'alice') {
    const challenge = service.challenge();
    return service.signIn({ challengeId: challenge.challengeId, idToken: who, deviceName: 'Móvil QA' });
  }
  return { service, store, supabase, login, advance: ms => { time += ms; } };
}

test('Google nonce is single use and invalid credentials never create a session', async () => {
  const f = fixture(); const challenge = f.service.challenge();
  await assert.rejects(f.service.signIn({ challengeId: challenge.challengeId, idToken: 'invalid' }));
  await assert.rejects(f.service.signIn({ challengeId: challenge.challengeId, idToken: 'alice' }), { statusCode: 401 });
  const a = await f.login(); assert.ok(a.sessionToken); assert.equal(a.profiles.length, 1);
});
test('QR/code needs authenticated explicit approval and the device secret; issuance is retryable until acknowledged', async () => {
  const f = fixture(); const a = await f.login(); const device = f.service.createDevice('TV de prueba');
  assert.equal((await f.service.pollDevice(device.deviceId, device.deviceSecret)).status, 'pending');
  await assert.rejects(f.service.previewDevice(null, device.code), { statusCode: 401 });
  const preview = await f.service.previewDevice(a.sessionToken, device.code);
  assert.equal(preview.name, 'TV de prueba');
  await f.service.approveDevice(a.sessionToken, device.code);
  await assert.rejects(f.service.pollDevice(device.deviceId, 'wrong'), { statusCode: 401 });
  const b = await f.service.pollDevice(device.deviceId, device.deviceSecret);
  assert.equal(b.status, 'approved'); assert.equal(b.user.id, a.user.id);
  assert.equal((await f.service.pollDevice(device.deviceId, device.deviceSecret)).sessionToken, b.sessionToken);
  await f.service.ackDevice(device.deviceId, device.deviceSecret);
  await assert.rejects(f.service.pollDevice(device.deviceId, device.deviceSecret), { statusCode: 410 });
  await assert.rejects(f.service.approveDevice(a.sessionToken, device.code), { statusCode: 410 });
});
test('expired codes and cancelled devices cannot be approved', async () => {
  const f = fixture(); const a = await f.login(); const d = f.service.createDevice('TV'); f.advance(300001);
  await assert.rejects(f.service.approveDevice(a.sessionToken, d.code), { statusCode: 410 });
  const c = f.service.createDevice('TV 2'); await f.service.cancelDevice(c.deviceId, c.deviceSecret);
  await assert.rejects(f.service.pollDevice(c.deviceId, c.deviceSecret), { statusCode: 410 });
});
test('accounts cannot read or revoke each others devices, profiles or libraries', async () => {
  const f = fixture(); const a = await f.login(); const b = await f.login('bob');
  const devices = await f.service.devices(a.sessionToken);
  await assert.rejects(f.service.revokeDevice(b.sessionToken, devices[0].id), { statusCode: 404 });
  await assert.rejects(f.service.library(b.sessionToken, a.profiles[0].id), { statusCode: 404 });
  await f.service.revokeDevice(a.sessionToken, devices[0].id);
  await assert.rejects(f.service.me(a.sessionToken), { statusCode: 401 });
});
test('library revisions reject stale writes and private content never enters account storage', async () => {
  const f = fixture(); const a = await f.login(); const id = a.profiles[0].id;
  const state = { favorites: [{ id: 'movie:qa', title: 'QA' }], history: [], watched: [] };
  assert.equal((await f.service.putLibrary(a.sessionToken, id, 0, state)).revision, 1);
  await assert.rejects(f.service.putLibrary(a.sessionToken, id, 0, state), { statusCode: 409 });
  await assert.rejects(f.service.putLibrary(a.sessionToken, id, 1, { ...state, favorites: [{ id: 'explore:movie:private', title: 'Private' }] }), { statusCode: 400 });
});
test('disabled integration reports unavailable and never fabricates a Google session', async () => {
  const service = new AccountService({ enabled: false });
  assert.equal(service.config().enabled, false);
  assert.throws(() => service.challenge(), { statusCode: 503 });
});
test('cancelling while approval is in flight cannot leave an authorized orphan device', async () => {
  const f = fixture(); const a = await f.login(); const device = f.service.createDevice('TV');
  const original = f.supabase.profiles.bind(f.supabase);
  let release; let entered;
  const blocked = new Promise(resolve => { release = resolve; });
  const started = new Promise(resolve => { entered = resolve; });
  f.supabase.profiles = async auth => { entered(); await blocked; return original(auth); };
  const approval = f.service.approveDevice(a.sessionToken, device.code);
  await started;
  await f.service.cancelDevice(device.deviceId, device.deviceSecret);
  release();
  await assert.rejects(approval, { statusCode: 410 });
  assert.equal((await f.service.devices(a.sessionToken)).length, 1);
});
test('concurrent requests refresh a Supabase grant only once and keep the same account', async () => {
  const f = fixture(); const a = await f.login(); let refreshed = 0;
  f.supabase.refresh = async () => { refreshed++; return f.supabase.signIn('alice', 'n'.repeat(32)); };
  f.advance(3600001);
  const replies = await Promise.all([f.service.me(a.sessionToken), f.service.me(a.sessionToken)]);
  assert.equal(refreshed, 1); assert.ok(replies.every(r => r.user.id === a.user.id));
});
test('a refresh grant cannot change the account behind an existing device token', async () => {
  const f = fixture(); const a = await f.login();
  f.supabase.refresh = async () => f.supabase.signIn('bob', 'n'.repeat(32));
  f.advance(3600001);
  await assert.rejects(f.service.me(a.sessionToken), { statusCode: 401 });
});
test('an approved but abandoned device expires without occupying a permanent session slot', async () => {
  const f = fixture(); const a = await f.login(); const d = f.service.createDevice('Abandoned TV');
  await f.service.approveDevice(a.sessionToken, d.code);
  const issued = await f.service.pollDevice(d.deviceId, d.deviceSecret);
  f.advance(300001);
  await assert.rejects(f.service.me(issued.sessionToken), { statusCode: 401 });
  assert.equal((await f.service.devices(a.sessionToken)).length, 1);
});
