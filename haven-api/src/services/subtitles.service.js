const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const axios = require("axios");

const UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
const CINEMETA_BASE = "https://v3-cinemeta.strem.io";
const OPENSUBTITLES_BASE = "https://opensubtitles-v3.strem.io";
const TRANSLATE_URL = "https://translate.googleapis.com/translate_a/single";

const VTT_CACHE_DIR = path.join(__dirname, "../../.cache/subtitles-vtt");
const imdbCache = new Map();
const subtitleTrackStore = new Map();
const MAX_STORED_TRACKS = 600;
const TRACK_TTL_MS = 6 * 60 * 60 * 1000;

const client = axios.create({
  timeout: 7000,
  validateStatus: () => true,
  headers: { "User-Agent": UA },
});

function normTitle(value) {
  return String(value || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/\([^)]*\)/g, " ")
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

function extractYear(value) {
  const m = String(value || "").match(/\b(19\d\d|20\d\d)\b/);
  return m ? Number(m[1]) : null;
}

/**
 * Resuelve un IMDb ID (`tt...`) desde Cinemeta (API abierta oficial de Stremio).
 */
async function resolveImdbId({ title, originalTitle, year, type = "movie", imdbId } = {}) {
  if (imdbId && /^tt\d{5,}$/i.test(String(imdbId))) return String(imdbId).toLowerCase();
  const kind = type === "series" || type === "serie" || type === "anime" ? "series" : "movie";
  const queries = [originalTitle, title].map((v) => String(v || "").trim()).filter(Boolean);
  if (!queries.length) return null;

  const cacheKey = `${kind}:${normTitle(queries[0])}:${year || ""}`;
  const cached = imdbCache.get(cacheKey);
  if (cached && Date.now() - cached.at < 24 * 60 * 60 * 1000) return cached.id;

  const targetYear = extractYear(year);
  for (const query of queries) {
    const cleanQ = query.replace(/\s*\(\d{4}\)\s*$/, "").trim();
    if (!cleanQ) continue;
    try {
      const url = `${CINEMETA_BASE}/catalog/${kind}/top/search=${encodeURIComponent(cleanQ)}.json`;
      const res = await client.get(url, { timeout: 4500 });
      const metas = Array.isArray(res.data?.metas) ? res.data.metas : [];
      const targetNorm = normTitle(cleanQ);
      let best = null;
      let bestScore = -1;
      for (const meta of metas.slice(0, 12)) {
        if (!meta?.id || !/^tt\d+$/i.test(meta.id)) continue;
        const mNorm = normTitle(meta.name);
        if (!mNorm) continue;
        let score = 0;
        if (mNorm === targetNorm) score += 100;
        else if (mNorm.includes(targetNorm) || targetNorm.includes(mNorm)) score += 60;
        else continue;
        const mYear = extractYear(meta.releaseInfo || meta.year);
        if (targetYear && mYear) {
          if (Math.abs(targetYear - mYear) <= 1) score += 40;
          else score -= 50;
        }
        if (score > bestScore) {
          bestScore = score;
          best = meta.id;
        }
      }
      if (best && bestScore >= 60) {
        if (imdbCache.size > 2000) imdbCache.delete(imdbCache.keys().next().value);
        imdbCache.set(cacheKey, { id: best, at: Date.now() });
        return best;
      }
    } catch {
      // probar siguiente alias
    }
  }
  return null;
}

function scoreSubtitleCandidate(sub) {
  let score = 0;
  const rel = `${sub.releaseFormat || ""} ${sub.movieReleaseName || ""} ${sub.subtitleFileName || ""}`.toLowerCase();
  if (/web-?dl|webrip|bluray|blu-ray|bdrip|brrip|hdtv/i.test(rel)) score += 40;
  if (/\b(?:cam|hdcam|ts|telesync|hdts)\b/i.test(rel)) score -= 60;
  if (/utf-?8/i.test(String(sub.SubEncoding || ""))) score += 20;
  if (/no\s*hi/i.test(rel)) score += 10;
  if (/\bhi\b/i.test(rel) && !/no\s*hi/i.test(rel)) score -= 5;
  if (Number(sub.fpsMilli) === 23976 || Number(sub.fpsMilli) === 24000) score += 8;
  return score;
}

function isSpanishLang(lang) {
  return /^(?:spa|es|es-es|es-mx|es-la|es-419|spn)$/i.test(String(lang || "").trim());
}

function isEnglishLang(lang) {
  return /^(?:eng|en|en-us|en-gb)$/i.test(String(lang || "").trim());
}

function registerSubtitleSource(sourceUrl, meta = {}) {
  const now = Date.now();
  for (const [k, v] of subtitleTrackStore.entries()) {
    if (now - v.createdAt > TRACK_TTL_MS) subtitleTrackStore.delete(k);
  }
  while (subtitleTrackStore.size >= MAX_STORED_TRACKS) {
    subtitleTrackStore.delete(subtitleTrackStore.keys().next().value);
  }
  const token = crypto.createHash("sha256").update(sourceUrl).digest("hex").slice(0, 20);
  subtitleTrackStore.set(token, { sourceUrl, ...meta, createdAt: now });
  return token;
}

