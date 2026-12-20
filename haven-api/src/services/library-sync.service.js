const crypto = require('node:crypto');
const fs = require('node:fs/promises');
const path = require('node:path');
const { ApiError } = require('../utils/api-error');

const EMPTY = () => ({ favorites: [], history: [], watched: [] });
const publicId = value => typeof value === 'string' && value.length <= 512 &&
  /^(?:[a-z][a-z0-9_-]*:)?(?:movie|series|anime)(?:@[a-z0-9_-]+)?:[^\s]+$/i.test(value) && !/^explore:/i.test(value);
const text = (value, max) => typeof value === 'string' && value.trim().length > 0 && value.length <= max;

/** Whitelist portable public data. Never store streams, headers, PINs or app settings. */
function normalizeLibrary(value) {
  if (!value || typeof value !== 'object' || !Array.isArray(value.favorites) ||
      !Array.isArray(value.history) || !Array.isArray(value.watched) ||
      value.favorites.length > 500 || value.history.length > 500 || value.watched.length > 10000 ||
      Buffer.byteLength(JSON.stringify(value)) > 512 * 1024) throw new ApiError(400, 'Biblioteca no valida o demasiado grande');
  const image = raw => {
    try { const url = new URL(raw); return url.protocol === 'https:' && !url.username && !url.password && !url.search && !url.hash ? url.href : null; }
    catch { return null; }
  };
  const favorites = value.favorites.map(item => {
    if (!publicId(item?.id) || !text(item.title, 300)) throw new ApiError(400, 'Favorito no valido');
    return { id: item.id, title: item.title, imageUrl: image(item.imageUrl) };
  });
  const history = value.history.map(item => {
    if (!publicId(item?.mediaId) || (item.episodeId != null && !publicId(item.episodeId)) ||
        ![item.positionMs, item.durationMs, item.updatedAt].every(Number.isSafeInteger) ||
        item.positionMs < 0 || item.durationMs < 0 || item.updatedAt < 0 ||
        item.positionMs > 7 * 86400000 || item.durationMs > 7 * 86400000) throw new ApiError(400, 'Progreso no valido');
    return { mediaId: item.mediaId, episodeId: item.episodeId ?? null,
      positionMs: item.durationMs ? Math.min(item.positionMs, item.durationMs) : item.positionMs,
      durationMs: item.durationMs, updatedAt: item.updatedAt };
  });
  const watched = value.watched.map(item => {
    if (!publicId(item?.mediaId) || !publicId(item.episodeId)) throw new ApiError(400, 'Episodio no valido');
    return { mediaId: item.mediaId, episodeId: item.episodeId };
  });
  const unique = (items, key) => [...new Map(items.map(item => [key(item), item])).values()];
  return { favorites: unique(favorites, x => x.id), history: unique(history, x => x.mediaId),
    watched: unique(watched, x => `${x.mediaId}\n${x.episodeId}`) };
}

