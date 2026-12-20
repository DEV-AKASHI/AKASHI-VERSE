const { withTimeout, collectReady } = require("../utils/async-budget");
const { releaseYear } = require('../utils/release-year');

const ROMAN_MAP = { I: 1, II: 2, III: 3, IV: 4, V: 5, VI: 6, VII: 7, VIII: 8 };
const SPECIAL_EXCLUDE_RE = /\b(?:ova|oad|ona|movie|pelicula|película|special|especial|recap|resumen|picture\s*drama|mini\s*anime|chibi|spin[- ]?off)\b|ova|movie|pelicula|special|especial/i;
const PAREN_TAG_RE = /\((?:tv|latino|audio\s*latino|sub\s*espa[ñn]ol|espa[ñn]ol|castellano|doblado|uncensored|sin\s*censura|\d{4})\)|\[(?:tv|latino|sub|hd)\]/gi;
const SEASON_EXPR_RE = /(?:(?:the\s+)?final\s+season|(?:season|temporada)\s*(?:\d+|VIII|VII|VI|IV|V|III|II|I)\b|\b\d+(?:st|nd|rd|th|da|ra|ta|va|na)?\s*(?:season|temporada)\b|\b[ST](\d{1,2})\b|\b(?:part|parte|cour)\s*\d+\b)/gi;

function normalizeTitle(value) {
  return String(value || "").normalize("NFD").replace(/[\u0300-\u036f]/g, "")
    .toLowerCase().replace(/[^a-z0-9]/g, "");
}

function isFinalSeasonTitle(title) {
  return /\b(?:the\s+)?final\s+season\b|\btemporada\s+final\b/i.test(String(title || ""));
}

function seasonNumber(title) {
  const text = String(title || "").replace(PAREN_TAG_RE, " ").trim();
  const numeric = text.match(/(?:season|temporada)\s*(\d+)|(\d+)(?:st|nd|rd|th|da|ra|ta|va|na)?\s*(?:season|temporada)/i);
  if (numeric) return Number(numeric[1] || numeric[2]);
  const shortTag = text.match(/\b[ST](\d{1,2})\b/i);
  if (shortTag) return Number(shortTag[1]);
  const namedRoman = text.match(/(?:season|temporada)\s*(VIII|VII|VI|IV|V|III|II|I)\b/i)?.[1]?.toUpperCase();
  if (namedRoman && ROMAN_MAP[namedRoman]) return ROMAN_MAP[namedRoman];
  // Numeración romana al final (ej. "Overlord II", "Overlord III", "DanMachi IV")
  const strippedPart = text.replace(/\b(?:part|parte|cour)\s*\d+\b/gi, "").trim();
  const trailingRoman = strippedPart.match(/(?:^|[\s:\-])(VIII|VII|VI|IV|V|III|II)\s*$/)?.[1]?.toUpperCase();
  if (trailingRoman && ROMAN_MAP[trailingRoman]) return ROMAN_MAP[trailingRoman];
  // Número suelto al final (ej. "Boku no Hero Academia 4", "Cyberpunk: Edgerunners 2"), excluyendo años
  const trailingDigit = strippedPart.match(/(?:^|[\s:\-])([2-9])\s*$/)?.[1];
  if (trailingDigit) return Number(trailingDigit);
  return null;
}

function familyTitle(title) {
  return String(title || "")
    .replace(PAREN_TAG_RE, " ")
    .replace(SEASON_EXPR_RE, " ")
    .replace(/(?:^|[\s:\-])(VIII|VII|VI|IV|V|III|II)\s*$/, "")
    .replace(/(?:^|[\s:\-])([2-9])\s*$/, "")
    .replace(/[\s:\-–—]+$/g, "")
    .replace(/\s{2,}/g, " ")
    .trim();
}

function seasonFamily(title) {
  return normalizeTitle(familyTitle(title));
}

function seasonPart(title) {
  return Number(String(title || '').match(/\b(?:part|parte|cour)\s*(\d+)\b/i)?.[1] || 1);
}

function formatSeasonName(number, part, title) {
  if (isFinalSeasonTitle(title)) {
    return part > 1 ? `Temporada Final · Parte ${part}` : "Temporada Final";
  }
  return part > 1 ? `Temporada ${number} · Parte ${part}` : `Temporada ${number}`;
}

function normalizeAnimeDetail(raw, slug) {
  const info = raw?.data || raw || {};
  if (!info.title) throw new Error("El proveedor no devolvió un título de anime");
  const mapEpisodes = (episodes, season) => (episodes || []).map((ep, idx) => {
    const inferred = String(ep.url || "").match(/(?:\/|-)(\d+)\/?$/)?.[1];
    const number = Number(ep.number ?? ep.episode ?? inferred ?? idx + 1);
    return { number: Number.isFinite(number) && number > 0 ? number : idx + 1,
      season, title: ep.title || `Episodio ${number}`, url: ep.url || "" };
  });
  const inferredSeason = seasonNumber(info.title) || 1;
  const part = seasonPart(info.title);
  const seasons = Array.isArray(info.seasons) && info.seasons.some(s => s.episodes?.length)
    ? info.seasons.map(s => {
      const number = Number(s.season ?? s.number ?? 1);
      const sPart = s.part || seasonPart(s.title || s.name);
      return { number, part: sPart, slug: s.slug || slug, provider: s.provider,
        name: s.name || formatSeasonName(number, sPart, s.title), episodes: mapEpisodes(s.episodes, number) };
    }) : [{ number: inferredSeason, part, slug, name: formatSeasonName(inferredSeason, part, info.title),
      episodes: mapEpisodes(info.episodes, inferredSeason) }].filter(s => s.episodes.length);
  return { id: slug, slug, title: info.title, type: "anime", seasons,
    synopsis: info.synopsis || info.description || "", poster: info.poster || info.image || "",
    backdrop: info.backdrop || null, trailer: info.trailer || null,
    year: releaseYear(info)?.toString() || null, rating: info.rating ?? info.score ?? null,
    genres: (info.genres || []).map(g => typeof g === "string" ? { name: g } : g) };
}