function getRegisteredSubtitle(token) {
  const entry = subtitleTrackStore.get(String(token || ""));
  if (!entry) return null;
  if (Date.now() - entry.createdAt > TRACK_TTL_MS) {
    subtitleTrackStore.delete(token);
    return null;
  }
  return entry;
}

/**
 * Busca subtítulos en OpenSubtitles v3 para cualquier película, serie o anime.
 * Devuelve pistas WebVTT listas para ExoPlayer: Español nativo (si existe),
 * Español (Traducido en vivo desde inglés) e Inglés original.
 */
async function findUniversalSubtitles({ title, originalTitle, year, type = "movie", season, episode, imdbId, publicBaseUrl = "" } = {}) {
  const resolvedImdb = await resolveImdbId({ title, originalTitle, year, type, imdbId });
  if (!resolvedImdb) return [];

  const isSeries = type === "series" || type === "serie" || type === "anime";
  const targetId = isSeries
    ? `${resolvedImdb}:${Math.max(1, Number(season || 1))}:${Math.max(1, Number(episode || 1))}`
    : resolvedImdb;
  const endpoint = `${OPENSUBTITLES_BASE}/subtitles/${isSeries ? "series" : "movie"}/${encodeURIComponent(targetId)}.json`;

  try {
    const res = await client.get(endpoint, { timeout: 5000 });
    const list = Array.isArray(res.data?.subtitles) ? res.data.subtitles : [];
    if (!list.length) return [];

    const valid = list.filter((s) => typeof s?.url === "string" && /^https?:\/\//i.test(s.url));
    const spanish = valid.filter((s) => isSpanishLang(s.lang)).sort((a, b) => scoreSubtitleCandidate(b) - scoreSubtitleCandidate(a));
    const english = valid.filter((s) => isEnglishLang(s.lang)).sort((a, b) => scoreSubtitleCandidate(b) - scoreSubtitleCandidate(a));

    const tracks = [];
    const base = publicBaseUrl ? publicBaseUrl.replace(/\/+$/, "") : "";

    if (spanish[0] && base) {
      const token = registerSubtitleSource(spanish[0].url, { lang: "es", imdbId: resolvedImdb });
      tracks.push({
        url: `${base}/api/v1/content/subtitles/vtt/${token}.vtt`,
        language: "es",
        label: "Español",
      });
    }

    if (english[0] && base) {
      const token = registerSubtitleSource(english[0].url, { lang: "en", imdbId: resolvedImdb });
      // Traducción automática al español en tiempo real desde inglés
      tracks.push({
        url: `${base}/api/v1/content/subtitles/vtt/${token}.vtt?translateTo=es`,
        language: "es",
        label: spanish[0] ? "Español (Traducido)" : "Español (Auto-traducido)",
      });
      tracks.push({
        url: `${base}/api/v1/content/subtitles/vtt/${token}.vtt`,
        language: "en",
        label: "Inglés",
      });
    }

    return tracks;
  } catch {
    return [];
  }
}

/**
 * Parsea un archivo SRT o WebVTT en cues estructurados `{ timing, text }`.
 */
function parseSubtitleCues(rawText) {
  const clean = String(rawText || "").replace(/^\uFEFF/, "").replace(/\r\n/g, "\n").replace(/\r/g, "\n");
  const blocks = clean.split(/\n{2,}/);
  const cues = [];

  for (const block of blocks) {
    const lines = block.split("\n").map((l) => l.trimEnd()).filter((l) => l.trim().length > 0);
    if (!lines.length) continue;
    if (/^WEBVTT\b/i.test(lines[0]) || /^NOTE\b/i.test(lines[0])) continue;

    let timingIdx = lines.findIndex((l) => l.includes("-->"));
    if (timingIdx < 0) continue;

    const timingLine = lines[timingIdx]
      .replace(/(\d{2}:\d{2}:\d{2}),(\d{3})/g, "$1.$2")
      .replace(/(\d{2}:\d{2}),(\d{3})/g, "00:$1.$2")
      .trim();

    const textLines = lines
      .slice(timingIdx + 1)
      .map((l) => l.replace(/<[^>]+>/g, "").replace(/\{[^}]+\}/g, "").trim())
      .filter(Boolean);

    if (!textLines.length) continue;
    cues.push({ timing: timingLine, text: textLines.join("\n") });
  }

  return cues;
}

function buildWebVtt(cues) {
  const body = cues.map((c) => `${c.timing}\n${c.text}`).join("\n\n");
  return `WEBVTT\n\n${body}\n`;
}

/**
 * Traduce un bloque de texto usando el endpoint público de Google Translate (`client=gtx`).
 */
