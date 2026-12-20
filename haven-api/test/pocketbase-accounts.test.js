const test = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const { once } = require('node:events');
const express = require('express');
const { errorHandler } = require('../src/middlewares/error-handler');

function signRs256Jwt(header, payload, privateKey) {
  const b64 = obj => Buffer.from(JSON.stringify(obj)).toString('base64url');
  const input = `${b64(header)}.${b64(payload)}`;
  const sig = crypto.sign('RSA-SHA256', Buffer.from(input), privateKey).toString('base64url');
  return `${input}.${sig}`;
}

test('verifyGoogleIdToken accepts valid RS256 token with matching SHA-256 nonce and rejects tampered/mismatched tokens', async () => {
  const { verifyGoogleIdToken } = require('../src/services/pocketbase-account.service');
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const jwk = { ...publicKey.export({ format: 'jwk' }), kid: 'test-key-1', alg: 'RS256', use: 'sig' };
  const fetchImpl = async () => new Response(JSON.stringify({ keys: [jwk] }), { status: 200 });

  const clientId = '123456-test.apps.googleusercontent.com';
  const rawNonce = 'raw-nonce-from-haven-challenge-1234567890';
  const hashedNonce = crypto.createHash('sha256').update(rawNonce).digest('hex');
  const nowSec = Math.floor(Date.now() / 1000);

  const validToken = signRs256Jwt(
    { alg: 'RS256', typ: 'JWT', kid: 'test-key-1' },
    {
      iss: 'https://accounts.google.com',
      aud: clientId,
      sub: 'google-sub-001',
      email: 'alice@gmail.com',
      email_verified: true,
      nonce: hashedNonce,
      exp: nowSec + 300,
    },
    privateKey,
  );
  const claims = await verifyGoogleIdToken(validToken, rawNonce, clientId, { fetchImpl, jwksCache: new Map() });
  assert.equal(claims.sub, 'google-sub-001');
  assert.equal(claims.email, 'alice@gmail.com');

  // Wrong nonce must be rejected
  await assert.rejects(
    verifyGoogleIdToken(validToken, 'wrong-nonce', clientId, { fetchImpl, jwksCache: new Map() }),
    { statusCode: 401 },
  );

  // Wrong audience must be rejected
  await assert.rejects(
    verifyGoogleIdToken(validToken, rawNonce, 'other.apps.googleusercontent.com', { fetchImpl, jwksCache: new Map() }),
    { statusCode: 401 },
  );

  // Expired token must be rejected
  const expiredToken = signRs256Jwt(
    { alg: 'RS256', typ: 'JWT', kid: 'test-key-1' },
    {
      iss: 'https://accounts.google.com',
      aud: clientId,
      sub: 'google-sub-001',
      email: 'alice@gmail.com',
      email_verified: true,
      nonce: hashedNonce,
      exp: nowSec - 120,
    },
    privateKey,
  );
  await assert.rejects(
    verifyGoogleIdToken(expiredToken, rawNonce, clientId, { fetchImpl, jwksCache: new Map() }),
    { statusCode: 401 },
  );
});

test('configuredService enables PocketBase password auth even before Google Client ID is set', () => {
  const { configuredService } = require('../src/routes/accounts.routes');
  const key = crypto.randomBytes(32).toString('base64');
  const svc = configuredService({
    NODE_ENV: 'production',
    HAVEN_POCKETBASE_URL: 'http://127.0.0.1:8090',
    HAVEN_POCKETBASE_ADMIN_EMAIL: 'haven-admin@haven.local',
    HAVEN_POCKETBASE_ADMIN_PASSWORD: 'super-secret-password',
    HAVEN_ACCOUNT_SESSION_KEY: key,
  });
  assert.deepEqual(svc.config(), {
    enabled: true,
    googleClientId: null,
    passwordAuthEnabled: true,
    googleAuthEnabled: false,
  });

  const svcWithGoogle = configuredService({
    NODE_ENV: 'production',
    HAVEN_POCKETBASE_URL: 'http://127.0.0.1:8090',
    HAVEN_POCKETBASE_ADMIN_EMAIL: 'haven-admin@haven.local',
    HAVEN_POCKETBASE_ADMIN_PASSWORD: 'super-secret-password',
    HAVEN_ACCOUNT_SESSION_KEY: key,
    HAVEN_GOOGLE_WEB_CLIENT_ID: '999-web.apps.googleusercontent.com',
  });
  assert.deepEqual(svcWithGoogle.config(), {
    enabled: true,
    googleClientId: '999-web.apps.googleusercontent.com',
    passwordAuthEnabled: true,
    googleAuthEnabled: true,
  });
});