class LibrarySyncStore {
  constructor({ now = Date.now, file = null, persist = null } = {}) {
    this.now = now; this.file = file; this.persist = persist;
    this.groups = new Map(); this.pairings = new Map(); this.tail = Promise.resolve();
    this.loaded = false;
  }
  async locked(action) {
    const result = this.tail.then(async () => {
      await this.load(); this.cleanup();
      const previousGroups = structuredClone(this.groups);
      const previousPairings = structuredClone(this.pairings);
      try { return await action(); }
      catch (error) { this.groups = previousGroups; this.pairings = previousPairings; throw error; }
    });
    this.tail = result.catch(() => {}); return result;
  }
  async load() {
    if (this.loaded) return;
    if (this.file) {
      try {
        const raw = await fs.readFile(this.file, 'utf8');
        if (Buffer.byteLength(raw) > 30 * 1024 * 1024) throw new Error('Oversized store');
        const records = JSON.parse(raw);
        if (!Array.isArray(records) || records.length > 50) throw new Error('Invalid store');
        const loaded = new Map();
        for (const group of records) {
          if (!text(group.id, 64) || !Number.isSafeInteger(group.revision) || !Number.isFinite(group.updatedAt) ||
              !Array.isArray(group.tokens) || group.tokens.length > 8 || !group.tokens.every(x => /^[a-f0-9]{64}$/.test(x))) throw new Error('Invalid group');
          loaded.set(group.id, { ...group, state: normalizeLibrary(group.state) });
        }
        this.groups = loaded;
      } catch (error) {
        if (error.code !== 'ENOENT') throw new ApiError(503, 'La biblioteca sincronizada no esta disponible');
      }
    }
    this.loaded = true;
  }
  cleanup() {
    for (const [code, value] of this.pairings) if (value.expiresAt <= this.now()) this.pairings.delete(code);
    for (const [id, group] of this.groups) if (this.now() - group.updatedAt > 30 * 86400000) this.groups.delete(id);
  }
  async save() {
    const payload = JSON.stringify([...this.groups.values()]);
    if (this.persist) await this.persist(payload);
    if (this.file) {
      await fs.mkdir(path.dirname(this.file), { recursive: true });
      const temp = `${this.file}.${crypto.randomBytes(6).toString('hex')}.tmp`;
      await fs.writeFile(temp, payload, { mode: 0o600 });
      try { await fs.rename(temp, this.file); }
      catch (error) { await fs.unlink(temp).catch(() => {}); throw error; }
    }
  }
  hash(token) {
    if (typeof token !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(token)) throw new ApiError(401, 'Vinculacion no valida');
    return crypto.createHash('sha256').update(token).digest('hex');
  }
  group(token) {
    const hash = this.hash(token);
    const group = [...this.groups.values()].find(item => item.tokens.includes(hash));
    if (!group) throw new ApiError(401, 'Vuelve a vincular este dispositivo');
    return group;
  }
  token(group) {
    const token = crypto.randomBytes(32).toString('base64url'); group.tokens.push(this.hash(token)); return token;
  }
  response(group) { return { revision: group.revision, state: structuredClone(group.state) }; }
  pairing(token) {
    return this.locked(async () => {
      let group; let deviceToken = token;
      if (token) group = this.group(token);
      else {
        if (this.groups.size >= 50) throw new ApiError(503, 'Vinculacion ocupada; vuelve a intentarlo mas tarde');
        group = { id: crypto.randomUUID(), revision: 0, state: EMPTY(), updatedAt: this.now(), tokens: [] };
        deviceToken = this.token(group); this.groups.set(group.id, group);
      }
      // A new code replaces this library's earlier unused code.
      for (const [code, pending] of this.pairings) if (pending.groupId === group.id) this.pairings.delete(code);
      let code;
      do { code = String(crypto.randomInt(0, 100000000)).padStart(8, '0'); } while (this.pairings.has(code));
      const expiresAt = this.now() + 5 * 60000;
      this.pairings.set(code, { groupId: group.id, expiresAt }); group.updatedAt = this.now();
      await this.save();
      return { code, expiresAt, deviceToken, ...this.response(group) };
    });
  }
  join(code) {
    return this.locked(async () => {
      const pending = this.pairings.get(code); const group = this.groups.get(pending?.groupId);
      if (!pending || !group) throw new ApiError(404, 'Codigo incorrecto o vencido');
      if (group.tokens.length >= 8) throw new ApiError(409, 'Limite de dispositivos vinculados alcanzado');
      this.pairings.delete(code); const deviceToken = this.token(group); group.updatedAt = this.now();
      await this.save(); return { deviceToken, ...this.response(group) };
    });
  }
  read(token) { return this.locked(() => this.response(this.group(token))); }
  write(token, revision, state) {
    return this.locked(async () => {
      const group = this.group(token);
      if (!Number.isSafeInteger(revision) || revision !== group.revision) throw new ApiError(409, 'La biblioteca cambio; vuelve a sincronizar');
      const normalized = normalizeLibrary(state);
      const previous = { ...group };
      group.state = normalized; group.revision++; group.updatedAt = this.now();
      try { await this.save(); } catch (error) { Object.assign(group, previous); throw error; }
      return this.response(group);
    });
  }
  unlink(token) {
    return this.locked(async () => {
      const group = this.group(token); const hash = this.hash(token);
      group.tokens = group.tokens.filter(x => x !== hash);
      if (!group.tokens.length) this.groups.delete(group.id);
      await this.save(); return { success: true };
    });
  }
}

module.exports = { LibrarySyncStore, normalizeLibrary };
