const crypto = require('node:crypto');
const fs = require('node:fs/promises');
const path = require('node:path');
const { ApiError } = require('../utils/api-error');
const AAD = Buffer.from('HAVEN account sessions v1');

/** Server-only encrypted Supabase grants and hashed HAVEN device credentials. */
class IdentityStore {
  constructor({ file = null, key } = {}) {
    this.file = file; this.key = key; this.loaded = false;
    this.data = { accounts: {}, sessions: {} }; this.tail = Promise.resolve();
  }
  async load() {
    if (this.loaded) return;
    if (this.file) {
      try {
        const encoded = await fs.readFile(this.file);
        if (encoded.length > 4 * 1024 * 1024) throw new Error('Oversized identity store');
        const value = JSON.parse(encoded.toString());
        const decipher = crypto.createDecipheriv('aes-256-gcm', this.key, Buffer.from(value.iv, 'base64'));
        decipher.setAAD(AAD); decipher.setAuthTag(Buffer.from(value.tag, 'base64'));
        const data = JSON.parse(Buffer.concat([decipher.update(Buffer.from(value.data, 'base64')), decipher.final()]).toString());
        if (data.version !== 1 || !data.accounts || !data.sessions) throw new Error('Invalid identity store');
        this.data = { accounts: data.accounts, sessions: data.sessions };
      } catch (error) {
        if (error.code !== 'ENOENT') throw new ApiError(503, 'No se pudieron abrir las sesiones. Revisa la configuración del servidor');
      }
    }
    this.loaded = true;
  }
  async save() {
    if (!this.file) return;
    const iv = crypto.randomBytes(12); const cipher = crypto.createCipheriv('aes-256-gcm', this.key, iv); cipher.setAAD(AAD);
    const data = Buffer.concat([cipher.update(JSON.stringify({ version: 1, ...this.data })), cipher.final()]);
    const payload = JSON.stringify({ iv: iv.toString('base64'), tag: cipher.getAuthTag().toString('base64'), data: data.toString('base64') });
    await fs.mkdir(path.dirname(this.file), { recursive: true });
    const temp = `${this.file}.${crypto.randomBytes(6).toString('hex')}.tmp`;
    await fs.writeFile(temp, payload, { mode: 0o600 });
    try { await fs.rename(temp, this.file); }
    catch (error) { await fs.unlink(temp).catch(() => {}); throw error; }
  }
  transaction(action) {
    const result = this.tail.then(async () => {
      await this.load(); const previous = structuredClone(this.data);
      try {
        const result = await action(this.data);
        if (JSON.stringify(previous) !== JSON.stringify(this.data)) await this.save();
        return result;
      } catch (error) { this.data = previous; throw error; }
    });
    this.tail = result.catch(() => {}); return result;
  }
}
module.exports = { IdentityStore };
