const crypto = require('node:crypto');
const { ApiError } = require('../utils/api-error');
const { normalizeLibrary } = require('./library-sync.service');
const hash = value => crypto.createHash('sha256').update(value).digest('hex');
const secret = () => crypto.randomBytes(32).toString('base64url');
const uuid = value => typeof value === 'string' && /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(value);
const cleanName = value => (typeof value === 'string' ? value : '').replace(/[\u0000-\u001f\u007f]/g, '').trim().slice(0, 60) || 'Dispositivo HAVEN';

class AccountService {
  constructor({ supabase, store, now = Date.now, googleClientId = null, enabled = false, passwordAuthEnabled = false } = {}) {
    this.supabase = supabase; this.store = store; this.now = now;
    this.googleClientId = googleClientId; this.enabled = enabled;
    this.passwordAuthEnabled = passwordAuthEnabled;
    this.challenges = new Map(); this.pending = new Map();
  }
  config() {
    if (!this.enabled) return { enabled: false, googleClientId: null };
    return {
      enabled: true,
      googleClientId: this.googleClientId || null,
      passwordAuthEnabled: Boolean(this.passwordAuthEnabled),
      googleAuthEnabled: Boolean(this.googleClientId),
    };
  }
  ready() { if (!this.enabled) throw new ApiError(503, 'Las cuentas aún no están configuradas. Puedes usar tus perfiles locales'); }
  googleReady() {
    this.ready();
    if (!this.googleClientId) throw new ApiError(503, 'El acceso con Google aún no está activado en el servidor');
  }
  passwordReady() {
    this.ready();
    if (!this.passwordAuthEnabled || typeof this.supabase?.register !== 'function' || typeof this.supabase?.signInWithPassword !== 'function') {
      throw new ApiError(503, 'El acceso con correo y usuario no está disponible');
    }
  }
  cleanup() {
    for (const [id, item] of this.challenges) if (item.expiresAt <= this.now()) this.challenges.delete(id);
    for (const [id, item] of this.pending) if (item.expiresAt <= this.now()) this.pending.delete(id);
  }
  challenge() {
    this.googleReady(); this.cleanup();
    if (this.challenges.size >= 200) throw new ApiError(429, 'Espera antes de volver a iniciar sesión');
    const challengeId = crypto.randomUUID(); const nonce = secret(); const expiresAt = this.now() + 300000;
    this.challenges.set(challengeId, { nonce, expiresAt }); return { challengeId, nonce, expiresAt, googleClientId: this.googleClientId };
  }
  validateGrant(grant, owner) {
    if (!uuid(grant?.user?.id) || (owner && grant.user.id !== owner) || typeof grant.access_token !== 'string' ||
        typeof grant.refresh_token !== 'string' || !Number.isFinite(grant.expires_in) || grant.expires_in <= 0) {
      throw new ApiError(401, 'No se pudo verificar tu identidad');
    }
    const username = typeof grant.user.username === 'string' && grant.user.username.trim()
      ? grant.user.username.trim().slice(0, 24)
      : null;
    return { user: { id: grant.user.id, email: String(grant.user.email || '').slice(0, 320), ...(username ? { username } : {}) },
      access_token: grant.access_token, refresh_token: grant.refresh_token,
      expiresAt: this.now() + Math.min(grant.expires_in, 86400) * 1000 };
  }
  mint(data, owner, name, provisional = false) {
    for (const [key, session] of Object.entries(data.sessions)) if (session.expiresAt <= this.now()) delete data.sessions[key];
    if (Object.values(data.sessions).filter(s => s.owner === owner).length >= 20) throw new ApiError(409, 'Has alcanzado el límite de dispositivos. Cierra una sesión');
    const token = secret(); const id = crypto.randomUUID();
    data.sessions[hash(token)] = { id, owner, name: cleanName(name), createdAt: this.now(), provisional,
      expiresAt: this.now() + (provisional ? 300000 : 30 * 86400000) };
    return token;
  }
  async finalizeSignIn(rawGrant, deviceName) {
    const auth = this.validateGrant(rawGrant);
    await this.supabase.ensureProfile(auth);
    const profiles = this.mapProfiles(await this.supabase.profiles(auth));
    const sessionToken = await this.store.transaction(data => {
      if (!data.accounts[auth.user.id] && Object.keys(data.accounts).length >= 100) throw new ApiError(503, 'Servidor de cuentas ocupado');
      data.accounts[auth.user.id] = auth; return this.mint(data, auth.user.id, deviceName);
    });
    return { sessionToken, user: auth.user, profiles };
  }
  async signIn({ challengeId, idToken, deviceName } = {}) {
    this.googleReady(); this.cleanup();
    const challenge = this.challenges.get(challengeId); this.challenges.delete(challengeId);
    if (!challenge || typeof idToken !== 'string' || idToken.length > 16000) throw new ApiError(401, 'Vuelve a iniciar sesión con Google');
    return this.finalizeSignIn(await this.supabase.signIn(idToken, challenge.nonce), deviceName);
  }
  async register({ email, username, password, deviceName } = {}) {
    this.passwordReady();
    return this.finalizeSignIn(await this.supabase.register({ email, username, password }), deviceName);
  }
  async login({ identifier, password, deviceName } = {}) {
    this.passwordReady();
    return this.finalizeSignIn(await this.supabase.signInWithPassword({ identifier, password }), deviceName);
  }
  async authorized(token) {
    this.ready();
    if (typeof token !== 'string' || !/^[A-Za-z0-9_-]{43}$/.test(token)) throw new ApiError(401, 'Inicia sesión para continuar');
    return this.store.transaction(async data => {
      const session = data.sessions[hash(token)];
      if (!session || session.expiresAt <= this.now()) throw new ApiError(401, 'Vuelve a iniciar sesión');
      if (session.provisional) {
        session.provisional = false; session.expiresAt = this.now() + 30 * 86400000;
      }
      let auth = data.accounts[session.owner];
      if (!auth) throw new ApiError(401, 'Vuelve a iniciar sesión');
      if (auth.expiresAt <= this.now() + 60000) {
        auth = this.validateGrant(await this.supabase.refresh(auth.refresh_token), session.owner);
        data.accounts[session.owner] = auth;
      }
      return { auth: structuredClone(auth), session: { ...session } };
    });
  }
  mapProfiles(profiles) {
    if (!Array.isArray(profiles) || !profiles.length || profiles.length > 5 || profiles.some(p => !uuid(p.id))) throw new ApiError(502, 'Respuesta de perfiles no válida');
    return profiles.map(p => ({ id: p.id, name: p.name, avatarId: p.avatar_id }));
  }
  async me(token) {
    const { auth } = await this.authorized(token);
    return { user: auth.user, profiles: this.mapProfiles(await this.supabase.profiles(auth)) };
  }
  async saveProfile(token, { id = null, name, avatarId } = {}) {
    if (id != null && !uuid(id)) throw new ApiError(400, 'Perfil no válido');
    const { auth } = await this.authorized(token);
    await this.supabase.updateProfile(auth, id, name, avatarId);
    return { profiles: this.mapProfiles(await this.supabase.profiles(auth)) };
  }
  async deleteProfile(token, id) {
    if (!uuid(id)) throw new ApiError(400, 'Perfil no válido');
    const { auth } = await this.authorized(token); await this.supabase.deleteProfile(auth, id);
    return { profiles: this.mapProfiles(await this.supabase.profiles(auth)) };
  }
  async profileAuth(token, id) {
    if (!uuid(id)) throw new ApiError(404, 'Perfil no disponible');
    const { auth } = await this.authorized(token);
    if (!(await this.supabase.profiles(auth)).some(p => p.id === id)) throw new ApiError(404, 'Perfil no disponible');
    return auth;
  }
  async library(token, id) { return this.supabase.library(await this.profileAuth(token, id), id); }
  async putLibrary(token, id, revision, state) {
    if (!Number.isSafeInteger(revision) || revision < 0) throw new ApiError(400, 'Revisión no válida');
    const safe = normalizeLibrary(state);
    return this.supabase.putLibrary(await this.profileAuth(token, id), id, revision, safe);
  }
  createDevice(name) {
    this.ready(); this.cleanup();
    if (this.pending.size >= 200) throw new ApiError(429, 'Espera antes de crear otro código');
    const alphabet = 'ABCDEFGHJKMNPQRSTVWXYZ23456789'; let code;
    do { code = Array.from({ length: 8 }, () => alphabet[crypto.randomInt(alphabet.length)]).join(''); }
    while ([...this.pending.values()].some(p => p.code === code));
    const deviceId = crypto.randomUUID(); const deviceSecret = secret(); const expiresAt = this.now() + 300000;
    this.pending.set(deviceId, { code, secretHash: hash(deviceSecret), expiresAt, name: cleanName(name), approved: null });
    return { deviceId, deviceSecret, code, expiresAt, qrPayload: `HAVEN:LINK:${code}`, intervalSeconds: 3 };
  }
  pendingDevice(id, deviceSecret) {
    this.cleanup(); const device = this.pending.get(id);
    if (!device) throw new ApiError(410, 'El código caducó. Genera uno nuevo');
    if (typeof deviceSecret !== 'string' || !crypto.timingSafeEqual(Buffer.from(hash(deviceSecret)), Buffer.from(device.secretHash))) throw new ApiError(401, 'Vinculación no válida');
    return device;
  }
  byCode(raw) {
    this.cleanup(); const code = typeof raw === 'string' ? raw.replace(/[\s-]/g, '').toUpperCase() : '';
    if (!/^[A-Z2-9]{8}$/.test(code)) throw new ApiError(400, 'Escribe los ocho caracteres del código');
    const entry = [...this.pending.entries()].find(([, p]) => p.code === code);
    if (!entry || entry[1].approved) throw new ApiError(410, 'El código caducó o ya fue utilizado');
    return { id: entry[0], device: entry[1] };
  }
  async previewDevice(token, code) {
    await this.authorized(token); const { device } = this.byCode(code);
    return { name: device.name, expiresAt: device.expiresAt };
  }
  async approveDevice(token, code) {
    const { auth } = await this.authorized(token); const { device } = this.byCode(code);
    // Mark immediately, before any asynchronous persistence; two approvals cannot mint two sessions.
    device.approved = { status: 'issuing' };
    try {
      const profiles = this.mapProfiles(await this.supabase.profiles(auth));
      if (![...this.pending.values()].includes(device) || device.expiresAt <= this.now()) throw new ApiError(410, 'La vinculación se canceló o caducó');
      const sessionToken = await this.store.transaction(data => this.mint(data, auth.user.id, device.name, true));
      if (![...this.pending.values()].includes(device) || device.expiresAt <= this.now()) {
        await this.store.transaction(data => { delete data.sessions[hash(sessionToken)]; });
        throw new ApiError(410, 'La vinculación se canceló o caducó');
      }
      device.approved = { status: 'approved', sessionToken, user: auth.user, profiles };
      return { approved: true };
    } catch (error) { device.approved = null; throw error; }
  }
  async pollDevice(id, deviceSecret) {
    const device = this.pendingDevice(id, deviceSecret);
    return device.approved?.status === 'approved' ? { ...device.approved } : { status: 'pending' };
  }
  async ackDevice(id, deviceSecret) {
    const device = this.pendingDevice(id, deviceSecret);
    if (!device.approved?.sessionToken) throw new ApiError(409, 'El dispositivo aún no está autorizado');
    await this.store.transaction(data => {
      const session = data.sessions[hash(device.approved.sessionToken)];
      if (!session || session.expiresAt <= this.now()) throw new ApiError(410, 'La vinculación caducó');
      session.provisional = false; session.expiresAt = this.now() + 30 * 86400000;
    });
    this.pending.delete(id); return { acknowledged: true };
  }
  async cancelDevice(id, deviceSecret) {
    const device = this.pendingDevice(id, deviceSecret);
    if (device.approved?.sessionToken) await this.store.transaction(data => { delete data.sessions[hash(device.approved.sessionToken)]; });
    this.pending.delete(id); return { cancelled: true };
  }
  async devices(token) {
    const { session } = await this.authorized(token);
    return this.store.transaction(data => Object.values(data.sessions).filter(s => s.owner === session.owner && s.expiresAt > this.now())
      .map(s => ({ id: s.id, name: s.name, createdAt: s.createdAt, expiresAt: s.expiresAt, current: s.id === session.id })));
  }
  async revokeDevice(token, id) {
    const { session } = await this.authorized(token);
    await this.store.transaction(data => {
      const entry = Object.entries(data.sessions).find(([, s]) => s.id === id && s.owner === session.owner);
      if (!entry) throw new ApiError(404, 'Dispositivo no disponible'); delete data.sessions[entry[0]];
    });
    return { revoked: true };
  }
  async logout(token) { const { session } = await this.authorized(token); return this.revokeDevice(token, session.id); }
}
module.exports = { AccountService };
