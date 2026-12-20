const axios = require("axios");
const { resolveImdbId } = require("./subtitles.service");
const { withTimeout } = require("../utils/async-budget");

const RD_API_BASE = "https://api.real-debrid.com/rest/1.0";
const TORRENTIO_BASE = "https://torrentio.strem.fun";
const YTS_API_BASES = [
  "https://movies-api.accel.li/api/v2",
  "https://yts.lt/api/v2",
];

const UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
const http = axios.create({ timeout: 8500, validateStatus: () => true, headers: { "User-Agent": UA } });

const rd4kCatalogCache = { at: 0, items: [] };
const RD_4K_CACHE_TTL_MS = 20 * 60 * 1000;
const rd4kMetaBySlug = new Map();

function sanitizeToken(raw) {
  const token = String(raw || "").trim().replace(/^Bearer\s+/i, "");
  if (!token || token.length < 16 || token.length > 200 || /[\r\n\s]/.test(token)) return "";
  return token;
}

function rdHeaders(token) {
  return {
    Authorization: `Bearer ${token}`,
    "User-Agent": UA,
  };
}

/**
 * Verifica el token personal de Real-Debrid sin almacenarlo en el servidor.
 */
async function verifyToken(rawToken) {
  const token = sanitizeToken(rawToken);
  if (!token) return { valid: false, reason: "Token de Real-Debrid vacío o inválido" };

  const res = await http.get(`${RD_API_BASE}/user`, {
    timeout: 6500,
    headers: rdHeaders(token),
  });
  if (res.status === 401 || res.status === 403) {
    return { valid: false, reason: "Token de Real-Debrid inválido o expirado" };
  }
  if (res.status < 200 || res.status >= 300 || !res.data?.username) {
    return { valid: false, reason: `Real-Debrid respondió HTTP ${res.status}` };
  }
  const premiumSeconds = Number(res.data.premium || 0);
  return {
    valid: true,
    username: String(res.data.username),
    type: String(res.data.type || "free"),
    isPremium: String(res.data.type || "").toLowerCase() === "premium" || premiumSeconds > 0,
    expiration: res.data.expiration || null,
    premiumDays: Math.max(0, Math.floor(premiumSeconds / 86400)),
  };
}

function parseTorrentioStream(stream) {
  if (!stream?.infoHash || !/^[a-f0-9]{40}$/i.test(stream.infoHash)) return null;
  const name = String(stream.name || "");
  const title = String(stream.title || "");
  const combined = `${name} ${title}`;

  let heightPx = 720;
  let qualityLabel = "720p";
  if (/\b(?:2160p|4k|uhd)\b/i.test(combined)) {
    heightPx = 2160;
    qualityLabel = /\bhdr\b/i.test(combined) ? "2160p HDR" : "2160p";
  } else if (/\b1080p\b/i.test(combined)) {
    heightPx = 1080;
    qualityLabel = "1080p";
  } else if (/\b720p\b/i.test(combined)) {
    heightPx = 720;
    qualityLabel = "720p";
  } else if (/\b480p\b/i.test(combined)) {
    heightPx = 480;
    qualityLabel = "480p";
  }

  const sizeMatch = title.match(/💾\s*([\d.]+)\s*(GB|MB)/i);
  const sizeGb = sizeMatch
    ? sizeMatch[2].toUpperCase() === "GB"
      ? parseFloat(sizeMatch[1])
      : parseFloat(sizeMatch[1]) / 1024
    : 2.5;
  const seedMatch = title.match(/👤\s*(\d+)/);
  const seeders = seedMatch ? Number(seedMatch[1]) : 0;

  let language = "Inglés";
  if (/🇲🇽|latino/i.test(combined)) language = "Español Latino";
  else if (/🇪🇸|castellano|espa[ñn]ol|\bes\b/i.test(combined)) language = "Español";
  else if (/multi|dual/i.test(combined)) language = "Multi-audio";

  // Evitar archivos gigantes (> 20 GB) o AV1/Dolby Vision puro que fallan en móviles antiguos / TV gama media
  const isAv1 = /\bav1\b/i.test(combined);
  const isDvOnly = /\bdv\b|dolby\s*vision/i.test(combined) && !/hdr10/i.test(combined);
  const isCam = /\b(?:cam|hdcam|telesync|hdts)\b/i.test(combined);

  let score = heightPx >= 2160 ? 500 : heightPx >= 1080 ? 350 : 200;
  if (language === "Español Latino") score += 160;
  else if (language === "Español") score += 130;
  else if (language === "Multi-audio") score += 80;
  if (sizeGb > 0.3 && sizeGb <= 16) score += 60;
  if (sizeGb > 22) score -= 220;
  if (isAv1) score -= 180;
  if (isDvOnly) score -= 120;
  if (isCam) score -= 400;
  score += Math.min(120, Math.floor(seeders / 3));

  return {
    infoHash: stream.infoHash.toLowerCase(),
    fileIdx: Number.isInteger(stream.fileIdx) ? stream.fileIdx : null,
    heightPx,
    qualityLabel,
    language,
    sizeGb,
    seeders,
    score,
    titleLine: title.split("\n")[0] || "",
  };
}

