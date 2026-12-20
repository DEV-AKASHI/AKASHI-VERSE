const { axiosGet } = require('../resolver-helpers');
const { unpack, detect } = require('unpacker');
const { URL } = require('url');
const { isAdResource } = require('../media-candidates');

function best(master, base) {
  try {
    const lines = master.split('\n');
    let bestUrl = null;
    let bestScore = 0;

    for (let i = 0; i < lines.length; i++) {
      const m = /RESOLUTION=(\d+)x(\d+)/.exec(lines[i]);
      if (!m) continue;

      const next = lines[i + 1]?.trim();
      if (!next || next.startsWith('#')) continue;

      const score = m[1] * m[2];
      if (score > bestScore) {
        bestScore = score;
        bestUrl = new URL(next, base).href;
      }
    }
    return bestUrl;
  } catch (e) {
    return null;
  }
}

const ACTIVE_PACKER_MIRRORS = [
  'asnwish.com',
  'cdnwish.com',
];

function buildCandidateUrls(pageUrl) {
  try {
    const parsed = new URL(pageUrl);
    const embedPathname = parsed.pathname.replace(/^\/f\/([A-Za-z0-9_-]+)/i, '/e/$1');
    const candidates = [];
    for (const mirror of ACTIVE_PACKER_MIRRORS) {
      candidates.push(`https://${mirror}${embedPathname}${parsed.search}`);
    }
    const normalizedOriginal = `${parsed.origin}${embedPathname}${parsed.search}`;
    if (!candidates.includes(normalizedOriginal)) {
      candidates.push(normalizedOriginal);
    }
    if (!candidates.includes(pageUrl)) {
      candidates.push(pageUrl);
    }
    return candidates;
  } catch (error) {
    console.error('[SW RESOLVER] Error al generar candidateUrls:', error.message);
    return [pageUrl];
  }
}

function extractSubtitlesFromUnpacked(unpacked, baseUrl) {
  const subs = [];
  if (!unpacked || typeof unpacked !== 'string') return subs;
  const tracksMatch = unpacked.match(/tracks\s*:\s*\[([\s\S]*?)\]/i);
  if (!tracksMatch) return subs;
  const block = tracksMatch[1];
  const itemRegex = /\{([^{}]+)\}/g;
  let m;
  while ((m = itemRegex.exec(block)) !== null) {
    const objStr = m[1];
    if (/thumbnails/i.test(objStr)) continue;
    const fileM = objStr.match(/file\s*:\s*["']([^"']+\.(?:vtt|srt)[^"']*)["']/i);
    if (!fileM) continue;
    const labelM = objStr.match(/label\s*:\s*["']([^"']+)["']/i);
    const rawUrl = fileM[1].startsWith('/') ? new URL(fileM[1], baseUrl).href : fileM[1];
    const label = labelM ? labelM[1] : 'Español';
    const lang = /eng|ingl/i.test(label) ? 'en' : 'es';
    if (!subs.some((s) => s.url === rawUrl)) {
      subs.push({ url: rawUrl, language: lang, label });
    }
  }
  return subs;
}

function extractPayloadFromHtml(html, baseUrl) {
  if (!html || typeof html !== 'string') return null;

  const packerRegex = /eval\(function\(p,a,c,k,e,d\)[\s\S]*?<\/script>/gi;
  let match;
  while ((match = packerRegex.exec(html)) !== null) {
    const rawScript = match[0].replace(/<\/script>\s*$/i, '').trim();
    if (!detect(rawScript)) continue;

    const unpacked = unpack(rawScript);
    const subtitles = extractSubtitlesFromUnpacked(unpacked, baseUrl);
    const linksMatch = unpacked.match(/var\s+links\s*=\s*(\{[\s\S]*?\});/i);
    if (linksMatch) {
      try {
        const links = JSON.parse(linksMatch[1]);
        // Preferir hls2 (URL absoluta .m3u8 lista para ExoPlayer ABR) sobre rutas relativas o .txt
        const preferred = [links.hls2, links.hls4, links.hls1, links.hls3].find(
          (u) => typeof u === 'string' && u.length > 0 && /\.m3u8(\?|$)/i.test(u)
        ) || links.hls2 || links.hls4 || links.hls1 || links.hls3;

        if (preferred) {
          const url = preferred.startsWith('/') ? new URL(preferred, baseUrl).href : preferred;
          if (!isAdResource(url)) return { url, subtitles };
        }
      } catch (_err) {
        // continuar buscando
      }
    }

    const fileMatch = unpacked.match(/file\s*:\s*["'](https?:\/\/[^"']+\.m3u8[^"']*)["']/i);
    if (fileMatch && fileMatch[1] && !isAdResource(fileMatch[1])) {
      return { url: fileMatch[1], subtitles };
    }
  }
  return null;
}

const extractedSubtitlesCache = new Map();
const { rememberResolvedHeaders } = require('../resolved-headers');

async function extractStreamwish(pageUrl, { signal } = {}) {
  console.log(`[SW RESOLVER] Resolviendo: ${pageUrl}`);
  try {
    const candidates = buildCandidateUrls(pageUrl);

    for (const candidateUrl of candidates) {
      signal?.throwIfAborted();
      try {
        const res = await axiosGet(candidateUrl, {
          signal,
          headers: {
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0',
            'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
            'Referer': candidateUrl,
          },
          timeout: 4500,
        });

        const html = res.data;
        const effectiveBase = res.request?.res?.responseUrl || candidateUrl;
        const payload = extractPayloadFromHtml(html, effectiveBase);
        if (payload && payload.url) {
          rememberResolvedHeaders(payload.url, {
            'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0',
            Referer: new URL(effectiveBase).origin + '/',
            Origin: new URL(effectiveBase).origin,
          });
          if (payload.subtitles && payload.subtitles.length > 0) {
            extractedSubtitlesCache.set(pageUrl, payload.subtitles);
          }
          console.log(`[SW RESOLVER] Master HLS resuelto vía ${new URL(candidateUrl).hostname}: ${payload.url} (subs=${payload.subtitles.length})`);
          return payload.url;
        }
      } catch (e) {
        if (signal?.aborted) throw e;
        // Probar siguiente mirror activo
      }
    }

    console.log('[SW RESOLVER] Script packed no encontrado en mirrors activos');
    return null;
  } catch (err) {
    if (signal?.aborted) throw err;
    console.error('[SW RESOLVER] Error:', err.message);
    return null;
  }
}

function getCachedSubtitles(embedUrl) {
  return extractedSubtitlesCache.get(embedUrl) || [];
}

module.exports = { extractStreamwish, getCachedSubtitles, ACTIVE_PACKER_MIRRORS, buildCandidateUrls };
