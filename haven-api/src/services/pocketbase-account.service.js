const crypto = require('node:crypto');
const { ApiError } = require('../utils/api-error');

const AVATARS = new Set(['orbit', 'fox', 'owl', 'robot', 'cat', 'ghost', 'manta', 'bear']);
const GOOGLE_JWKS_URL = 'https://www.googleapis.com/oauth2/v3/certs';
const GOOGLE_ISSUERS = new Set(['https://accounts.google.com', 'accounts.google.com']);
const PUBLIC_MEDIA_ID_RE = /^(?:[a-z][a-z0-9_-]*:)?(?:movie|series|anime)(?:@[a-z0-9_-]+)?:[^\s]+$/i;
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const USERNAME_RE = /^[a-z0-9._-]{3,24}$/;
const UUID_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;

const defaultJwksCache = new Map();

function decodeBase64UrlJson(segment) {
  try {
    return JSON.parse(Buffer.from(segment, 'base64url').toString('utf8'));
  } catch {
    throw new ApiError(401, 'Token de Google no válido');
  }
}

async function fetchGoogleJwks(fetchImpl, jwksCache, forceRefresh = false) {
  const cached = jwksCache.get('google');
  const now = Date.now();
  if (!forceRefresh && cached && cached.expiresAt > now) {
    return cached.keys;
  }
  let res;
  try {
    res = await fetchImpl(GOOGLE_JWKS_URL, { redirect: 'error', signal: AbortSignal.timeout(8000) });
  } catch {
    throw new ApiError(503, 'No se pudo verificar el acceso con Google');
  }
  if (!res.ok) throw new ApiError(503, 'No se pudo verificar el acceso con Google');
  const body = await res.json().catch(() => null);
  if (!Array.isArray(body?.keys) || !body.keys.length) {
    throw new ApiError(503, 'Claves públicas de Google no disponibles');
  }
  jwksCache.set('google', { keys: body.keys, expiresAt: now + 60 * 60 * 1000 });
  return body.keys;
}

/**
 * Cryptographically verifies a Google Sign-In ID token (RS256) against Google's official JWKS
 * and enforces exact audience, issuer, expiry, verified email, and SHA-256 hex nonce matching.
 */
async function verifyGoogleIdToken(idToken, rawNonce, clientId, { fetchImpl = fetch, jwksCache = defaultJwksCache } = {}) {
  if (typeof idToken !== 'string' || typeof rawNonce !== 'string' || !clientId) {
    throw new ApiError(401, 'No se pudo verificar tu identidad con Google');
  }
  const parts = idToken.split('.');
  if (parts.length !== 3) throw new ApiError(401, 'Token de Google no válido');
  const [headerSeg, payloadSeg, sigSeg] = parts;
  const header = decodeBase64UrlJson(headerSeg);
  const payload = decodeBase64UrlJson(payloadSeg);
  if (header?.alg !== 'RS256' || typeof header?.kid !== 'string' || !header.kid) {
    throw new ApiError(401, 'Token de Google no válido');
  }

  let keys = await fetchGoogleJwks(fetchImpl, jwksCache, false);
  let jwk = keys.find(k => k.kid === header.kid);
  if (!jwk) {
    keys = await fetchGoogleJwks(fetchImpl, jwksCache, true);
    jwk = keys.find(k => k.kid === header.kid);
  }
  if (!jwk) throw new ApiError(401, 'Firma de Google no reconocida');

  let verified = false;
  try {
    const publicKey = crypto.createPublicKey({ key: jwk, format: 'jwk' });
    const sig = Buffer.from(sigSeg, 'base64url');
    verified = crypto.verify('RSA-SHA256', Buffer.from(`${headerSeg}.${payloadSeg}`), publicKey, sig);
  } catch {
    verified = false;
  }
  if (!verified) throw new ApiError(401, 'Firma de Google no válida');

  const nowSec = Math.floor(Date.now() / 1000);
  if (!GOOGLE_ISSUERS.has(payload?.iss)) throw new ApiError(401, 'Emisor de Google no válido');
  if (payload?.aud !== clientId) throw new ApiError(401, 'Cliente de Google no autorizado');
  if (typeof payload?.exp !== 'number' || payload.exp <= nowSec - 30) throw new ApiError(401, 'La sesión de Google expiró');
  if (payload?.email_verified !== true || typeof payload?.email !== 'string' || typeof payload?.sub !== 'string' || !payload.sub) {
    throw new ApiError(401, 'La cuenta de Google no tiene correo verificado');
  }

  const expectedNonce = crypto.createHash('sha256').update(rawNonce).digest('hex');
  const actualNonce = typeof payload?.nonce === 'string' ? payload.nonce : '';
  const validNonce =
    actualNonce.length === expectedNonce.length &&
    crypto.timingSafeEqual(Buffer.from(actualNonce), Buffer.from(expectedNonce));
  if (!validNonce) throw new ApiError(401, 'Nonce de Google no válido');

  return { sub: payload.sub, email: payload.email.trim().toLowerCase() };
}