/** Only merge explicitly related seasons with the same series family, preserving each provider slug. */
async function enrichAnimeSeasons(raw, slug, service, provider) {
  const info = raw?.data || raw;
  const detail = normalizeAnimeDetail(raw, slug);
  const family = seasonFamily(info.title);
  const queryTitle = familyTitle(info.title);
  if (!family || !queryTitle) return detail;
  const search = service.searchAnime
    ? await withTimeout(Promise.resolve().then(() => service.searchAnime(queryTitle)).catch(() => null), 4500, null)
    : null;
  const rows = Array.isArray(search) ? search : search?.data?.results || search?.data || [];
  const references = [...(info.seasons || []), ...(Array.isArray(rows) ? rows : [])].filter(item => {
    if (item.episodes?.length) return false;
    const itemSlug = String(item.slug || item.id || "");
    const itemTitle = String(item.title || item.name || "");
    if (!itemSlug || itemSlug === slug) return false;
    if (SPECIAL_EXCLUDE_RE.test(itemSlug) || SPECIAL_EXCLUDE_RE.test(itemTitle)) return false;
    return seasonFamily(itemTitle) === family;
  }).map(item => {
    const itemSlug = String(item.slug || item.id || "");
    const itemTitle = String(item.title || item.name || "");
    const explicitNum = seasonNumber(itemTitle);
    const isFinal = isFinalSeasonTitle(itemTitle);
    return {
      ...item,
      slug: itemSlug,
      title: itemTitle,
      actualNumber: explicitNum || (isFinal ? 99 : 1),
      isFinal,
      part: seasonPart(itemTitle),
    };
  });
  const existingSlugs = new Set(detail.seasons.map(season => season.slug));
  const unique = [...new Map(references.filter(item => !existingSlugs.has(item.slug)).map(item => [item.slug, item])).values()]
    .sort((a, b) => a.actualNumber - b.actualNumber || a.part - b.part).slice(0, 10);
  if (!unique.length) return detail;
  const additions = await collectReady(unique.map(item => async () => {
    const result = await withTimeout(Promise.resolve().then(() => service.getAnimeInfo(item.slug)).catch(() => null), 5000, null);
    if (!result) return null;
    const candidate = normalizeAnimeDetail(result, item.slug);
    if (seasonFamily(candidate.title) !== family) return null;
    const candNum = seasonNumber(candidate.title) || (isFinalSeasonTitle(candidate.title) ? 99 : 1);
    const candPart = seasonPart(candidate.title);
    if (candNum !== item.actualNumber || candPart !== item.part) return null;
    const episodes = candidate.seasons.flatMap(season => season.episodes);
    if (!episodes.length) return null;
    return {
      number: item.actualNumber,
      part: item.part,
      isFinal: item.isFinal,
      name: formatSeasonName(item.actualNumber, item.part, candidate.title),
      slug: item.slug,
      provider,
      episodes: episodes.map(episode => ({ ...episode, season: item.actualNumber })),
    };
  }), { timeoutMs: 10000, graceMs: 10000, concurrency: 3 });

  const merged = [...detail.seasons, ...additions].sort((a, b) => a.number - b.number || a.part - b.part);
  // Asigna número secuencial real a temporadas etiquetadas solo como "Final Season" (99)
  let maxRegular = merged.reduce((acc, s) => (s.number < 90 ? Math.max(acc, s.number) : acc), 0);
  detail.seasons = merged.map(s => {
    if (s.number >= 90) {
      const assigned = maxRegular + 1;
      maxRegular = assigned;
      return {
        number: assigned,
        part: s.part,
        name: s.name,
        slug: s.slug,
        provider: s.provider,
        episodes: s.episodes.map(ep => ({ ...ep, season: assigned })),
      };
    }
    return { number: s.number, part: s.part, name: s.name, slug: s.slug, provider: s.provider, episodes: s.episodes };
  });
  return detail;
}

/** Search the correct anime catalog; never reuse an unrelated movie slug on another site. */
async function findAnimeDetail(slug, providers) {
  const query = String(slug).split("/").filter(Boolean).pop().replace(/-/g, " ");
  const target = normalizeTitle(query);
  const tasks = providers.map(async ({ name, service }) => {
    const result = await withTimeout(service.searchAnime(query), 3500, null);
    const rows = Array.isArray(result) ? result : result?.data?.results || result?.data || [];
    const match = (Array.isArray(rows) ? rows : []).find(row => normalizeTitle(row.title) === target);
    if (!match) throw new Error("Sin coincidencia exacta de anime");
    const candidateSlug = match.slug || match.id;
    if (!candidateSlug) throw new Error("Anime sin identificador");
    const raw = await withTimeout(service.getAnimeInfo(String(candidateSlug)), 6500, null);
    if (!raw) throw new Error("El proveedor de anime tardó demasiado");
    const data = await enrichAnimeSeasons(raw, String(candidateSlug), service, name);
    return { data, source: name, slug: String(candidateSlug) };
  });
  try { return await Promise.any(tasks); } catch { return null; }
}

module.exports = { normalizeAnimeDetail, findAnimeDetail, enrichAnimeSeasons, seasonNumber, seasonFamily };