async function fetchTorrentCandidates({ imdbId, type = "movie", season, episode }) {
  const kind = type === "series" || type === "serie" || type === "anime" ? "series" : "movie";
  const target = kind === "series"
    ? `${imdbId}:${Math.max(1, Number(season || 1))}:${Math.max(1, Number(episode || 1))}`
    : imdbId;

  const candidates = [];
  try {
    const res = await http.get(`${TORRENTIO_BASE}/stream/${kind}/${encodeURIComponent(target)}.json`, { timeout: 5500 });
    const streams = Array.isArray(res.data?.streams) ? res.data.streams : [];
    for (const s of streams) {
      const parsed = parseTorrentioStream(s);
      if (parsed) candidates.push(parsed);
    }
  } catch {}

  // Respaldo YTS para películas 2160p/1080p si Torrentio devolvió pocos resultados
  if (kind === "movie" && candidates.length < 3) {
    for (const base of YTS_API_BASES) {
      try {
        const res = await http.get(`${base}/movie_details.json?imdb_id=${encodeURIComponent(imdbId)}`, { timeout: 4500 });
        const movie = res.data?.data?.movie;
        const torrents = Array.isArray(movie?.torrents) ? movie.torrents : [];
        for (const t of torrents) {
          if (!t?.hash || !/^[a-f0-9]{40}$/i.test(t.hash)) continue;
          const is4k = /2160p/i.test(String(t.quality || ""));
          candidates.push({
            infoHash: t.hash.toLowerCase(),
            fileIdx: null,
            heightPx: is4k ? 2160 : /1080p/i.test(String(t.quality || "")) ? 1080 : 720,
            qualityLabel: is4k ? "2160p" : String(t.quality || "1080p"),
            language: "Inglés",
            sizeGb: Number(t.size_bytes || 0) / (1024 ** 3),
            seeders: Number(t.seeds || 0),
            score: (is4k ? 490 : 340) + Math.min(100, Number(t.seeds || 0)),
            titleLine: `${movie.title} ${t.quality}`,
          });
        }
        if (torrents.length) break;
      } catch {}
    }
  }

  const dedup = new Map();
  for (const c of candidates) {
    const prev = dedup.get(c.infoHash);
    if (!prev || c.score > prev.score) dedup.set(c.infoHash, c);
  }
  return [...dedup.values()].sort((a, b) => b.score - a.score);
}

