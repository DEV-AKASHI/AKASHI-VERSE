const express = require('express');
const rateLimit = require('express-rate-limit');
const path = require('node:path');
const { ApiError } = require('../utils/api-error');
const { AccountService } = require('../services/accounts.service');
const { IdentityStore } = require('../services/identity-store');
const { SupabaseAccounts } = require('../services/supabase-account.service');
const { PocketBaseAccounts } = require('../services/pocketbase-account.service');

function isValidBackendUrl(rawUrl) {
  const url = (rawUrl || '').trim().replace(/\/$/, '');
  try {
    const parsed = new URL(url);
    return !parsed.username && !parsed.password && !parsed.search && !parsed.hash &&
      (parsed.protocol === 'https:' || (parsed.protocol === 'http:' && ['localhost', '127.0.0.1'].includes(parsed.hostname)));
  } catch {
    return false;
  }
}

function configuredService(env = process.env) {
  const key = Buffer.from(env.HAVEN_ACCOUNT_SESSION_KEY || '', 'base64');
  const googleClientId = /^[A-Za-z0-9._-]+\.apps\.googleusercontent\.com$/.test(env.HAVEN_GOOGLE_WEB_CLIENT_ID || '')
    ? env.HAVEN_GOOGLE_WEB_CLIENT_ID.trim()
    : null;
  const store = new IdentityStore({ file: path.join(__dirname, '../../.cache/account-sessions.enc.json'), key });

  // Prefer lightweight PocketBase when configured (supports email/username+password immediately + Google when clientId is set)
  const pbUrl = (env.HAVEN_POCKETBASE_URL || '').trim().replace(/\/$/, '');
  if (pbUrl) {
    const pbEnabled =
      isValidBackendUrl(pbUrl) &&
      key.length === 32 &&
      Boolean(env.HAVEN_POCKETBASE_ADMIN_EMAIL) &&
      Boolean(env.HAVEN_POCKETBASE_ADMIN_PASSWORD);
    return new AccountService({
      enabled: pbEnabled,
      passwordAuthEnabled: pbEnabled,
      googleClientId,
      supabase: new PocketBaseAccounts({
        url: pbUrl,
        adminEmail: env.HAVEN_POCKETBASE_ADMIN_EMAIL,
        adminPassword: env.HAVEN_POCKETBASE_ADMIN_PASSWORD,
        googleClientId,
      }),
      store,
    });
  }

  const url = (env.HAVEN_SUPABASE_URL || '').trim().replace(/\/$/, '');
  const validUrl = isValidBackendUrl(url);
  const enabled = validUrl && key.length === 32 && Boolean(env.HAVEN_SUPABASE_ANON_KEY) && Boolean(googleClientId);
  return new AccountService({ enabled, googleClientId,
    supabase: new SupabaseAccounts({ url, anonKey: env.HAVEN_SUPABASE_ANON_KEY }),
    store });
}
function accountsRoutes(service = configuredService()) {
  const router = express.Router();
  router.use((_req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });
  const limit = (max, windowMs = 60000) => rateLimit({ windowMs, max, standardHeaders: true, legacyHeaders: false,
    message: { success: false, message: 'Espera un momento antes de intentarlo de nuevo' } });
  const authLimit = limit(12); const codeLimit = limit(10); const createLimit = limit(8); const pollLimit = limit(120);
  const token = req => {
    const raw = req.get('Authorization');
    return raw?.startsWith('Bearer ') ? raw.slice(7) : null;
  };
  const run = fn => async (req, res, next) => {
    try { res.json({ success: true, ...await fn(req) }); } catch (error) { next(error); }
  };
  router.get('/config', run(() => service.config()));
  router.post('/register', authLimit, run(req => service.register(req.body)));
  router.post('/login', authLimit, run(req => service.login(req.body)));
  router.post('/google/challenge', authLimit, run(() => service.challenge()));
  router.post('/google/sign-in', authLimit, run(req => service.signIn(req.body)));
  router.get('/me', run(req => service.me(token(req))));
  router.post('/logout', run(req => service.logout(token(req))));
  router.post('/profiles', run(req => service.saveProfile(token(req), req.body)));
  router.delete('/profiles/:id', run(req => service.deleteProfile(token(req), req.params.id)));
  router.get('/profiles/:id/library', run(req => service.library(token(req), req.params.id)));
  router.put('/profiles/:id/library', run(req => service.putLibrary(token(req), req.params.id, req.body?.revision, req.body?.state)));
  router.get('/sessions', run(async req => ({ devices: await service.devices(token(req)) })));
  router.delete('/sessions/:id', run(req => service.revokeDevice(token(req), req.params.id)));
  router.post('/device/start', createLimit, run(req => service.createDevice(req.body?.name)));
  router.post('/device/poll', pollLimit, run(req => service.pollDevice(req.body?.deviceId, req.body?.deviceSecret)));
  router.post('/device/ack', pollLimit, run(req => service.ackDevice(req.body?.deviceId, req.body?.deviceSecret)));
  router.post('/device/cancel', pollLimit, run(req => service.cancelDevice(req.body?.deviceId, req.body?.deviceSecret)));
  router.post('/device/preview', codeLimit, run(req => service.previewDevice(token(req), req.body?.code)));
  router.post('/device/approve', codeLimit, run(req => service.approveDevice(token(req), req.body?.code)));
  // Unknown routes never fall through to the scraper API or a login web page.
  router.use((_req, _res, next) => next(new ApiError(404, 'Ruta de cuentas no disponible')));
  return router;
}
module.exports = { accountsRoutes, configuredService };
