/**
 * Resuelve tráilers / vistas previas directas reproducibles en Media3/ExoPlayer (.m4v / .mp4 / .m3u8)
 * con emparejamiento ESTRICTO por título, tipo (película/serie/anime) y año, para evitar combinar
 * o reproducir el tráiler de un contenido distinto.
 *
 * Regla de oro: si no existe una coincidencia verificable, devuelve `null` antes que mostrar el
 * tráiler equivocado.
 */
const axios = require("axios");
const { execFile } = require("node:child_process");

const previewCache = new Map();
const PREVIEW_TTL_MS = 12 * 60 * 60 * 1000;
const PREVIEW_CACHE_MAX = 800;
const YTDLP_TRAILER_TIMEOUT_MS = 5500;

let ytdlpChecked = false;
let ytdlpAvailable = false;

function cleanQueryTitle(rawTitle) {
  return String(rawTitle || "")
    .replace(/\(\d{4}\)/g, "")
    .replace(/[\[(](?:latino|castellano|subtitulado|hd|4k|1080p|720p)[\])]/gi, "")
    .replace(/[:¡!¿?]/g, " ")
    .replace(/\s{2,}/g, " ")
    .trim();
}

/** Limpia sufijos comerciales de iTunes TV/Movie (ej. ", Season 2 - Uncut", "(Simuldub)"). */
function stripStoreEditionSuffix(rawName) {
  return String(rawName || "")
    .replace(/\((?:simuldub|uncut|dubbed|subbed|original japanese version|english dubbed|extended|director'?s cut|unrated|theatrical|4k|hd)\)/gi, "")
    .replace(/\s*[-\u2013]\s*(?:uncut|simuldub|complete series|the complete series)$/i, "")
    .replace(/\s{2,}/g, " ").trim();
}

function titleIdentity(value) {
  let title = stripStoreEditionSuffix(cleanQueryTitle(value));
  const match = title.match(/[,\s:\u2013-]+(?:(?:season|temporada)\s*(\d+)|(\d+)(?:st|nd|rd|th)?\s*(?:season|temporada))$/i);
  const season = match ? Number(match[1] || match[2]) : null;
  if (match) title = title.slice(0, match.index);
  const key = title.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "")
    .replace(/[^\p{L}\p{N}]+/gu, " ").trim();
  return { key, season };
}

// Whole titles must agree. Extra words, sequel numbers and explicit seasons
// are identity, not fuzzy-search noise. Only store edition labels are removed.
function isStrictTitleMatch(targetTitle, candidateTitle) {
  const target = titleIdentity(targetTitle);
  const candidate = titleIdentity(candidateTitle);
  return Boolean(target.key && target.key === candidate.key && target.season === candidate.season);
}

function matchesTrailerIdentity(title, aliases) {
  return Array.isArray(aliases) && aliases.some(alias => typeof alias === "string" && isStrictTitleMatch(title, alias));
}

function isDirectVideoPreview(url) {
  if (!url || typeof url !== "string") return false;
  const clean = url.trim();
  if (!/^https?:\/\//i.test(clean)) return false;
  return (
    /\.(?:mp4|m4v|webm|m3u8)(?:\?|$)/i.test(clean) ||
    /googlevideo\.com\/videoplayback/i.test(clean)
  );
}

function isCompatibleItunesKind(hit, lowerType) {
  const kind = String(hit?.kind || "").toLowerCase();
  if (lowerType === "movie") {
    return kind === "feature-movie";
  }
  if (lowerType === "series" || lowerType === "serie" || lowerType === "anime") {
    return kind === "tv-episode" || kind === "tv-season";
  }
  return kind === "feature-movie" || kind === "tv-episode";
}

function metadataYear(value) {
  const text = String(value || "");
  if (!/^\d{4}(?:$|-)/.test(text)) return null;
  const year = Number(text.slice(0, 4));
  return year >= 1800 && year <= 2200 ? year : null;
}

function isYearCompatible(hitReleaseDate, targetYear) {
  if (targetYear == null || targetYear === "") return true;
  const target = metadataYear(targetYear);
  return target != null && metadataYear(hitReleaseDate) === target;
}

function uniqueIdentityPreview(candidates) {
  if (!candidates.length) return null;
  // Without a requested year, two remakes with the same title are ambiguous.
  if (new Set(candidates.map(item => item.year)).size > 1) return null;
  return candidates[0].url;
}

function selectItunesPreview(results, title, type = "movie", year = null) {
  const lowerType = String(type).toLowerCase();
  if (!["movie", "series", "serie", "anime"].includes(lowerType)) return null;
  const candidates = [];
  for (const hit of Array.isArray(results) ? results : []) {
    if (!isDirectVideoPreview(hit?.previewUrl) || !isCompatibleItunesKind(hit, lowerType)) continue;
    if (!isYearCompatible(hit.releaseDate, year)) continue;
    // An episode title or an artist name cannot establish series identity.
    const name = lowerType === "movie" ? hit.trackName : hit.collectionName;
    if (!matchesTrailerIdentity(title, [name])) continue;
    candidates.push({ url: hit.previewUrl.trim(), year: metadataYear(hit.releaseDate) });
  }
  return uniqueIdentityPreview(candidates);
}

function selectAnimeTrailer(results, title, year = null) {
  const candidates = [];
  for (const item of Array.isArray(results) ? results : []) {
    if (!item) continue;
    const aliases = [item.title, item.title_english, item.title_japanese,
      ...(Array.isArray(item.titles) ? item.titles.map(alias => alias?.title) : [])];
    if (!matchesTrailerIdentity(title, aliases)) continue;
    const itemYear = item.year ?? metadataYear(item.aired?.from);
    if (!isYearCompatible(itemYear, year)) continue;
    let id = item.trailer?.youtube_id;
    if (!id && item.trailer?.url) {
      try {
        const url = new URL(item.trailer.url);
        if (url.protocol !== "https:" && url.protocol !== "http:") continue;
        if (url.hostname === "youtu.be") id = url.pathname.slice(1);
        else if (["youtube.com", "www.youtube.com"].includes(url.hostname) && url.pathname === "/watch") id = url.searchParams.get("v");
      } catch { continue; }
    }
    if (typeof id !== "string" || !/^[a-zA-Z0-9_-]{11}$/.test(id)) continue;
    candidates.push({ url: `https://www.youtube.com/watch?v=${id}`, year: metadataYear(itemYear) });
  }
  return uniqueIdentityPreview(candidates);
}

async function queryItunesPreview(term, media, lowerType, year, country) {
  const resp = await axios.get("https://itunes.apple.com/search", {
    params: {
      term,
      media,
      limit: 10,
      country,
    },
    timeout: 2200,
    headers: { "User-Agent": "HavenAPI/1.0" },
  });

  const results = Array.isArray(resp.data?.results) ? resp.data.results : [];
  return selectItunesPreview(results, term, lowerType, year);
}

async function resolveFromItunes(clean, lowerType, year) {
  const media = (lowerType === "series" || lowerType === "serie" || lowerType === "anime")
    ? "tvShow"
    : "movie";

  const pass = await Promise.allSettled([
    queryItunesPreview(clean, media, lowerType, year, "MX"),
    queryItunesPreview(clean, media, lowerType, year, "US"),
    queryItunesPreview(clean, media, lowerType, year, "ES"),
  ]);
  for (const r of pass) {
    if (r.status === "fulfilled" && r.value) return r.value;
  }
  return null;
}

async function findAnimeTrailerYoutubeUrl(clean, year) {
  try {
    const resp = await axios.get("https://api.jikan.moe/v4/anime", {
      params: { q: clean, limit: 5 },
      timeout: 2200,
    });
    const list = Array.isArray(resp.data?.data) ? resp.data.data : [];
    return selectAnimeTrailer(list, clean, year);
  } catch { /* ignore */ }
  return null;
}

function runYtdlp(args) {
  return new Promise((resolve, reject) => {
    execFile(
      "yt-dlp",
      args,
      { timeout: YTDLP_TRAILER_TIMEOUT_MS, maxBuffer: 512 * 1024, windowsHide: true },
      (err, stdout) => {
        if (err) return reject(err);
        resolve(stdout || "");
      },
    );
  });
}

async function ensureYtdlp() {
  if (process.env.YTDLP_ENABLED === "false") return false;
  if (ytdlpChecked) return ytdlpAvailable;
  ytdlpChecked = true;
  try {
    const out = await runYtdlp(["--version"]);
    ytdlpAvailable = Boolean(out.trim());
  } catch {
    ytdlpAvailable = false;
  }
  return ytdlpAvailable;
}

async function resolveDirectTrailerViaYtdlp(youtubeUrl) {
  if (!youtubeUrl || !(await ensureYtdlp())) return null;
  try {
    const out = await runYtdlp([
      "-g",
      "--no-playlist",
      "--no-warnings",
      "--socket-timeout", "4",
      "-f", "18/best[ext=mp4][height<=720]/best[height<=720]",
      youtubeUrl,
    ]);
    const line = out
      .split(/\r?\n/)
      .map((l) => l.trim())
      .find((l) => /^https?:\/\//i.test(l));
    return line && isDirectVideoPreview(line) ? line : null;
  } catch {
    return null;
  }
}

async function resolveTrailerPreview(title, type = "movie", year = null) {
  const clean = cleanQueryTitle(title);
  if (!clean || clean.length < 2) return null;

  const lowerType = String(type || "movie").toLowerCase();
  const key = `${lowerType}:${clean.toLowerCase()}:${year || ""}`;
  const cached = previewCache.get(key);
  if (cached && Date.now() - cached.at < PREVIEW_TTL_MS) {
    return cached.url;
  }

  // 1) Apple iTunes MX/US/ES con validación estricta de título, tipo y año
  let url = await resolveFromItunes(clean, lowerType, year);

  // 2) Para anime, si Jikan tiene tráiler oficial verificado por título exacto + yt-dlp disponible
  if (!url && lowerType === "anime") {
    const ytUrl = await findAnimeTrailerYoutubeUrl(clean, year);
    if (ytUrl) {
      url = await resolveDirectTrailerViaYtdlp(ytUrl);
    }
  }

  if (previewCache.size >= PREVIEW_CACHE_MAX) {
    const oldest = previewCache.keys().next().value;
    if (oldest) previewCache.delete(oldest);
  }
  previewCache.set(key, {
    at: url ? Date.now() : Date.now() - PREVIEW_TTL_MS + 5 * 60 * 1000,
    url: url || null,
  });
  return url || null;
}

function getCachedTrailerPreview(title, type = "movie", year = null) {
  const clean = cleanQueryTitle(title);
  if (!clean) return null;
  const key = `${String(type || "movie").toLowerCase()}:${clean.toLowerCase()}:${year || ""}`;
  const cached = previewCache.get(key);
  if (cached && Date.now() - cached.at < PREVIEW_TTL_MS) {
    return cached.url;
  }
  return null;
}

module.exports = {
  resolveTrailerPreview,
  getCachedTrailerPreview,
  isDirectVideoPreview,
  isStrictTitleMatch,
  matchesTrailerIdentity,
  selectItunesPreview,
  selectAnimeTrailer,
  isYearCompatible,
};
