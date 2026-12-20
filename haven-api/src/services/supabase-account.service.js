const { ApiError } = require('../utils/api-error');
const AVATARS = new Set(['orbit', 'fox', 'owl', 'robot', 'cat', 'ghost', 'manta', 'bear']);

class SupabaseAccounts {
  constructor({ url, anonKey, fetchImpl = fetch }) {
    this.url = url?.replace(/\/$/, ''); this.anonKey = anonKey; this.fetch = fetchImpl;
  }
  async request(route, { method = 'GET', token, body } = {}) {
    let response;
    try {
      response = await this.fetch(this.url + route, { method, redirect: 'error', signal: AbortSignal.timeout(12000),
        headers: { apikey: this.anonKey, 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
        ...(body != null ? { body: JSON.stringify(body) } : {}) });
    } catch { throw new ApiError(503, 'No se pudo conectar con el servicio de cuentas'); }
    const chunks = []; let size = 0;
    for await (const chunk of response.body || []) {
      size += chunk.length;
      if (size > 1024 * 1024) throw new ApiError(502, 'Respuesta de cuentas demasiado grande');
      chunks.push(chunk);
    }
    const text = Buffer.concat(chunks).toString(); let result;
    try { result = text ? JSON.parse(text) : null; } catch { throw new ApiError(502, 'Respuesta de cuentas no válida'); }
    if (!response.ok) {
      if (response.status === 401 || response.status === 403) throw new ApiError(401, 'Vuelve a iniciar sesión');
      if (result?.code === 'HV409') throw new ApiError(409, 'La biblioteca cambió. Vuelve a sincronizar');
      if (result?.code === 'HV404') throw new ApiError(404, 'Perfil no disponible');
      if (result?.code === 'HV400' || result?.code === '23505') throw new ApiError(400, 'Revisa el nombre del perfil y el límite de cinco perfiles');
      throw new ApiError(503, 'El servicio de cuentas aún no está listo. Revisa su configuración');
    }
    return result;
  }
  signIn(idToken, nonce) {
    return this.request('/auth/v1/token?grant_type=id_token', { method: 'POST', body: { provider: 'google', id_token: idToken, nonce } });
  }
  refresh(refreshToken) {
    return this.request('/auth/v1/token?grant_type=refresh_token', { method: 'POST', body: { refresh_token: refreshToken } });
  }
  ensureProfile(auth) { return this.rpc(auth, 'haven_ensure_profile', {}); }
  profiles(auth) { return this.request('/rest/v1/haven_profiles?select=id,name,avatar_id,position&order=position.asc,id.asc', { token: auth.access_token }); }
  rpc(auth, name, body) { return this.request(`/rest/v1/rpc/${name}`, { method: 'POST', token: auth.access_token, body }); }
  updateProfile(auth, id, name, avatar) {
    if (typeof name !== 'string' || !name.trim() || name.length > 24 || !AVATARS.has(avatar)) throw new ApiError(400, 'Revisa el nombre y avatar del perfil');
    return this.rpc(auth, 'haven_save_profile', { p_id: id, p_name: name.trim().replace(/\s+/g, ' '), p_avatar: avatar });
  }
  deleteProfile(auth, id) { return this.rpc(auth, 'haven_delete_profile', { p_id: id }); }
  async library(auth, profileId) {
    const rows = await this.request(`/rest/v1/haven_libraries?profile_id=eq.${profileId}&select=revision,state`, { token: auth.access_token });
    return rows[0] || { revision: 0, state: { favorites: [], history: [], watched: [] } };
  }
  async putLibrary(auth, profileId, revision, state) {
    const result = await this.rpc(auth, 'haven_put_library', { p_profile: profileId, p_revision: revision, p_state: state });
    return Array.isArray(result) ? result[0] : result;
  }
}
module.exports = { SupabaseAccounts, AVATARS };