async function resolveCachedMagnetWithRd(candidate, token, { signal } = {}) {
  const headers = rdHeaders(token);
  let torrentId = null;
  try {
    const magnet = `magnet:?xt=urn:btih:${candidate.infoHash}`;
    const addRes = await http.post(
      `${RD_API_BASE}/torrents/addMagnet`,
      new URLSearchParams({ magnet }).toString(),
      {
        signal,
        timeout: 5000,
        headers: { ...headers, "Content-Type": "application/x-www-form-urlencoded" },
      },
    );
    if (addRes.status < 200 || addRes.status >= 300 || !addRes.data?.id) return null;
    torrentId = addRes.data.id;

    const infoRes = await http.get(`${RD_API_BASE}/torrents/info/${torrentId}`, { signal, timeout: 4500, headers });
    const files = Array.isArray(infoRes.data?.files) ? infoRes.data.files : [];
    const videoFiles = files.filter((f) => /\.(?:mp4|mkv|webm|m4v)$/i.test(String(f.path || "")) && !/sample/i.test(String(f.path || "")));
    if (!videoFiles.length) return null;

    // Seleccionar archivo exacto (fileIdx 0-based -> Real-Debrid file.id 1-based) o el video más grande
    let chosen = null;
    if (candidate.fileIdx != null) {
      chosen = videoFiles.find((f) => Number(f.id) === candidate.fileIdx + 1) || null;
    }
    if (!chosen) {
      videoFiles.sort((a, b) => Number(b.bytes || 0) - Number(a.bytes || 0));
      chosen = videoFiles[0];
    }

    await http.post(
      `${RD_API_BASE}/torrents/selectFiles/${torrentId}`,
      new URLSearchParams({ files: String(chosen.id) }).toString(),
      {
        signal,
        timeout: 4500,
        headers: { ...headers, "Content-Type": "application/x-www-form-urlencoded" },
      },
    );

    // Esperar únicamente si está en caché instantánea de Real-Debrid (hasta 2.4s)
    let links = [];
    let status = "";
    for (let attempt = 0; attempt < 4; attempt++) {
      if (signal?.aborted) return null;
      const poll = await http.get(`${RD_API_BASE}/torrents/info/${torrentId}`, { signal, timeout: 4000, headers });
      status = String(poll.data?.status || "");
      links = Array.isArray(poll.data?.links) ? poll.data.links : [];
      if (status === "downloaded" && links.length > 0) break;
      if (["error", "magnet_error", "virus", "dead"].includes(status)) return null;
      await new Promise((r) => setTimeout(r, 600));
    }

    if (status !== "downloaded" || !links.length) {
      // No estaba en caché instantánea: limpiar torrent de la cuenta RD para no llenarla de descargas pendientes
      void http.delete(`${RD_API_BASE}/torrents/delete/${torrentId}`, { timeout: 3000, headers }).catch(() => {});
      return null;
    }

    const unrestrict = await http.post(
      `${RD_API_BASE}/unrestrict/link`,
      new URLSearchParams({ link: links[0] }).toString(),
      {
        signal,
        timeout: 5000,
        headers: { ...headers, "Content-Type": "application/x-www-form-urlencoded" },
      },
    );
    const downloadUrl = unrestrict.data?.download;
    if (!downloadUrl || !/^https:\/\//i.test(downloadUrl)) return null;

    return {
      name: `Real-Debrid · ${candidate.qualityLabel}`,
      language: candidate.language,
      quality: `${candidate.heightPx}p`,
      embedUrl: downloadUrl,
      directUrl: downloadUrl,
      verifiedHeightPx: candidate.heightPx,
      verifiedWidthPx: candidate.heightPx >= 2160 ? 3840 : candidate.heightPx >= 1080 ? 1920 : 1280,
      headers: {},
      fromRealDebrid: true,
    };
  } catch {
    if (torrentId) {
      void http.delete(`${RD_API_BASE}/torrents/delete/${torrentId}`, { timeout: 3000, headers }).catch(() => {});
    }
    return null;
  }
}

/**
 * Resuelve hasta 2 streams instantáneos de Real-Debrid (priorizando 4K UHD / 1080p en caché)
 * para cualquier película, serie o anime dado su título / IMDb ID.
 */
async function resolveRealDebridStreams({ title, originalTitle, year, type = "movie", season, episode, imdbId, token, signal } = {}) {
  const cleanToken = sanitizeToken(token);
  if (!cleanToken) return [];

  const resolvedImdb = await withTimeout(resolveImdbId({ title, originalTitle, year, type, imdbId }), 4500, null);
  if (!resolvedImdb) return [];

  const candidates = await withTimeout(fetchTorrentCandidates({ imdbId: resolvedImdb, type, season, episode }), 5500, []);
  if (!candidates.length) return [];

  const resolved = [];
  for (const cand of candidates.slice(0, 4)) {
    if (signal?.aborted) break;
    const stream = await resolveCachedMagnetWithRd(cand, cleanToken, { signal });
    if (stream) {
      resolved.push(stream);
      if (resolved.length >= 2) break;
    }
  }
  return resolved;
}

/**
 * Obtiene catálogo moderno de películas en 4K UHD real (2160p) desde YTS 4K API
 * para mostrar en la sección 4K UHD cuando el usuario tiene Real-Debrid activado.
 */
async function getModern4kCatalog(limit = 36) {
  if (rd4kCatalogCache.items.length > 0 && Date.now() - rd4kCatalogCache.at < RD_4K_CACHE_TTL_MS) {
    return rd4kCatalogCache.items;
  }

  for (const base of YTS_API_BASES) {
    try {
      const res = await http.get(`${base}/list_movies.json?quality=2160p&limit=${Math.min(50, limit)}&sort_by=download_count`, { timeout: 6500 });
      const movies = Array.isArray(res.data?.data?.movies) ? res.data.data.movies : [];
      if (!movies.length) continue;

      const items = [];
      for (const m of movies) {
        if (!m?.imdb_code || !m?.title) continue;
        const slug = `rd4k/${m.imdb_code}`;
        const poster = m.large_cover_image || m.medium_cover_image || "";
        const backdrop = m.background_image_original || m.background_image || poster;
        const genres = Array.isArray(m.genres)
          ? m.genres.map((g) => ({ name: g, slug: String(g).toLowerCase().replace(/[^a-z0-9]+/g, "-") }))
          : [];
        const entry = {
          id: slug,
          slug,
          imdbId: m.imdb_code,
          title: m.title,
          originalTitle: m.title_english || m.title,
          poster,
          backdrop,
          year: Number(m.year) || null,
          rating: m.rating ? String(m.rating) : null,
          durationMinutes: Number(m.runtime) || null,
          synopsis: m.description_full || m.summary || "",
          overview: m.description_full || m.summary || "",
          genres,
          type: "movie",
          provider: "rd4k",
          quality: "4K UHD",
          verifiedWidthPx: 3840,
          verifiedHeightPx: 2160,
        };
        rd4kMetaBySlug.set(slug, entry);
        items.push(entry);
      }

      if (items.length > 0) {
        rd4kCatalogCache.at = Date.now();
        rd4kCatalogCache.items = items;
        return items;
      }
    } catch {}
  }
  return rd4kCatalogCache.items;
}

async function getModern4kInfo(slug) {
  const clean = String(slug || "").replace(/^\/+|\/+$/g, "");
  const normalized = clean.startsWith("rd4k/") ? clean : `rd4k/${clean}`;
  if (rd4kMetaBySlug.has(normalized)) return rd4kMetaBySlug.get(normalized);
  await getModern4kCatalog(40);
  if (rd4kMetaBySlug.has(normalized)) return rd4kMetaBySlug.get(normalized);

  const imdbCode = normalized.replace(/^rd4k\//, "");
  if (!/^tt\d+$/i.test(imdbCode)) return null;
  for (const base of YTS_API_BASES) {
    try {
      const res = await http.get(`${base}/movie_details.json?imdb_id=${encodeURIComponent(imdbCode)}`, { timeout: 5500 });
      const m = res.data?.data?.movie;
      if (!m?.title) continue;
      const entry = {
        id: normalized,
        slug: normalized,
        imdbId: imdbCode,
        title: m.title,
        originalTitle: m.title_english || m.title,
        poster: m.large_cover_image || m.medium_cover_image || "",
        backdrop: m.background_image_original || m.background_image || "",
        year: Number(m.year) || null,
        rating: m.rating ? String(m.rating) : null,
        durationMinutes: Number(m.runtime) || null,
        synopsis: m.description_full || m.description_intro || "",
        overview: m.description_full || m.description_intro || "",
        genres: Array.isArray(m.genres) ? m.genres.map((g) => ({ name: g, slug: String(g).toLowerCase() })) : [],
        type: "movie",
        provider: "rd4k",
        quality: "4K UHD",
        verifiedWidthPx: 3840,
        verifiedHeightPx: 2160,
      };
      rd4kMetaBySlug.set(normalized, entry);
      return entry;
    } catch {}
  }
  return null;
}

module.exports = {
  sanitizeToken,
  verifyToken,
  parseTorrentioStream,
  fetchTorrentCandidates,
  resolveRealDebridStreams,
  getModern4kCatalog,
  getModern4kInfo,
};