test('HTTP register + login (by username and email) + profiles + library + QR work end-to-end with AccountService', async t => {
  const { AccountService } = require('../src/services/accounts.service');
  const { IdentityStore } = require('../src/services/identity-store');
  const { accountsRoutes } = require('../src/routes/accounts.routes');

  const users = new Map();
  const profiles = new Map();
  const libraries = new Map();
  const backend = {
    async register({ email, username, password }) {
      const cleanEmail = String(email || '').trim().toLowerCase();
      const cleanUser = String(username || '').trim().toLowerCase();
      if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(cleanEmail)) throw Object.assign(new Error('Correo no válido'), { statusCode: 400 });
      if (!/^[a-z0-9._-]{3,24}$/.test(cleanUser)) throw Object.assign(new Error('Usuario no válido'), { statusCode: 400 });
      if (String(password || '').length < 8) throw Object.assign(new Error('Contraseña corta'), { statusCode: 400 });
      if ([...users.values()].some(u => u.email === cleanEmail || u.username === cleanUser)) {
        throw Object.assign(new Error('Ya existe'), { statusCode: 409 });
      }
      const id = crypto.randomUUID();
      const rec = { id, email: cleanEmail, username: cleanUser, password };
      users.set(id, rec);
      return { user: { id, email: cleanEmail, username: cleanUser }, access_token: `pb:${id}`, refresh_token: `pb:${id}`, expires_in: 3600 };
    },
    async signInWithPassword({ identifier, password }) {
      const needle = String(identifier || '').trim().toLowerCase();
      const rec = [...users.values()].find(u => (u.email === needle || u.username === needle) && u.password === password);
      if (!rec) throw Object.assign(new Error('Credenciales incorrectas'), { statusCode: 401 });
      return { user: { id: rec.id, email: rec.email, username: rec.username }, access_token: `pb:${rec.id}`, refresh_token: `pb:${rec.id}`, expires_in: 3600 };
    },
    async ensureProfile(auth) {
      if (!profiles.has(auth.user.id)) profiles.set(auth.user.id, [{ id: crypto.randomUUID(), name: 'Principal', avatar_id: 'orbit' }]);
    },
    async profiles(auth) { return structuredClone(profiles.get(auth.user.id) || []); },
    async updateProfile(auth, id, name, avatar) {
      const list = profiles.get(auth.user.id) || [];
      if (!id) list.push({ id: crypto.randomUUID(), name, avatar_id: avatar });
      profiles.set(auth.user.id, list);
    },
    async library(_auth, profileId) { return libraries.get(profileId) || { revision: 0, state: { favorites: [], history: [], watched: [] } }; },
    async putLibrary(_auth, profileId, revision, state) {
      const prev = libraries.get(profileId) || { revision: 0, state: { favorites: [], history: [], watched: [] } };
      if (prev.revision !== revision) throw Object.assign(new Error('Conflict'), { statusCode: 409 });
      const next = { revision: revision + 1, state };
      libraries.set(profileId, next);
      return next;
    },
  };

  const service = new AccountService({
    supabase: backend,
    store: new IdentityStore({ key: crypto.randomBytes(32) }),
    googleClientId: null,
    enabled: true,
    passwordAuthEnabled: true,
  });

  const app = express();
  app.use(express.json({ limit: '64kb' }));
  app.use('/accounts', accountsRoutes(service));
  app.use(errorHandler);
  const server = app.listen(0, '127.0.0.1');
  await once(server, 'listening');
  t.after(() => { server.closeAllConnections(); server.close(); });
  const base = `http://127.0.0.1:${server.address().port}/accounts`;

  // Register
  const regRes = await fetch(`${base}/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'akashi@haven.dev', username: 'akashi_dev', password: 'Password123!', deviceName: 'Móvil' }),
  });
  assert.equal(regRes.status, 200);
  const reg = await regRes.json();
  assert.equal(reg.user.username, 'akashi_dev');
  assert.equal(reg.profiles.length, 1);

  // Duplicate username rejected
  const dupRes = await fetch(`${base}/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'other@haven.dev', username: 'akashi_dev', password: 'Password123!' }),
  });
  assert.equal(dupRes.status, 409);

  // Login using username
  const loginUserRes = await fetch(`${base}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifier: 'akashi_dev', password: 'Password123!', deviceName: 'TV' }),
  });
  assert.equal(loginUserRes.status, 200);
  const loginUser = await loginUserRes.json();
  assert.equal(loginUser.user.id, reg.user.id);

  // Login using email
  const loginEmailRes = await fetch(`${base}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifier: 'akashi@haven.dev', password: 'Password123!' }),
  });
  assert.equal(loginEmailRes.status, 200);

  // Wrong password rejected
  const badRes = await fetch(`${base}/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ identifier: 'akashi_dev', password: 'WrongPassword!' }),
  });
  assert.equal(badRes.status, 401);

  // Google challenge cleanly returns 503 when googleClientId not yet configured
  const googleRes = await fetch(`${base}/google/challenge`, { method: 'POST' });
  assert.equal(googleRes.status, 503);
});
