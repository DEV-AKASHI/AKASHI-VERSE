const resolverHelpers = require('../resolver-helpers');
const { rememberResolvedHeaders } = require('../resolved-headers');
const { isAdResource } = require('../media-candidates');

const NUPLOAD_UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36';

/**
 * Decodifica el arreglo ofuscado en base64 + desplazamiento charCode de nupload.my / nupload.me
 * y adjunta el token de sesión `sesz` para obtener la URL directa del playlist HLS (#EXTM3U).
 */
function decodeNuploadHtml(html) {
  if (!html || typeof html !== 'string') return null;

  // Patrón principal: var ARR = ["...", ...]; ... parseInt(atob(value).replace(/\D/g,'')) - OFFSET
  const arrMatch = html.match(/var\s+[A-Za-z0-9_$]+\s*=\s*(\[\s*"[A-Za-z0-9+/=]+"(?:\s*,\s*"[A-Za-z0-9+/=]+")*\s*\])/);
  const offsetMatch = html.match(/replace\(\/\\D\/g\s*,\s*['"]['"]\)\)\s*-\s*(\d+)/);
  if (arrMatch && offsetMatch) {
    try {
      const arr = JSON.parse(arrMatch[1]);
      const offset = Number(offsetMatch[1]);
      let decoded = '';
      for (const token of arr) {
        const digits = Buffer.from(token, 'base64').toString('utf8').replace(/\D/g, '');
        if (!digits) return null;
        decoded += String.fromCharCode(parseInt(digits, 10) - offset);
      }
      if (/^https?:\/\//i.test(decoded) && !isAdResource(decoded)) {
        const seszMatch = html.match(/\bsesz\s*=\s*["']([^"']+)["']/);
        const sesz = seszMatch?.[1] || '';
        const finalUrl = sesz && !/[?&]s=/.test(decoded)
          ? `${decoded}${decoded.includes('?') ? '&' : '?'}s=${encodeURIComponent(sesz)}`
          : decoded;
        return finalUrl;
      }
    } catch {
      return null;
    }
  }

  // Respaldo: URL directa de HLS/MP4 expuesta en el reproductor
  const directMatch = html.match(/(?:file|src)\s*:\s*["'](https?:\/\/[^"']+\.(?:m3u8|mp4)[^"']*)["']/i);
  if (directMatch?.[1] && !isAdResource(directMatch[1])) {
    return directMatch[1];
  }
  return null;
}

async function extractNupload(pageUrl, referer = 'https://pelisflix1.golf/', { signal } = {}) {
  try {
    const parsed = new URL(pageUrl);
    const origin = parsed.origin;
    const res = await resolverHelpers.axiosGet(pageUrl, {
      signal,
      timeout: 5500,
      maxRedirects: 5,
      headers: {
        'User-Agent': NUPLOAD_UA,
        'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
        'Referer': referer || `${origin}/`,
      },
    });
    const html = typeof res.data === 'string' ? res.data : '';
    const directUrl = decodeNuploadHtml(html);
    if (!directUrl) return null;

    // Los segmentos .ts de ibra.lat / nupload exigen Origin + Referer del dominio nupload
    rememberResolvedHeaders(directUrl, {
      'User-Agent': NUPLOAD_UA,
      'Referer': `${origin}/`,
      'Origin': origin,
    });
    return directUrl;
  } catch (err) {
    if (signal?.aborted) throw err;
    return null;
  }
}

module.exports = {
  decodeNuploadHtml,
  extractNupload,
};