async function translateChunk(text, sourceLang = "en", targetLang = "es") {
  const res = await client.get(TRANSLATE_URL, {
    timeout: 8000,
    params: {
      client: "gtx",
      sl: sourceLang,
      tl: targetLang,
      dt: "t",
      q: text,
    },
  });
  if (res.status < 200 || res.status >= 300 || !Array.isArray(res.data?.[0])) {
    throw new Error(`Translate HTTP ${res.status}`);
  }
  return res.data[0].map((part) => (Array.isArray(part) ? part[0] || "" : "")).join("");
}

/**
 * Traduce todos los cues de subtítulos al idioma destino por lotes (concurrencia acotada = 3)
 * preservando exactamente los timestamps originales.
 */
async function translateCues(cues, { sourceLang = "en", targetLang = "es", translateFn = translateChunk } = {}) {
  if (!Array.isArray(cues) || !cues.length) return [];

  // Empaquetar en lotes de ~2800 caracteres con separador numerado seguro
  const MAX_CHARS = 2800;
  const batches = [];
  let current = [];
  let currentLen = 0;

  for (let i = 0; i < cues.length; i++) {
    const safeText = cues[i].text.replace(/\n+/g, " / ");
    const piece = `[[${i}]] ${safeText}`;
    if (current.length > 0 && currentLen + piece.length + 2 > MAX_CHARS) {
      batches.push(current);
      current = [];
      currentLen = 0;
    }
    current.push({ index: i, piece });
    currentLen += piece.length + 2;
  }
  if (current.length > 0) batches.push(current);

  const translatedByIdx = new Map();
  const CONCURRENCY = 3;
  let cursor = 0;

  async function worker() {
    while (cursor < batches.length) {
      const batch = batches[cursor++];
      const joined = batch.map((b) => b.piece).join("\n");
      try {
        const out = await translateFn(joined, sourceLang, targetLang);
        // Extraer cada bloque delimitado por [[N]]
        const markerRegex = /\[\[\s*(\d+)\s*\]\]\s*/g;
        const matches = [...out.matchAll(markerRegex)];
        if (matches.length > 0) {
          for (let m = 0; m < matches.length; m++) {
            const cueIdx = Number(matches[m][1]);
            const startPos = matches[m].index + matches[m][0].length;
            const endPos = m + 1 < matches.length ? matches[m + 1].index : out.length;
            const translatedText = out.slice(startPos, endPos).trim().replace(/\s*\/\s*/g, "\n");
            if (translatedText) translatedByIdx.set(cueIdx, translatedText);
          }
        } else {
          // Fallback línea por línea si los marcadores fueron alterados
          const outLines = out.split(/\n+/).map((l) => l.trim()).filter(Boolean);
          if (outLines.length === batch.length) {
            batch.forEach((b, k) => translatedByIdx.set(b.index, outLines[k].replace(/\s*\/\s*/g, "\n")));
          }
        }
      } catch {
        // Si un lote falla, conserva el texto original de esos cues sin romper el subtítulo completo
      }
    }
  }

  await Promise.all(Array.from({ length: Math.min(CONCURRENCY, batches.length) }, () => worker()));

  return cues.map((cue, idx) => ({
    timing: cue.timing,
    text: translatedByIdx.get(idx) || cue.text,
  }));
}

function getCacheFilePath(token, translateTo) {
  const safeToken = String(token || "").replace(/[^a-f0-9]/gi, "");
  const suffix = translateTo ? `_${String(translateTo).replace(/[^a-z]/gi, "").toLowerCase()}` : "_orig";
  return path.join(VTT_CACHE_DIR, `${safeToken}${suffix}.vtt`);
}

async function renderWebVttForToken(token, { translateTo = "" } = {}) {
  const entry = getRegisteredSubtitle(token);
  if (!entry) return null;

  const targetLang = /^[a-z]{2}$/i.test(String(translateTo || "").trim())
    ? String(translateTo).trim().toLowerCase()
    : "";

  const cachePath = getCacheFilePath(token, targetLang);
  try {
    if (fs.existsSync(cachePath)) {
      const stat = fs.statSync(cachePath);
      if (Date.now() - stat.mtimeMs < 7 * 24 * 60 * 60 * 1000) {
        return fs.readFileSync(cachePath, "utf8");
      }
    }
  } catch {}

  const res = await client.get(entry.sourceUrl, { timeout: 8000, responseType: "text" });
  if (res.status < 200 || res.status >= 300 || !res.data) return null;

  let cues = parseSubtitleCues(String(res.data));
  if (!cues.length) return null;

  if (targetLang && targetLang !== entry.lang) {
    cues = await translateCues(cues, { sourceLang: entry.lang || "en", targetLang });
  }

  const vtt = buildWebVtt(cues);
  try {
    fs.mkdirSync(VTT_CACHE_DIR, { recursive: true });
    fs.writeFileSync(cachePath, vtt, "utf8");
  } catch {}
  return vtt;
}

module.exports = {
  resolveImdbId,
  findUniversalSubtitles,
  parseSubtitleCues,
  buildWebVtt,
  translateCues,
  registerSubtitleSource,
  getRegisteredSubtitle,
  renderWebVttForToken,
  isSpanishLang,
  isEnglishLang,
};
