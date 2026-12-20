const express = require('express');
const rateLimit = require('express-rate-limit');
const path = require('node:path');
const { LibrarySyncStore } = require('../services/library-sync.service');
const { ApiError } = require('../utils/api-error');

function librarySyncRoutes(store = new LibrarySyncStore({ file: path.join(__dirname, '../../.cache/library-sync.json') })) {
  const router = express.Router();
  router.use((_req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });
  // Pairing limits stay enabled even when scraper limits are disabled for local development.
  const pairLimit = rateLimit({ windowMs: 60000, max: 5, standardHeaders: true, legacyHeaders: false,
    message: { success: false, message: 'Espera un minuto antes de intentar vincular de nuevo' } });
  const token = req => {
    const value = req.get('Authorization');
    if (!value) return null;
    if (!value.startsWith('Bearer ')) throw new ApiError(401, 'Vinculacion no valida');
    return value.slice(7);
  };
  const run = handler => async (req, res, next) => {
    try { res.json({ success: true, ...await handler(req) }); } catch (error) { next(error); }
  };
  router.post('/pairings', pairLimit, run(req => store.pairing(token(req))));
  router.post('/join', pairLimit, run(req => {
    if (!/^\d{8}$/.test(req.body?.code)) throw new ApiError(400, 'Escribe los ocho digitos del codigo');
    return store.join(req.body.code);
  }));
  router.get('/state', run(req => store.read(token(req))));
  router.put('/state', run(req => store.write(token(req), req.body?.revision, req.body?.state)));
  router.delete('/device', run(req => store.unlink(token(req))));
  return router;
}
module.exports = { librarySyncRoutes };