function escapeFilterValue(value) {
  return String(value).replace(/\\/g, '\\\\').replace(/"/g, '\\"');
}

function validatePublicLibraryState(state) {
  if (!state || typeof state !== 'object' || Array.isArray(state)) {
    throw new ApiError(400, 'Biblioteca no válida');
  }
  if (Buffer.byteLength(JSON.stringify(state), 'utf8') > 524288) {
    throw new ApiError(400, 'La biblioteca supera el límite permitido');
  }
  for (const key of Object.keys(state)) {
    if (!['favorites', 'history', 'watched'].includes(key)) {
      throw new ApiError(400, 'Campos de biblioteca no permitidos');
    }
  }
  const isPublicId = value =>
    typeof value === 'string' &&
    value.length >= 1 &&
    value.length <= 512 &&
    !/^explore:/i.test(value) &&
    PUBLIC_MEDIA_ID_RE.test(value);

  for (const section of ['favorites', 'history', 'watched']) {
    const list = state[section];
    if (!Array.isArray(list)) throw new ApiError(400, 'Lista de biblioteca no válida');
    if (list.length > (section === 'watched' ? 10000 : 500)) throw new ApiError(400, 'Límite de biblioteca alcanzado');
    for (const item of list) {
      if (!item || typeof item !== 'object' || Array.isArray(item)) throw new ApiError(400, 'Registro no válido');
      if (section === 'favorites') {
        if (!isPublicId(item.id) || typeof item.title !== 'string' || item.title.length < 1 || item.title.length > 300) {
          throw new ApiError(400, 'Favorito no válido');
        }
      } else {
        if (!isPublicId(item.mediaId)) throw new ApiError(400, 'Contenido no válido');
        if ((section === 'watched' || item.episodeId != null) && !isPublicId(item.episodeId)) {
          throw new ApiError(400, 'Episodio no válido');
        }
      }
    }
  }
}

class PocketBaseAccounts {
  constructor({ url, adminEmail, adminPassword, googleClientId = null, fetchImpl = fetch } = {}) {
    this.url = url?.replace(/\/$/, '');
    this.adminEmail = adminEmail;
    this.adminPassword = adminPassword;
    this.googleClientId = googleClientId;
    this.fetch = fetchImpl;
    this.adminToken = null;
    this.adminTokenExpiresAt = 0;
    this.adminAuthPromise = null;
    this.userLocks = new Map();
    this.jwksCache = defaultJwksCache;
  }

  withUserLock(userKey, action) {
    const prev = this.userLocks.get(userKey) || Promise.resolve();
    const next = prev.then(action, action);
    const tail = next.catch(() => {});
    this.userLocks.set(userKey, tail);
    tail.finally(() => {
      if (this.userLocks.get(userKey) === tail) this.userLocks.delete(userKey);
    });
    return next;
  }

  async pbFetch(route, { method = 'GET', token, body } = {}) {
    let response;
    try {
      response = await this.fetch(this.url + route, {
        method,
        redirect: 'error',
        signal: AbortSignal.timeout(10000),
        headers: {
          'Content-Type': 'application/json',
          ...(token ? { Authorization: token } : {}),
        },
        ...(body != null ? { body: JSON.stringify(body) } : {}),
      });
    } catch {
      throw new ApiError(503, 'No se pudo conectar con el servicio de cuentas');
    }
    const text = await response.text();
    let json = null;
    try {
      json = text ? JSON.parse(text) : null;
    } catch {
      throw new ApiError(502, 'Respuesta de cuentas no válida');
    }
    return { status: response.status, ok: response.ok, data: json };
  }

  async getAdminToken(force = false) {
    const now = Date.now();
    if (!force && this.adminToken && this.adminTokenExpiresAt > now + 60000) {
      return this.adminToken;
    }
    if (!this.adminAuthPromise) {
      this.adminAuthPromise = (async () => {
        const res = await this.pbFetch('/api/collections/_superusers/auth-with-password', {
          method: 'POST',
          body: { identity: this.adminEmail, password: this.adminPassword },
        });
        if (!res.ok || !res.data?.token) {
          throw new ApiError(503, 'El servicio de cuentas no pudo autenticarse con PocketBase');
        }
        this.adminToken = res.data.token;
        this.adminTokenExpiresAt = Date.now() + 20 * 60 * 1000;
        return this.adminToken;
      })().finally(() => {
        this.adminAuthPromise = null;
      });
    }
    return this.adminAuthPromise;
  }

  async adminRequest(route, { method = 'GET', body } = {}) {
    let token = await this.getAdminToken(false);
    let res = await this.pbFetch(route, { method, token, body });
    if (res.status === 401) {
      token = await this.getAdminToken(true);
      res = await this.pbFetch(route, { method, token, body });
    }
    return res;
  }

  async ensureUserUid(record) {
    if (record?.haven_uid && UUID_RE.test(record.haven_uid)) return record;
    const havenUid = crypto.randomUUID();
    const patch = await this.adminRequest(`/api/collections/users/records/${record.id}`, {
      method: 'PATCH',
      body: { haven_uid: havenUid },
    });
    if (!patch.ok) throw new ApiError(503, 'No se pudo inicializar el identificador de la cuenta');
    return patch.data;
  }

  toGrant(record) {
    return {
      user: {
        id: record.haven_uid,
        email: String(record.email || ''),
        ...(record.username ? { username: String(record.username) } : {}),
      },
      access_token: `pb:${record.id}`,
      refresh_token: `pb:${record.id}`,
      expires_in: 86400,
    };
  }

  pbUserIdFromAuth(auth) {
    const raw = String(auth?.access_token || '');
    if (!raw.startsWith('pb:') || raw.length < 6) throw new ApiError(401, 'Vuelve a iniciar sesión');
    return raw.slice(3);
  }

  async register({ email, username, password } = {}) {
    const cleanEmail = typeof email === 'string' ? email.trim().toLowerCase() : '';
    const cleanUsername = typeof username === 'string' ? username.trim().toLowerCase() : '';
    const cleanPassword = typeof password === 'string' ? password : '';

    if (!EMAIL_RE.test(cleanEmail) || cleanEmail.length > 320) {
      throw new ApiError(400, 'Escribe un correo electrónico válido');
    }
    if (!USERNAME_RE.test(cleanUsername)) {
      throw new ApiError(400, 'El nombre de usuario debe tener entre 3 y 24 caracteres (letras, números, . _ -)');
    }
    if (cleanPassword.length < 8 || cleanPassword.length > 72) {
      throw new ApiError(400, 'La contraseña debe tener entre 8 y 72 caracteres');
    }

    const res = await this.adminRequest('/api/collections/users/records', {
      method: 'POST',
      body: {
        email: cleanEmail,
        username: cleanUsername,
        name: cleanUsername,
        haven_uid: crypto.randomUUID(),
        password: cleanPassword,
        passwordConfirm: cleanPassword,
        emailVisibility: false,
        verified: true,
      },
    });
    if (!res.ok) {
      if (res.status === 400) {
        const fields = res.data?.data || {};
        if (fields.email?.code === 'validation_not_unique') {
          throw new ApiError(409, 'Ese correo electrónico ya está registrado');
        }
        if (fields.username?.code === 'validation_not_unique') {
          throw new ApiError(409, 'Ese nombre de usuario ya está en uso');
        }
        throw new ApiError(400, 'Revisa los datos de registro');
      }
      throw new ApiError(503, 'No se pudo crear la cuenta en este momento');
    }
    return this.toGrant(res.data);
  }

  async signInWithPassword({ identifier, password } = {}) {
    const identity = typeof identifier === 'string' ? identifier.trim().toLowerCase() : '';
    const cleanPassword = typeof password === 'string' ? password : '';
    if (!identity || !cleanPassword || cleanPassword.length > 72) {
      throw new ApiError(400, 'Escribe tu correo o nombre de usuario y contraseña');
    }
    const res = await this.pbFetch('/api/collections/users/auth-with-password', {
      method: 'POST',
      body: { identity, password: cleanPassword },
    });
    if (!res.ok || !res.data?.record) {
      if (res.status === 400 || res.status === 401) {
        throw new ApiError(401, 'Correo, usuario o contraseña incorrectos');
      }
      throw new ApiError(503, 'No se pudo iniciar sesión en este momento');
    }
    const record = await this.ensureUserUid(res.data.record);
    return this.toGrant(record);
  }

  async signIn(idToken, rawNonce) {
    if (!this.googleClientId) {
      throw new ApiError(503, 'El acceso con Google aún no está activado');
    }
    const claims = await verifyGoogleIdToken(idToken, rawNonce, this.googleClientId, {
      fetchImpl: this.fetch,
      jwksCache: this.jwksCache,
    });

    const subFilter = encodeURIComponent(`google_sub="${escapeFilterValue(claims.sub)}"`);
    let found = await this.adminRequest(`/api/collections/users/records?filter=${subFilter}&perPage=1`);
    let record = found.ok ? found.data?.items?.[0] : null;

    if (!record) {
      const emailFilter = encodeURIComponent(`email="${escapeFilterValue(claims.email)}"`);
      const byEmail = await this.adminRequest(`/api/collections/users/records?filter=${emailFilter}&perPage=1`);
      record = byEmail.ok ? byEmail.data?.items?.[0] : null;
      if (record) {
        const patch = await this.adminRequest(`/api/collections/users/records/${record.id}`, {
          method: 'PATCH',
          body: { google_sub: claims.sub, verified: true, ...(record.haven_uid ? {} : { haven_uid: crypto.randomUUID() }) },
        });
        if (!patch.ok) throw new ApiError(503, 'No se pudo vincular tu cuenta con Google');
        record = patch.data;
      }
    }

    if (!record) {
      const randomPassword = `${crypto.randomBytes(24).toString('base64url')}Aa1!`;
      const created = await this.adminRequest('/api/collections/users/records', {
        method: 'POST',
        body: {
          email: claims.email,
          google_sub: claims.sub,
          haven_uid: crypto.randomUUID(),
          password: randomPassword,
          passwordConfirm: randomPassword,
          emailVisibility: false,
          verified: true,
        },
      });
      if (!created.ok) throw new ApiError(503, 'No se pudo crear la cuenta con Google');
      record = created.data;
    }

    record = await this.ensureUserUid(record);
    return this.toGrant(record);
  }

  async refresh(refreshToken) {
    const raw = String(refreshToken || '');
    if (!raw.startsWith('pb:') || raw.length < 6) throw new ApiError(401, 'Vuelve a iniciar sesión');
    const pbId = raw.slice(3);
    const res = await this.adminRequest(`/api/collections/users/records/${encodeURIComponent(pbId)}`);
    if (!res.ok || !res.data) throw new ApiError(401, 'Vuelve a iniciar sesión');
    const record = await this.ensureUserUid(res.data);
    return this.toGrant(record);
  }

  async listProfileRecords(pbUserId) {
    const filter = encodeURIComponent(`owner="${escapeFilterValue(pbUserId)}"`);
    const res = await this.adminRequest(`/api/collections/haven_profiles/records?filter=${filter}&sort=position,id&perPage=10`);
    if (!res.ok) throw new ApiError(503, 'No se pudieron consultar los perfiles');
    return res.data?.items || [];
  }

  async ensureProfile(auth) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    return this.withUserLock(pbUserId, async () => {
      const items = await this.listProfileRecords(pbUserId);
      if (items.length > 0) return;
      const created = await this.adminRequest('/api/collections/haven_profiles/records', {
        method: 'POST',
        body: {
          profile_uid: crypto.randomUUID(),
          owner: pbUserId,
          name: 'Principal',
          avatar_id: 'orbit',
          position: 0,
        },
      });
      if (!created.ok) throw new ApiError(503, 'No se pudo crear el perfil principal');
    });
  }

  async profiles(auth) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    const items = await this.listProfileRecords(pbUserId);
    return items.map(item => ({
      id: item.profile_uid,
      name: item.name,
      avatar_id: item.avatar_id,
      position: item.position ?? 0,
    }));
  }

  async updateProfile(auth, id, name, avatar) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    const cleanName = typeof name === 'string' ? name.replace(/\s+/g, ' ').trim() : '';
    if (!cleanName || cleanName.length > 24 || /[\u0000-\u001f\u007f]/.test(cleanName) || !AVATARS.has(avatar)) {
      throw new ApiError(400, 'Revisa el nombre y avatar del perfil');
    }
    return this.withUserLock(pbUserId, async () => {
      const items = await this.listProfileRecords(pbUserId);
      const duplicate = items.some(
        item => item.profile_uid !== id && item.name.toLowerCase() === cleanName.toLowerCase(),
      );
      if (duplicate) throw new ApiError(400, 'Ya existe un perfil con ese nombre');

      if (!id) {
        if (items.length >= 5) throw new ApiError(400, 'Revisa el nombre del perfil y el límite de cinco perfiles');
        const nextPos = items.reduce((max, item) => Math.max(max, Number(item.position || 0)), -1) + 1;
        const created = await this.adminRequest('/api/collections/haven_profiles/records', {
          method: 'POST',
          body: {
            profile_uid: crypto.randomUUID(),
            owner: pbUserId,
            name: cleanName,
            avatar_id: avatar,
            position: nextPos,
          },
        });
        if (!created.ok) throw new ApiError(400, 'Revisa el nombre del perfil y el límite de cinco perfiles');
        return created.data.profile_uid;
      }

      const target = items.find(item => item.profile_uid === id);
      if (!target) throw new ApiError(404, 'Perfil no disponible');
      const updated = await this.adminRequest(`/api/collections/haven_profiles/records/${target.id}`, {
        method: 'PATCH',
        body: { name: cleanName, avatar_id: avatar },
      });
      if (!updated.ok) throw new ApiError(400, 'No se pudo actualizar el perfil');
      return target.profile_uid;
    });
  }

  async deleteProfile(auth, id) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    return this.withUserLock(pbUserId, async () => {
      const items = await this.listProfileRecords(pbUserId);
      const target = items.find(item => item.profile_uid === id);
      if (!target) throw new ApiError(404, 'Perfil no disponible');
      if (items.length <= 1) throw new ApiError(400, 'Debe quedar al menos un perfil');
      const deleted = await this.adminRequest(`/api/collections/haven_profiles/records/${target.id}`, {
        method: 'DELETE',
      });
      if (!deleted.ok) throw new ApiError(503, 'No se pudo eliminar el perfil');
    });
  }

  async findOwnedProfileRecord(pbUserId, profileUid) {
    const items = await this.listProfileRecords(pbUserId);
    const target = items.find(item => item.profile_uid === profileUid);
    if (!target) throw new ApiError(404, 'Perfil no disponible');
    return target;
  }

  async library(auth, profileUid) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    const profile = await this.findOwnedProfileRecord(pbUserId, profileUid);
    const filter = encodeURIComponent(`profile="${escapeFilterValue(profile.id)}" && owner="${escapeFilterValue(pbUserId)}"`);
    const res = await this.adminRequest(`/api/collections/haven_libraries/records?filter=${filter}&perPage=1`);
    if (!res.ok) throw new ApiError(503, 'No se pudo consultar la biblioteca');
    const row = res.data?.items?.[0];
    if (!row) return { revision: 0, state: { favorites: [], history: [], watched: [] } };
    return {
      revision: Number(row.revision || 0),
      state: row.state || { favorites: [], history: [], watched: [] },
    };
  }

  async putLibrary(auth, profileUid, revision, state) {
    const pbUserId = this.pbUserIdFromAuth(auth);
    validatePublicLibraryState(state);
    return this.withUserLock(pbUserId, async () => {
      const profile = await this.findOwnedProfileRecord(pbUserId, profileUid);
      const filter = encodeURIComponent(`profile="${escapeFilterValue(profile.id)}" && owner="${escapeFilterValue(pbUserId)}"`);
      const existingRes = await this.adminRequest(`/api/collections/haven_libraries/records?filter=${filter}&perPage=1`);
      if (!existingRes.ok) throw new ApiError(503, 'No se pudo actualizar la biblioteca');
      const row = existingRes.data?.items?.[0];
      const previousRevision = Number(row?.revision || 0);
      if (revision !== previousRevision) {
        throw new ApiError(409, 'La biblioteca cambió. Vuelve a sincronizar');
      }
      const nextRevision = previousRevision + 1;
      const saved = row
        ? await this.adminRequest(`/api/collections/haven_libraries/records/${row.id}`, {
            method: 'PATCH',
            body: { revision: nextRevision, state },
          })
        : await this.adminRequest('/api/collections/haven_libraries/records', {
            method: 'POST',
            body: { profile: profile.id, owner: pbUserId, revision: nextRevision, state },
          });
      if (!saved.ok) throw new ApiError(503, 'No se pudo guardar la biblioteca');
      return { revision: Number(saved.data.revision), state: saved.data.state };
    });
  }
}

module.exports = { PocketBaseAccounts, verifyGoogleIdToken, AVATARS };
