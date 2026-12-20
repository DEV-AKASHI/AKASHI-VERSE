const express = require("express");
const crypto = require("node:crypto");
const axios = require("axios");
const { dailyRateLimit } = require("../middlewares/rate-limit");
const pelisplusService = require("../services/pelisplus.service");
const cuevanaService = require("../services/cuevana.service");
const repelishdService = require("../services/repelishd.service");
const pelisflixService = require("../services/pelisflix.service");
const cinecalidadService = require("../services/cinecalidad.service");
const uhd4kService = require("../services/uhd4k.service");
const plutoTvService = require("../services/plutotv.service");
const subtitlesService = require("../services/subtitles.service");
const realDebridService = require("../services/realdebrid.service");
const animeytService = require("../services/animeyt.service");
const animeav1Service = require("../services/animeav1.service");
const poseidonService = require("../services/poseidon.service");
const seriesflixService = require("../services/seriesflix.service");
const jkanimeService = require("../services/jkanime.service");
const tioanimeService = require("../services/tioanime.service");
const animegratisService = require("../services/animegratis.service");
const animeServices = { jkanime: jkanimeService, tioanime: tioanimeService, animeav1: animeav1Service, animegratis: animegratisService };
async function readAnimeLinks(provider, slug, episode) {
  if (provider === "animegratis") return animegratisService.getEpisodeLinksFor(slug, episode);
  const urls = { jkanime: `https://jkanime.net/${slug}/${Number(episode || 1)}/`,
    tioanime: `https://tioanime.com/ver/${slug}-${Number(episode || 1)}`,
    animeav1: `https://animeav1.com/media/${slug}/${Number(episode || 1)}` };
  return animeServices[provider].getEpisodeLinks(urls[provider]);
}
const unlimplayService = require("../services/unlimplay.service");

const { withTimeout, collectReady } = require("../utils/async-budget");
const { singleFlight } = require("../utils/single-flight");
const { probeStream } = require("../utils/stream-probe");
const { getResolvedHeaders } = require("../utils/resolved-headers");
const { isLikelyVideoUrl } = require("../utils/http");
const { isAdResource, uniqueServerCandidates } = require('../utils/media-candidates');
const runPreflight = singleFlight();
const { normalizeAnimeDetail, findAnimeDetail, enrichAnimeSeasons } = require("../services/anime-detail");
const downloadService = require("../services/download.service");
const { resolveEmbedUrl } = require("../utils/resolvers");
const { getCachedSubtitles } = require("../utils/resolvers/streamwish.resolver");
const {
  isCircuitOpen,
  recordProviderFailure,
  recordProviderSuccess,
  normalizeLanguageLabel,
  getCached,
  setCached,
  cleanContentTitle,
} = require("../utils/cache");
const { ApiError } = require("../utils/api-error");
const { normalizeArtworkTree } = require("../utils/image-hd");
const { resolveTrailerPreview, isDirectVideoPreview } = require("../utils/trailer-preview");
const { findVerifiedContent, findVerifiedServers, findAllVerifiedServers } = require("../services/verified-content");
const { releaseYear } = require('../utils/release-year');
const genericServices = {
  pelisplus: pelisplusService,
  poseidon: poseidonService,
  pelisflix: pelisflixService,
  seriesflix: seriesflixService,
  cinecalidad: cinecalidadService,
  repelishd: repelishdService,
  pluto: plutoTvService,
  cuevana3: cuevanaService,
};
// Proveedores HTTP rápidos para respaldo multiproveedor en /preflight (sin lanzar Puppeteer)
const fastFallbackServices = {
  pluto: plutoTvService,
  pelisflix: pelisflixService,
  poseidon: poseidonService,
  seriesflix: seriesflixService,
  cinecalidad: cinecalidadService,
  repelishd: repelishdService,
  pelisplus: pelisplusService,
};
function providerFor(slug, explicit) {
  if (explicit) return explicit;
  const path = String(slug || "").replace(/^\//, "");
  if (path.startsWith("uhd4k/")) return "uhd4k";
  if (path.startsWith("rd4k/")) return "rd4k";
  if (path.startsWith("pluto/")) return "pluto";
  if (/^(pelicula|serie)\/\d+\//.test(path)) return "poseidon";
  if (/^(pelicula|serie)\//.test(path)) return "pelisflix";
  if (/^ver-(?:pelicula|serie)\//.test(path)) return "cinecalidad";
  if (path.includes("-online-espanol")) return "repelishd";
  return path.includes("/") ? "cuevana3" : "pelisplus";
}

// Registro acotado en memoria para envolver manifiestos HLS sin extensión .m3u8 (p. ej. nupload/ibra.lat/?s=...)
// Solo sirve texto #EXTM3U (~3 KB); los segmentos .ts se transmiten directo al reproductor nativo sin pasar por la API.
const hlsManifestStore = new Map();
const HLS_MANIFEST_TTL_MS = 20 * 60 * 1000;
const HLS_MANIFEST_MAX = 200;

function registerHlsManifest(upstreamUrl, headers = {}) {
  const now = Date.now();
  for (const [k, v] of hlsManifestStore.entries()) {
    if (now - v.createdAt > HLS_MANIFEST_TTL_MS) hlsManifestStore.delete(k);
  }
  while (hlsManifestStore.size >= HLS_MANIFEST_MAX) {
    hlsManifestStore.delete(hlsManifestStore.keys().next().value);
  }
  const token = crypto.randomBytes(12).toString("hex");
  hlsManifestStore.set(token, { upstreamUrl, headers: { ...headers }, createdAt: now });
  return token;
}

function buildPublicBaseUrl(req) {
  const forwardedProto = String(req.headers?.["x-forwarded-proto"] || "").split(",")[0].trim();
  const proto = forwardedProto || req.protocol || "https";
  const host = String(req.headers?.["x-forwarded-host"] || req.get?.("host") || "").split(",")[0].trim();
  return host ? `${proto}://${host}` : "";
}

function rewritePlaylistRelativeUrls(playlistText, baseUrl) {
  return String(playlistText || "")
    .split(/\r?\n/)
    .map((line) => {
      const trimmed = line.trim();
      if (!trimmed) return line;
      if (trimmed.startsWith("#")) {
        return line.replace(/URI="([^"]+)"/gi, (_m, uri) => {
          try {
            return `URI="${new URL(uri, baseUrl).href}"`;
          } catch {
            return `URI="${uri}"`;
          }
        });
      }
      try {
        return new URL(trimmed, baseUrl).href;
      } catch {
        return trimmed;
      }
    })
    .join("\n");
}

const catalogIdentities = new Map();
const identityKey = (provider, type, slug) => JSON.stringify([provider, type, slug]);
function rememberCatalogIdentity(body) {
  const rows = Array.isArray(body?.data) ? body.data : body?.data?.items || body?.data?.results || [];
  for (const row of rows) {
    if (!row?.provider || !row?.type || !row?.slug || !row?.title) continue;
    row.year = releaseYear(row) || rememberedIdentity(row.provider, row.type, row.slug).year || null;
    catalogIdentities.set(identityKey(row.provider, row.type, row.slug), {
      title: row.title, year: row.year, originalTitle: row.originalTitle, storedAt: Date.now(),
    });
    if (catalogIdentities.size > 1500) catalogIdentities.delete(catalogIdentities.keys().next().value);
  }
}
function rememberedIdentity(provider, type, slug) {
  const stored = catalogIdentities.get(identityKey(provider, type, slug));
  return stored && Date.now() - stored.storedAt < 30 * 60 * 1000 ? stored : {};
}

const router = express.Router();

// Escala automáticamente todas las portadas y backdrops a HD en respuestas JSON del catálogo.
router.use((req, res, next) => {
  const originalJson = res.json.bind(res);
  res.json = (body) => {
    if (req.signal?.aborted || res.writableEnded || res.destroyed) return res;
    try {
      body = normalizeArtworkTree(body);
      if (["search", "catalog", "recent", "latest-episodes"].includes(req.path.split("/")[1])) rememberCatalogIdentity(body);
    } catch { /* nunca bloquear la respuesta */ }
    return originalJson(body);
  };
  next();
});

function asyncHandler(handler) {
  return async (req, res, next) => {
    try {
      await handler(req, res, next);
    } catch (error) {
      if (req.signal?.aborted || res.writableEnded || res.destroyed) return;
      next(error);
    }
  };
}

function normalizedTitle(value) {
  return String(value || "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]/g, "");
}

async function findCuevanaEpisodeServers(title, season, episode, originalSlug) {
  if (isCircuitOpen("cuevana")) return null;
  if (!title && !originalSlug) return null;

  try {
    const query = title ? title.trim() : originalSlug.replace(/-/g, ' '); 
    const target = normalizedTitle(query);
    const matches = await cuevanaService.searchContent(query);
    let candidate = (matches || []).find((item) => {
      const type = String(item.type || "").toLowerCase();
      const candidateTitle = normalizedTitle(item.title);
      // Solo aceptamos coincidencias exactas del titulo (o si el titulo limpio esta contenido y es serie)
      return (type === "series" || type === "serie") &&
        (candidateTitle === target || candidateTitle === target + ' latino');
    });

    if (!candidate && originalSlug) {
      // Intento secundario con el slug
      const slugQuery = originalSlug.replace(/-/g, ' ').trim();
      const slugTarget = normalizedTitle(slugQuery);
      const slugMatches = await cuevanaService.searchContent(slugQuery);
      candidate = (slugMatches || []).find((item) => {
        const type = String(item.type || "").toLowerCase();
        const candidateTitle = normalizedTitle(item.title);
        return (type === "series" || type === "serie") &&
          (candidateTitle === slugTarget || candidateTitle === `${slugTarget}latino`);
      });
    }

    if (!candidate?.slug) return null;
    const data = await cuevanaService.getEpisodeServers(candidate.slug, season, episode);
    recordProviderSuccess("cuevana");
    return Array.isArray(data?.servers) && data.servers.length > 0 ? data : null;
  } catch (error) {
    recordProviderFailure("cuevana", error);
    console.error("Cuevana fallback failed:", error.message);
    return null;
  }
}

function mapAnimeLinkPayload(linkRes, defaultLang = "Subtitulado") {
  const out = [];
  const pushList = (list, lang) => {
    if (!Array.isArray(list)) return;
    for (const l of list) {
      const embedUrl = l?.url || l?.embedUrl;
      if (!embedUrl) continue;
      out.push({
        name: l.server || l.name || "Servidor",
        language: l.language || lang,
        quality: l.quality || null,
        parentUrl: l.parentUrl,
        embedUrl,
      });
    }
  };
  if (linkRes?.data?.servers) {
    pushList(linkRes.data.servers.dub, "Español Latino");
    pushList(linkRes.data.servers.sub, "Subtitulado");
  }
  const rawLinks = Array.isArray(linkRes?.data?.links)
    ? linkRes.data.links
    : Array.isArray(linkRes?.links)
      ? linkRes.links
      : Array.isArray(linkRes)
        ? linkRes
        : [];
  pushList(rawLinks, defaultLang);
  const seen = new Set();
  return out.filter((s) => {
    if (seen.has(s.embedUrl)) return false;
    seen.add(s.embedUrl);
    return true;
  });
}

async function findAnimeFallbackServers(slug, title, episode, excludeProvider) {
  const query = String(title || slug || "").replace(/-/g, " ").trim();
  if (!query) return [];
  const epNum = Math.max(1, Number(episode || 1));
  const targetNorm = normalizedTitle(query);
  const pickSlug = (results) => {
    const list = Array.isArray(results) ? results : [];
    const exact = list.find((it) => normalizedTitle(it.title) === targetNorm);
    return exact?.slug || exact?.id || null;
  };

  const tasks = [];
  if (excludeProvider !== "animegratis") {
    tasks.push((async () => {
      const response = await withTimeout(animegratisService.searchAnime(query).catch(() => null), 3500, null);
      const candidate = pickSlug(response?.data);
      if (!candidate) return [];
      const links = await withTimeout(animegratisService.getEpisodeLinksFor(candidate, epNum).catch(() => null), 5000, null);
      return mapAnimeLinkPayload(links, "Subtitulado");
    })());
  }
  if (excludeProvider !== "tioanime") {
    tasks.push((async () => {
      const res = await withTimeout(tioanimeService.searchAnime(query).catch(() => null), 4500, null);
      const cand = pickSlug(res?.data?.results || res?.data || res);
      if (!cand) return [];
      const links = await withTimeout(
        tioanimeService.getEpisodeLinks(`https://tioanime.com/ver/${cand}-${epNum}`).catch(() => null),
        5000,
        null,
      );
      return mapAnimeLinkPayload(links, "Subtitulado");
    })());
  }
  if (excludeProvider !== "animeav1") {
    tasks.push((async () => {
      const res = await withTimeout(animeav1Service.searchAnime(query).catch(() => null), 4500, null);
      const list = res?.data?.results || res?.data || res || [];
      const exact = (Array.isArray(list) ? list : []).find((it) => normalizedTitle(it.title) === targetNorm);
      const epUrl = exact?.slug ? `https://animeav1.com/media/${exact.slug}/${epNum}` : null;
      if (!epUrl) return [];
      const links = await withTimeout(animeav1Service.getEpisodeLinks(epUrl).catch(() => null), 5000, null);
      return mapAnimeLinkPayload(links, "Subtitulado");
    })());
  }
  if (excludeProvider !== "jkanime") {
    tasks.push((async () => {
      const res = await withTimeout(jkanimeService.searchAnime(query).catch(() => null), 4500, null);
      const cand = pickSlug(res?.data?.results || res?.data || res);
      if (!cand) return [];
      const links = await withTimeout(
        jkanimeService.getEpisodeLinks(`https://jkanime.net/${cand}/${epNum}/`).catch(() => null),
        5000,
        null,
      );
      return mapAnimeLinkPayload(links, "Subtitulado");
    })());
  }
  if (excludeProvider !== "animeyt") {
    tasks.push((async () => {
      const data = await withTimeout(
        animeytService.getEpisodeServersByTitle(query, 1, epNum).catch(() => null),
        5000,
        null,
      );
      return Array.isArray(data?.servers) ? data.servers : [];
    })());
  }

  const settled = await Promise.allSettled(tasks);
  const merged = [];
  const seen = new Set();
  for (const r of settled) {
    if (r.status !== "fulfilled" || !Array.isArray(r.value)) continue;
    for (const srv of r.value) {
      const u = srv?.embedUrl || srv?.url;
      if (u && !seen.has(u)) {
        seen.add(u);
        merged.push(srv);
      }
    }
  }
  return merged;
}

// Aplicar middlewares globales de límites de tráfico (sin requerimiento de API Key)
router.use(dailyRateLimit);

/**
 * Buscar contenido (películas, series, anime)
 * GET /search?s=avatar o GET /search?q=avatar
 */
const searchCache = new Map();
const infoCache = new Map();
const SEARCH_INFO_CACHE_TTL_MS = 10 * 60 * 1000;

router.get(
  "/search",
  asyncHandler(async (req, res) => {
    const query = req.query.s || req.query.q || "";

    if (!query) {
      throw new ApiError(400, "El parametro de busqueda 's' o 'q' es requerido");
    }

    const page = Math.max(1, Number(req.query.page) || 1);
    const searchCacheKey = `${String(query).trim().toLowerCase()}:${page}`;
    const cachedSearch = getCached(searchCache, searchCacheKey, SEARCH_INFO_CACHE_TTL_MS);
    if (cachedSearch) {
      return res.status(200).json(cachedSearch);
    }

    const extraAnimePromise = withTimeout(animegratisService.searchAnime(query).catch(() => null), 2200, null);
    let data = [];
    let source = "aggregate";

    // 1. Buscamos en PelisPlus, RePelisHD, PoseidonHD, SeriesFlixHD, JKAnime y TioAnime en paralelo con timeout ágil
    try {
      const asciiQuery = String(query)
        .normalize("NFD")
        .replace(/[\u0300-\u036f]/g, "")
        .trim();
      const [ppData, rpData, poseidonData, pfData, sfData, plutoData, jkData, tioData] = await Promise.all([
        withTimeout(pelisplusService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(repelishdService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(poseidonService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(pelisflixService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(seriesflixService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(plutoTvService.searchContent(query).catch(() => []), 2800, []),
        withTimeout(jkanimeService.searchAnime(asciiQuery || query).catch(() => []), 2800, []),
        withTimeout(tioanimeService.searchAnime(asciiQuery || query).catch(() => []), 2800, []),
      ]);

      const ppMapped = (ppData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "pelisplus" }));
      const rpMapped = (rpData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "repelishd" }));
      const poseidonMapped = (poseidonData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "poseidon" }));
      const pfMapped = (pfData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "pelisflix" }));
      const sfMapped = (sfData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "seriesflix" }));
      const plutoMapped = (plutoData || []).map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug), provider: "pluto" }));
      const jkList = Array.isArray(jkData)
        ? jkData
        : Array.isArray(jkData?.data?.results)
          ? jkData.data.results
          : Array.isArray(jkData?.data)
            ? jkData.data
            : [];
      const tioList = Array.isArray(tioData)
        ? tioData
        : Array.isArray(tioData?.data?.results)
          ? tioData.data.results
          : Array.isArray(tioData?.data)
            ? tioData.data
            : [];
      const jkMapped = jkList.map(item => ({
        id: item.slug || item.id,
        slug: item.slug || item.id,
        title: cleanContentTitle(item.title, item.slug),
        poster: item.poster || item.image || "",
        type: "anime",
        provider: "jkanime",
      }));
      const tioMapped = tioList.map(item => ({
        id: item.slug || item.id,
        slug: item.slug || item.id,
        title: cleanContentTitle(item.title, item.slug),
        poster: item.poster || item.image || "",
        type: "anime",
        provider: "tioanime",
      }));

      const rawCombined = [...jkMapped, ...tioMapped, ...plutoMapped, ...poseidonMapped, ...pfMapped, ...rpMapped, ...ppMapped, ...sfMapped];

      // Deduplicar resultados entre proveedores por clave canónica (tipo + título normalizado)
      const seenSearchKeys = new Set();
      data = [];
      for (const item of rawCombined) {
        const itemType = String(item.type || "movie").toLowerCase().trim();
        const norm = normalizedTitle(item.title);
        if (!norm) continue;
        const key = `${itemType}:${norm}`;
        if (!seenSearchKeys.has(key)) {
          seenSearchKeys.add(key);
          data.push(item);
        }
      }

      // Ordenar inteligentemente los resultados combinados para poner las coincidencias más cercanas al query al principio
      const lowerQuery = query.toLowerCase().trim();
      data.sort((a, b) => {
        const aTitle = a.title.toLowerCase();
        const bTitle = b.title.toLowerCase();

        // Coincidencia exacta de título
        const aExact = aTitle === lowerQuery || aTitle === `[${lowerQuery}]`;
        const bExact = bTitle === lowerQuery || bTitle === `[${lowerQuery}]`;
        if (aExact && !bExact) return -1;
        if (!aExact && bExact) return 1;

        // Comienza con el query
        const aStarts = aTitle.startsWith(lowerQuery) || aTitle.startsWith(`[${lowerQuery}`);
        const bStarts = bTitle.startsWith(lowerQuery) || bTitle.startsWith(`[${lowerQuery}`);
        if (aStarts && !bStarts) return -1;
        if (!aStarts && bStarts) return 1;

        // Contiene el query
        const aIncludes = aTitle.includes(lowerQuery);
        const bIncludes = bTitle.includes(lowerQuery);
        if (aIncludes && !bIncludes) return -1;
        if (!aIncludes && bIncludes) return 1;

        return 0;
      });

      if (data.length > 0) {
        source = rpMapped.length > 0 ? "repelishd" : "pelisplus";
      }
    } catch (error) {
      console.error("Error en búsqueda paralela:", error.message);
    }

    // 2. Si aún no obtuvimos resultados, probamos en Cuevana3, AnimeYT, JKAnime y TioAnime en paralelo
    if (data.length === 0) {
      try {
        const [cuevanaData, animeytData, jkanimeData, tioanimeData] = await Promise.all([
          withTimeout(cuevanaService.searchContent(query).catch(() => []), 7500, []),
          withTimeout(animeytService.searchContent(query).catch(() => []), 7500, []),
          withTimeout(jkanimeService.searchAnime(query).catch(() => []), 7500, []),
          withTimeout(tioanimeService.searchAnime(query).catch(() => []), 7500, []),
        ]);
        const cMapped = (cuevanaData || []).map(item => ({ ...item, provider: "cuevana3" }));
        const aMapped = (animeytData || []).map(item => ({ ...item, provider: "animeyt" }));
        const jMapped = (Array.isArray(jkanimeData) ? jkanimeData : jkanimeData?.data || []).map(item => ({
          id: item.slug || item.id,
          slug: item.slug || item.id,
          title: item.title,
          poster: item.poster || item.image || "",
          type: "anime",
          provider: "jkanime",
        }));
        const tMapped = (Array.isArray(tioanimeData) ? tioanimeData : tioanimeData?.data || []).map(item => ({
          id: item.slug || item.id,
          slug: item.slug || item.id,
          title: item.title,
          poster: item.poster || item.image || "",
          type: "anime",
          provider: "tioanime",
        }));
        const rawFallback = [...cMapped, ...jMapped, ...tMapped, ...aMapped];
        const seenFallbackKeys = new Set();
        data = [];
        for (const item of rawFallback) {
          const itemType = String(item.type || "movie").toLowerCase().trim();
          const norm = normalizedTitle(item.title);
          if (!norm) continue;
          const key = `${itemType}:${norm}`;
          if (!seenFallbackKeys.has(key)) {
            seenFallbackKeys.add(key);
            data.push(item);
          }
        }
        source = data.length > 0 ? (cMapped.length > 0 ? "cuevana3" : jMapped.length > 0 ? "jkanime" : "animeyt") : "none";
      } catch (error) {
        console.error("Error buscando en fallbacks:", error.message);
      }
    }

    const extraAnime = await extraAnimePromise;
    const seenIdentities = new Set(data.map(item => `${item.provider}:${item.slug || item.id}`));
    for (const item of extraAnime?.data || []) {
      const key = `${item.provider}:${item.slug || item.id}`;
      if (!seenIdentities.has(key)) { data.push(item); seenIdentities.add(key); }
    }

    const payload = {
      success: true,
      data,
      source,
    };
    if (Array.isArray(data) && data.length > 0) {
      setCached(searchCache, searchCacheKey, payload);
    }
    res.status(200).json(payload);
  })
);

const catalogCache = new Map();
const CATALOG_CACHE_TTL_MS = 10 * 60 * 1000;

/**
 * Obtener catálogo filtrado por tipo, género, año, orden y página
 * GET /catalog?type=movie&genre=accion&year=2026&sort=recent&page=1
 */
router.get(
  "/catalog",
  asyncHandler(async (req, res) => {
    const type = String(req.query.type || "movie"); // movie, series, anime, all
    const genre = String(req.query.genre || "");
    const year = String(req.query.year || "");
    const sort = String(req.query.sort || "");
    const page = Number(req.query.page || 1);
    const cacheKey = `${type}:${genre}:${year}:${sort}:${page}`;
    const cached = catalogCache.get(cacheKey);
    if (cached && Date.now() - cached.ts < CATALOG_CACHE_TTL_MS) {
      return res.status(200).json(cached.payload);
    }

    let data = await withTimeout(
      pelisplusService.getCatalog(type, genre, page, year, sort).catch(() => null),
      8500,
      null
    );

    // Fallback a PoseidonHD2 y PelisFlix cuando PelisPlus falla o devuelve vacío para películas, series o catálogo mixto
    if ((!data || !Array.isArray(data.items) || data.items.length === 0) && type !== "anime") {
      const poseidonData = await withTimeout(
        poseidonService.getCatalog(type, genre, page, year, sort).catch(() => null),
        8500,
        null
      );
      if (poseidonData && Array.isArray(poseidonData.items) && poseidonData.items.length > 0) {
        data = poseidonData;
      } else {
        const pfData = await withTimeout(
          pelisflixService.getCatalog(type, genre, page).catch(() => null),
          6500,
          null
        );
        if (pfData && Array.isArray(pfData.items) && pfData.items.length > 0) {
          data = pfData;
        }
      }
    }

    // Fallback a JKAnime si el catálogo de anime en PelisPlus falló o vino vacío
    if ((!data || !Array.isArray(data.items) || data.items.length === 0) && type === "anime") {
      const jk = await withTimeout(
        jkanimeService.getCatalog({ genre, year, page, filter: sort === "recent" ? "emision" : "" }).catch(() => null),
        8500,
        null
      );
      const jkItems = (jk?.data?.results || []).map(item => ({
        id: item.slug || item.id,
        slug: item.slug || item.id,
        title: item.title,
        poster: item.poster || item.image || "",
        year: Number(item.year) || null,
        type: "anime",
        provider: "jkanime",
      }));
      data = { items: jkItems, page, hasNextPage: jkItems.length >= 15 };
    }

    if (type === "anime" && Number(page) === 1 && !genre && !year && sort !== "recent") {
      const extra = await withTimeout(animegratisService.getCatalog({ page }).catch(() => null), 3500, null);
      const rows = extra?.data?.results || [];
      if (rows.length) data = { ...(data || {}), items: [...(data?.items || []), ...rows], page };
    }

    if (type !== "anime" && page === 1) {
      const plutoItems = await withTimeout(plutoTvService.getRecentVodItems(24).catch(() => []), 3500, []);
      const filteredPluto = plutoItems.filter(it => (type === "series" ? it.type === "series" : it.type === "movie")).slice(0, 8);
      if (filteredPluto.length > 0) {
        const existing = Array.isArray(data?.items) ? data.items : [];
        const seenNorm = new Set(existing.map(it => normalizedTitle(it.title)));
        const extras = filteredPluto.filter(it => !seenNorm.has(normalizedTitle(it.title)));
        data = {
          items: [...existing, ...extras],
          page,
          hasNextPage: data?.hasNextPage ?? true,
        };
      }
    }

    if (!data) {
      data = { items: [], page, hasNextPage: false };
    }

    if (data && data.items) {
      let mapped = data.items.map(item => ({
        ...item,
        title: cleanContentTitle(item.title, item.slug),
        provider: item.provider || "pelisplus",
      }));
      if (type === "anime" && sort === "recent" && !genre && !year) {
        const jkSeason = await withTimeout(
          jkanimeService.getCatalog({ filter: "emision", page }).catch(() => null),
          4500,
          null
        );
        const seasonItems = (jkSeason?.data?.results || []).map(item => ({
          id: item.slug || item.id,
          slug: item.slug || item.id,
          title: cleanContentTitle(item.title, item.slug || item.id),
          poster: item.poster || item.image || "",
          year: Number(item.year) || null,
          type: "anime",
          provider: "jkanime",
        }));
        const seenAnime = new Set();
        mapped = [...seasonItems, ...mapped].filter(it => {
          const k = normalizedTitle(it.title);
          if (!k || seenAnime.has(k)) return false;
          seenAnime.add(k);
          return true;
        });
      }
      if (year && genre) {
        const yNum = Number(year);
        const byYear = mapped.filter(it => !it.year || it.year === yNum);
        if (byYear.length > 0) mapped = byYear;
      }
      if (sort === "rating") {
        mapped.sort((a, b) => (parseFloat(b.rating) || 0) - (parseFloat(a.rating) || 0));
      } else if (sort === "recent") {
        mapped.sort((a, b) => (Number(b.year) || 0) - (Number(a.year) || 0));
      }
      data.items = mapped;
    }

    const payload = {
      success: true,
      data,
      source: data.items?.[0]?.provider || "pelisplus",
    };
    if (data.items && data.items.length > 0) {
      catalogCache.set(cacheKey, { ts: Date.now(), payload });
    }
    res.status(200).json(payload);
  })
);

const recentCache = new Map();
const EPISODE_FRESH_TTL_MS = 2 * 60 * 1000;
const EPISODE_STALE_TTL_MS = 15 * 60 * 1000;
const episodeUpdatesByType = { series: null, anime: null };
const runEpisodeUpdates = singleFlight();

router.get('/latest-episodes', asyncHandler(async (req, res) => {
  const payload = await runEpisodeUpdates('home', async () => {
    const now = Date.now();
    const seriesFresh = episodeUpdatesByType.series && (now - episodeUpdatesByType.series.at < EPISODE_FRESH_TTL_MS);
    const animeFresh = episodeUpdatesByType.anime && (now - episodeUpdatesByType.anime.at < EPISODE_FRESH_TTL_MS);

    if (seriesFresh && animeFresh) {
      return {
        success: true,
        data: {
          items: [...episodeUpdatesByType.series.items, ...episodeUpdatesByType.anime.items],
          page: 1,
          hasNextPage: false,
          unavailableProviders: [],
        },
        source: 'episode-updates',
      };
    }

    const [seriesPrimary, animePrimary] = await Promise.all([
      seriesFresh ? Promise.resolve({ items: episodeUpdatesByType.series.items, cached: true }) : withTimeout(seriesflixService.getLatestEpisodes().catch(() => null), 7000, null),
      animeFresh ? Promise.resolve({ items: episodeUpdatesByType.anime.items, cached: true }) : withTimeout(jkanimeService.getLatestEpisodes().catch(() => null), 7500, null),
    ]);

    const unavailableProviders = [];
    if (!seriesFresh && seriesPrimary === null) unavailableProviders.push('seriesflix');
    if (!animeFresh && animePrimary === null) unavailableProviders.push('jkanime');

    let seriesItems = Array.isArray(seriesPrimary?.items) ? seriesPrimary.items : [];
    let seriesFromFallback = false;
    if (!seriesFresh && seriesItems.length === 0) {
      const fallbackSeries = await withTimeout(poseidonService.getLatestEpisodes().catch(() => null), 5500, null);
      if (Array.isArray(fallbackSeries?.items) && fallbackSeries.items.length > 0) {
        seriesItems = fallbackSeries.items;
        seriesFromFallback = true;
      }
    }

    let animeItems = Array.isArray(animePrimary?.items) ? animePrimary.items : [];
    let animeFromFallback = false;
    if (!animeFresh && animeItems.length === 0) {
      const fallbackAnime = await withTimeout(tioanimeService.getLatestEpisodes().catch(() => null), 6000, null);
      if (Array.isArray(fallbackAnime?.items) && fallbackAnime.items.length > 0) {
        animeItems = fallbackAnime.items;
        animeFromFallback = true;
      }
    }

    if (!seriesFresh && seriesItems.length > 0) {
      seriesItems = seriesItems.map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug) }));
      episodeUpdatesByType.series = { at: Date.now(), items: seriesItems };
    } else if (!seriesFresh && episodeUpdatesByType.series && (now - episodeUpdatesByType.series.at < EPISODE_STALE_TTL_MS)) {
      seriesItems = episodeUpdatesByType.series.items;
    }

    if (!animeFresh && animeItems.length > 0) {
      animeItems = animeItems.map(item => ({ ...item, title: cleanContentTitle(item.title, item.slug) }));
      episodeUpdatesByType.anime = { at: Date.now(), items: animeItems };
    } else if (!animeFresh && episodeUpdatesByType.anime && (now - episodeUpdatesByType.anime.at < EPISODE_STALE_TTL_MS)) {
      animeItems = episodeUpdatesByType.anime.items;
    }

    const items = [
      ...(seriesFromFallback ? [] : seriesItems),
      ...(animeFromFallback ? [] : animeItems),
      ...(seriesFromFallback ? seriesItems : []),
      ...(animeFromFallback ? animeItems : []),
    ];
    if (items.length === 0 && unavailableProviders.length > 0) {
      throw new ApiError(503, 'No se pudieron consultar los capítulos recientes. Vuelve a actualizar.');
    }

    return {
      success: true,
      data: {
        items,
        page: 1,
        hasNextPage: false,
        unavailableProviders,
      },
      source: 'episode-updates',
    };
  });
  res.status(200).json(payload);
}));
const RECENT_CACHE_TTL_MS = 15 * 60 * 1000;

/**
 * Obtener novedades del proveedor conservando el año real cuando está disponible.
 * GET /recent?type=movie&page=1
 */
router.get(
  "/recent",
  asyncHandler(async (req, res) => {
    const type = String(req.query.type || "movie");
    const page = Number(req.query.page || 1);
    const cacheKey = `${type}:${page}`;
    const cached = recentCache.get(cacheKey);
    if (cached && Date.now() - cached.ts < RECENT_CACHE_TTL_MS) {
      return res.status(200).json(cached.payload);
    }

    let data = await withTimeout(
      pelisplusService.getRecentReleases(type, page).catch(() => null),
      8500,
      null
    );

    if ((!data || !Array.isArray(data.items) || data.items.length === 0) && type !== "anime") {
      const poseidonRecent = await withTimeout(
        poseidonService.getRecentReleases(type, page).catch(() => null),
        8500,
        null
      );
      if (poseidonRecent && Array.isArray(poseidonRecent.items) && poseidonRecent.items.length > 0) {
        data = poseidonRecent;
      }
    }

    if (type === "anime") {
      const jk = await withTimeout(
        jkanimeService.getCatalog({ filter: "emision", page }).catch(() => null),
        8500,
        null
      );
      const jkItems = (jk?.data?.results || []).map(item => ({
        id: item.slug || item.id,
        slug: item.slug || item.id,
        title: item.title,
        poster: item.poster || item.image || "",
        year: Number(item.year) || null,
        type: "anime",
        provider: "jkanime",
      }));
      const ppItems = (data?.items || []).map(item => ({
        ...item,
        year: item.year || null,
        provider: "pelisplus",
      }));
      const merged = [...jkItems, ...ppItems];
      if (merged.length > 0) {
        data = { items: merged, page, hasNextPage: true };
      }
    }

    if (type !== "anime" && page === 1) {
      const plutoItems = await withTimeout(plutoTvService.getRecentVodItems(24).catch(() => []), 3500, []);
      const filteredPluto = plutoItems.filter(it => (type === "series" ? it.type === "series" : it.type === "movie")).slice(0, 8);
      if (filteredPluto.length > 0) {
        const existing = Array.isArray(data?.items) ? data.items : [];
        const seenNorm = new Set(existing.map(it => normalizedTitle(it.title)));
        const extras = filteredPluto.filter(it => !seenNorm.has(normalizedTitle(it.title)));
        data = {
          items: [...existing, ...extras],
          page,
          hasNextPage: data?.hasNextPage ?? true,
        };
      }
    }

    if (!data) {
      data = { items: [], page, hasNextPage: false };
    } else if (data.items) {
      data.items = data.items.map(item => ({
        ...item,
        year: item.year || null,
        provider: item.provider || "pelisplus",
      }));
    }

    const payload = {
      success: true,
      data,
      source: data.items?.[0]?.provider || "pelisplus",
    };
    if (data.items && data.items.length > 0) {
      recentCache.set(cacheKey, { ts: Date.now(), payload });
    }
    res.status(200).json(payload);
  })
);

/**
 * Obtener géneros disponibles
 * GET /genres
 */
router.get(
  "/genres",
  asyncHandler(async (req, res) => {
    // Los géneros se obtienen de PelisPlus
    const data = await pelisplusService.getGenres();
    res.status(200).json({
      success: true,
      data,
      source: "pelisplus",
    });
  })
);

/**
 * Obtener detalles y servidores de reproducción de una película o serie
 * GET /info/:slug?type=movie
 */
router.get(
  "/info/*",
  asyncHandler(async (req, res) => {
    const slug = req.params[0];
    const type = String(req.query.type || "movie").toLowerCase();
    const provider = providerFor(slug, req.query.provider);
    const infoCacheKey = `${provider}:${type}:${slug}`;
    const cached = getCached(infoCache, infoCacheKey, SEARCH_INFO_CACHE_TTL_MS);
    if (cached) return res.status(200).json(cached);
    let found;
    if (provider === "uhd4k" || String(slug || "").startsWith("uhd4k/")) {
      const uhdData = uhd4kService.getContentInfo(slug);
      if (uhdData) found = { data: uhdData, source: "uhd4k", slug: uhdData.slug };
    } else if (provider === "rd4k" || String(slug || "").startsWith("rd4k/")) {
      const rdData = await withTimeout(realDebridService.getModern4kInfo(slug), 6500, null);
      if (rdData) found = { data: rdData, source: "rd4k", slug: rdData.slug };
    } else if (provider === "pluto" || String(slug || "").startsWith("pluto/")) {
      const plutoData = await withTimeout(plutoTvService.getContentInfo(slug, type), 7000, null);
      if (plutoData) found = { data: plutoData, source: "pluto", slug: plutoData.slug };
    } else if (type === "anime") {
      const services = animeServices;
      try {
        if (services[provider]) {
          const raw = await withTimeout(services[provider].getAnimeInfo(slug), 8000, null);
          if (raw) found = { data: await enrichAnimeSeasons(raw, slug, services[provider], provider), source: provider, slug };
        } else if (provider === "animeyt") {
          const data = await withTimeout(animeytService.getContentInfo(slug, "anime"), 8000, null);
          if (data) found = { data, source: provider, slug };
        }
      } catch { /* Search the anime catalog below, never a movie provider. */ }
      found ||= await findAnimeDetail(slug, [
        { name: "jkanime", service: jkanimeService }, { name: "tioanime", service: tioanimeService },
        { name: "animegratis", service: animegratisService },
      ].filter(item => item.name !== provider));
    } else {
      found = await findVerifiedContent({ ...rememberedIdentity(provider, type, slug), slug, type, provider,
        ...(req.query.title ? { title: req.query.title } : {}) }, genericServices);
      if (found && type === "series" && !found.data.seasons?.some(season => season.episodes?.length)) {
        const alternative = await findVerifiedContent({ slug, type, provider: found.source,
          title: found.data.title, originalTitle: found.data.originalTitle, year: found.data.year },
          genericServices, { skipPrimary: true, accept: data => data.seasons?.some(season => season.episodes?.length) });
        // Use the matching provider's complete identity and IDs; never graft its episodes onto another slug.
        if (alternative) found = alternative;
      }
    }
    if (!found) throw new ApiError(404, "No se encontró una coincidencia fiable para este contenido");
    const data = { ...found.data, slug: found.slug || found.data.slug, provider: found.source };
    data.year = releaseYear(data) || rememberedIdentity(found.source, type, data.slug || slug).year || null;
    if (data.year && data.slug) rememberCatalogIdentity({ data: [{ ...data, type }] });
    const existingTrailer = data.trailerUrl || data.trailer;
    if (!isDirectVideoPreview(existingTrailer) && data.title) {
      const resolvedPreview = await withTimeout(
        resolveTrailerPreview(data.originalTitle || data.title, type, data.year),
        3200,
        null,
      );
      if (resolvedPreview) {
        data.trailerUrl = resolvedPreview;
      }
    }
    const payload = { success: true, data, source: found.source };
    setCached(infoCache, infoCacheKey, payload);
    res.status(200).json(payload);
  })
);

/**
 * Resolver URL directa de tráiler/vista previa (.m4v / .mp4) para el Hero y tarjetas estilo Netflix
 * GET /preview?title=...&type=movie&year=2025
 */
router.get(
  "/preview",
  asyncHandler(async (req, res) => {
    const title = String(req.query.title || "").trim();
    const type = String(req.query.type || "movie").toLowerCase();
    const year = req.query.year ? Number(req.query.year) : null;
    if (!title) {
      return res.status(200).json({ success: true, data: { previewUrl: null } });
    }
    const previewUrl = await withTimeout(resolveTrailerPreview(title, type, year), 6500, null);
    res.status(200).json({
      success: true,
      data: { previewUrl: previewUrl || null },
    });
  })
);

/**
 * Obtener servidores de reproducción para un capítulo de una serie o anime
 * GET /servers?slug=breaking-bad&season=1&episode=1
 */
router.get(
  "/servers",
  asyncHandler(async (req, res) => {
    const slug = req.query.slug || req.query.serieSlug;
    const provider = providerFor(slug, req.query.provider);
    const season = Number(req.query.season || 1), episode = Number(req.query.episode || 1);
    if (!slug && !req.query.tmdbId) throw new ApiError(400, "Se requiere el identificador del contenido");
    if (provider === "unlimplay" && req.query.tmdbId) {
      const data = await unlimplayService.getEpisodeServers(req.query.tmdbId, season, episode);
      return res.status(200).json({ success: true, data, source: provider });
    }
    if (["jkanime", "tioanime", "animeav1", "animeyt", "animegratis"].includes(provider)) {
      const primaryLinks = animeServices[provider] ? await withTimeout(readAnimeLinks(provider, slug, episode).catch(() => null), 6500, null) : null;
      const links = mapAnimeLinkPayload(primaryLinks).length ? mapAnimeLinkPayload(primaryLinks)
        : await findAnimeFallbackServers(slug, req.query.title, episode, provider);
      if (!links.length) throw new ApiError(404, "No hay fuentes verificadas para este episodio");
      return res.status(200).json({ success: true, data: { servers: links }, source: provider });
    }
    const found = await findVerifiedServers({ slug, provider, type: "series", season, episode,
      title: req.query.title, year: req.query.year }, genericServices);
    if (!found) throw new ApiError(404, "No hay servidores verificados para esta temporada y episodio");
    res.status(200).json({ success: true, data: { servers: found.servers }, source: found.source });
  })
);

/**
 * Verificar servidores en paralelo y devolver solo los estables con su URL directa.
 * POST /preflight
 * Body: { slug?, type?, season?, episode?, title?, servers?: [{name, language, quality, embedUrl}] }
 * Si servers no llega, se obtienen del proveedor solicitado verificando la identidad.
 */
router.post(
  "/preflight",
  asyncHandler(async (req, res) => {
    const body = req.body || {};
    const { slug, type, season, episode, title, year, provider, servers: inputServers } = body;
    const publicBaseUrl = buildPublicBaseUrl(req);
    const rdToken = realDebridService.sanitizeToken(req.headers?.["x-real-debrid-token"]);
    const rdFlag = rdToken ? crypto.createHash("sha256").update(rdToken).digest("hex").slice(0, 8) : "";
    const key = JSON.stringify([slug, type, season, episode, title, year, provider, inputServers, rdFlag]);
    const payload = await runPreflight(key, async () => {
    console.log(`[PREFLIGHT] Request: slug=${slug} type=${type} provider=${provider} season=${season} episode=${episode} rd=${Boolean(rdToken)}`);
    let servers = Array.isArray(inputServers) ? inputServers : null;
    const deadline = Date.now() + 24000;
    const remaining = () => Math.max(0, deadline - Date.now());

    let selectedProvider = providerFor(slug, provider);
    let verifiedReference = { ...rememberedIdentity(selectedProvider, type, slug), slug, type, season, episode, provider: selectedProvider,
      ...(title ? { title } : {}), ...(year ? { year } : {}) };

    // Lanzar búsqueda de subtítulos universales (OpenSubtitles + traducción automática a español) en paralelo sin retrasar reproducción
    const imdbHint = String(slug || "").startsWith("rd4k/") ? String(slug).replace(/^rd4k\//, "") : undefined;
    const universalSubsPromise = (verifiedReference.title || title || imdbHint) && publicBaseUrl
      ? withTimeout(
          subtitlesService.findUniversalSubtitles({
            title: verifiedReference.title || title,
            originalTitle: verifiedReference.originalTitle,
            year: verifiedReference.year || year,
            type: type || "movie",
            season,
            episode,
            imdbId: imdbHint,
            publicBaseUrl,
          }).catch(() => []),
          4000,
          [],
        )
      : Promise.resolve([]);

    // Si el usuario tiene Real-Debrid activo, resolver en paralelo streams instantáneos 4K/1080p desde caché RD
    const rdPromise = rdToken && !inputServers?.length && selectedProvider !== "uhd4k"
      ? withTimeout(
          realDebridService.resolveRealDebridStreams({
            title: verifiedReference.title || title,
            originalTitle: verifiedReference.originalTitle,
            year: verifiedReference.year || year,
            type: type || "movie",
            season,
            episode,
            imdbId: imdbHint,
            token: rdToken,
          }).catch(() => []),
          11000,
          [],
        )
      : Promise.resolve([]);

    if (!servers?.length) {
      if (!slug) throw new ApiError(400, "Se requiere 'slug' o 'servers'");
      if (selectedProvider === "uhd4k" || String(slug || "").startsWith("uhd4k/")) {
        servers = uhd4kService.getDirectServers(slug);
        selectedProvider = "uhd4k";
      } else if (selectedProvider === "rd4k" || String(slug || "").startsWith("rd4k/")) {
        selectedProvider = "rd4k";
        servers = await rdPromise;
        if (!servers?.length) {
          throw new ApiError(
            rdToken ? 404 : 401,
            rdToken
              ? "No se encontró un enlace instantáneo en caché de Real-Debrid para este título"
              : "Conecta tu token de Real-Debrid en Ajustes para reproducir este estreno en 4K UHD",
          );
        }
      } else if (selectedProvider === "pluto" || String(slug || "").startsWith("pluto/")) {
        selectedProvider = "pluto";
        if (String(slug).startsWith("pluto/series/") || String(type || "").toLowerCase() === "series") {
          const epRes = await withTimeout(
            plutoTvService.getEpisodeServers(slug, Number(season || 1), Number(episode || 1)).catch(() => null),
            7000,
            null,
          );
          servers = epRes?.servers || [];
        } else {
          const info = await withTimeout(plutoTvService.getContentInfo(slug, "movie").catch(() => null), 7000, null);
          servers = info?.servers || [];
        }
      } else if (type === "anime") {
        const services = animeServices;
        if (services[provider]) {
          const links = await withTimeout(readAnimeLinks(provider, slug, Number(episode || 1)), 6500, null);
          servers = mapAnimeLinkPayload(links, "Subtitulado");
        }
        if (!servers?.length) servers = await withTimeout(findAnimeFallbackServers(slug, title, episode, provider), 6500, []);
      } else {
        const found = await withTimeout(findVerifiedServers({ ...verifiedReference, provider: selectedProvider }, genericServices), Math.min(12000, remaining()), null);
        if (found) {
          servers = found.servers;
          selectedProvider = found.source;
          verifiedReference = { ...verifiedReference, provider: found.source, title: found.data.title,
            originalTitle: found.data.originalTitle, year: found.data.year };
        }
      }
    }
    if (!servers?.length && rdToken) {
      servers = await rdPromise;
    }
    if (!servers?.length) throw new ApiError(404, "No hay fuentes verificadas para este contenido y episodio");

    servers = sortServersForPreflight(servers);
    if (!servers.length) throw new ApiError(404, 'No hay fuentes de video válidas para este episodio');
    const bestKnownQuality = Math.max(...servers.map(server => qualityRank(server.quality)));
    const TIMEOUT_MS = 14000;
    const primaryTimeoutMs = !inputServers?.length ? Math.min(11000, remaining()) : Math.min(TIMEOUT_MS, remaining());

    console.log(`[PREFLIGHT] Verifying up to ${servers.length} servers with bounded concurrency...`);

    async function tryServer(server, index, signal) {
      if (remaining() < 500) return null;
      const embedUrl = server.directUrl || server.embedUrl || server.url;
      if (!embedUrl) {
        console.log(`[PREFLIGHT] Server ${index}: skipped (no embedUrl)`);
        return null;
      }

      const headers = {};
      for (const [name, value] of Object.entries(server.headers || {})) {
        if (/^(referer|origin|user-agent)$/i.test(name) && typeof value === "string" && !/[\r\n]/.test(value)) {
          headers[name] = value;
        }
      }
      const start = Date.now();
      try {
        const directUrl = await resolveEmbedUrl(embedUrl, server.parentUrl || embedUrl, { signal });
        if (signal.aborted) return null;

        if (!directUrl || isAdResource(directUrl)) return null;
        if (/\.(html|css|js)(\?.*)?$/i.test(directUrl)) return null;
        const fromNupload = /(?:^|[/.])nupload\./i.test(String(embedUrl || ""));
        if (!fromNupload && !isLikelyVideoUrl(directUrl)) return null;
        if (!fromNupload &&
            !/\.(m3u8|mp4|webm|mpd)(\?.*)?$/i.test(directUrl) &&
            !/m3u8|stream|videos?/i.test(directUrl)) return null;

        Object.assign(headers, getResolvedHeaders(directUrl));
        const probeTimeout = servers.length <= 2 ? Math.min(8500, remaining()) : Math.min(6000, remaining());
        const probe = await probeStream(directUrl, { headers, signal, timeoutMs: probeTimeout,
          onFailure: process.env.HAVEN_PROBE_DEBUG === "1" ? detail => console.log("[MEDIA PROBE]", JSON.stringify(detail)) : undefined });
        if (!probe?.playable) return null;
        const latencyMs = Date.now() - start;

        let playableUrl = directUrl;
        if (probe.format === "hls" && !/m3u8/i.test(directUrl.split("?")[0]) && publicBaseUrl) {
          const manifestToken = registerHlsManifest(directUrl, headers);
          playableUrl = `${publicBaseUrl}/api/v1/content/hls-manifest/${manifestToken}/master.m3u8`;
        }

        const effectiveHeight = Math.max(Number(probe.maxHeight || 0), Number(server.verifiedHeightPx || 0));
        const effectiveWidth = Math.max(Number(probe.maxWidth || 0), Number(server.verifiedWidthPx || 0));

        const normalizedLang = normalizeLanguageLabel(server.language);
        const cachedSubs = getCachedSubtitles(embedUrl);
        const normalizedSubtitles = Array.isArray(server.subtitles) && server.subtitles.length > 0
          ? server.subtitles
          : cachedSubs;
        console.log(`[PREFLIGHT] Server ${index} OK: ${server.name || server.server} (${normalizedLang}) → ${latencyMs}ms (subs=${normalizedSubtitles.length})`);
        if (uhd4kService.isVerified4kResolution(effectiveWidth, effectiveHeight) && slug && selectedProvider !== "uhd4k") {
          uhd4kService.recordVerified4k({
            id: slug,
            slug,
            title: verifiedReference?.title || title || slug,
            year: verifiedReference?.year || year || null,
            type: type || "movie",
            provider: selectedProvider || "poseidon",
            widthPx: effectiveWidth,
            heightPx: effectiveHeight,
          });
        }
        return {
          name: server.name || server.server || `Servidor ${index + 1}`,
          language: normalizedLang,
          quality: effectiveHeight > 0 ? `${effectiveHeight}p` : server.quality || null,
          embedUrl,
          directUrl: playableUrl,
          subtitles: normalizedSubtitles,
          headers,
          latencyMs,
        };
      } catch (err) {
        if (!signal.aborted) console.log(`[PREFLIGHT] Server ${index} FAIL: ${server.name || server.server} → ${err.message}`);
        return null;
      }
    }

    let valid = await collectReady(servers.map((s, i) => signal => tryServer(s, i, signal)), { concurrency: 3,
      timeoutMs: primaryTimeoutMs, qualityGraceMs: bestKnownQuality >= 5 ? TIMEOUT_MS : 2500,
      isPreferred: value => qualityRank(value.quality) >= Math.max(5, bestKnownQuality) });

    let sourceLabel = "preflight";

    if (valid.length === 0 && !inputServers?.length && remaining() > 1500) {
      if (type === "anime") {
        const animeFallback = await withTimeout(
          findAnimeFallbackServers(slug, title, episode, selectedProvider),
          Math.min(5500, remaining()),
          [],
        );
        if (animeFallback?.length) {
          const sortedFallback = sortServersForPreflight(animeFallback);
          valid = await collectReady(sortedFallback.map((item, index) => signal => tryServer(item, index, signal)),
            { concurrency: 3, timeoutMs: Math.min(TIMEOUT_MS, remaining()), qualityGraceMs: 2500,
              isPreferred: value => qualityRank(value.quality) >= 5 });
          sourceLabel = "preflight+anime";
        }
      } else {
        // Recopilar servidores verificados de TODOS los proveedores alternativos activos (PelisFlix, Poseidon, SeriesFlix, CineCalidad...)
        const fallback = await withTimeout(
          findAllVerifiedServers(verifiedReference, fastFallbackServices, { skipPrimary: true }),
          Math.min(7000, remaining()),
          { servers: [], sources: [] },
        );
        if (fallback?.servers?.length) {
          const sortedFallback = sortServersForPreflight(fallback.servers);
          valid = await collectReady(sortedFallback.map((item, index) => signal => tryServer(item, index, signal)),
            { concurrency: 3, timeoutMs: Math.min(TIMEOUT_MS, remaining()), qualityGraceMs: 2500,
              isPreferred: value => qualityRank(value.quality) >= 5 });
          sourceLabel = `preflight+${(fallback.sources || ["fallback"]).join(",")}`;
        }
      }
      // If a series episode (e.g., an anime listed on SeriesFlix) still has 0 working servers,
      // try verified anime providers by exact title/episode as a final non-CAPTCHA fallback.
      if (valid.length === 0 && type === "series" && Number(season || 1) === 1 && remaining() > 2500) {
        const animeFallback = await withTimeout(
          findAnimeFallbackServers(slug, verifiedReference.title || title, episode, selectedProvider),
          Math.min(5500, remaining()),
          [],
        );
        if (animeFallback?.length) {
          const sortedAnimeFallback = sortServersForPreflight(animeFallback);
          valid = await collectReady(sortedAnimeFallback.map((item, index) => signal => tryServer(item, index, signal)),
            { concurrency: 3, timeoutMs: Math.min(TIMEOUT_MS, remaining()), qualityGraceMs: 2500,
              isPreferred: value => qualityRank(value.quality) >= 5 });
          if (valid.length > 0) sourceLabel = "preflight+anime";
        }
      }
    }

    // Anteponer streams instantáneos de Real-Debrid (si el usuario conectó su token)
    if (rdToken && selectedProvider !== "rd4k" && selectedProvider !== "uhd4k") {
      const rdStreams = await withTimeout(rdPromise, Math.min(2500, Math.max(300, remaining())), []);
      if (Array.isArray(rdStreams) && rdStreams.length > 0) {
        const existingUrls = new Set(valid.map((v) => v.directUrl));
        const rdValid = rdStreams
          .filter((s) => s.directUrl && !existingUrls.has(s.directUrl))
          .map((s) => ({
            name: s.name,
            language: normalizeLanguageLabel(s.language),
            quality: s.quality,
            embedUrl: s.directUrl,
            directUrl: s.directUrl,
            subtitles: [],
            headers: s.headers || {},
            latencyMs: 120,
          }));
        if (rdValid.length > 0) {
          valid = [...rdValid, ...valid];
          sourceLabel = sourceLabel.includes("real-debrid") ? sourceLabel : `real-debrid+${sourceLabel}`;
        }
      }
    }

    // Adjuntar subtítulos universales (Español nativo + Español traducido en vivo + Inglés) sin repetir URLs
    const universalSubs = await withTimeout(universalSubsPromise, 1500, []);
    if (Array.isArray(universalSubs) && universalSubs.length > 0 && valid.length > 0) {
      for (const srv of valid) {
        const existing = Array.isArray(srv.subtitles) ? srv.subtitles : [];
        const seenSub = new Set(existing.map((s) => s.url));
        srv.subtitles = [
          ...existing,
          ...universalSubs.filter((s) => s?.url && !seenSub.has(s.url)),
        ];
      }
    }

    valid.sort((a, b) => {
      const qDiff = qualityRank(b.quality) - qualityRank(a.quality);
      if (qDiff !== 0) return qDiff;
      return a.latencyMs - b.latencyMs;
    });

    console.log(`[PREFLIGHT] Result: ${valid.length}/${servers.length} servers working`);
    if (valid.length > 0) {
      console.log(`[PREFLIGHT] Best: ${valid[0].name} (${valid[0].language}) → ${valid[0].latencyMs}ms`);
    }

    return {
      success: true,
      data: {
        servers: valid,
        checked: servers.length,
        working: valid.length,
        resolutionHandled: true,
      },
      source: sourceLabel,
    };
    });
    res.status(200).json(payload);
  })
);

/**
 * Resolver una URL de embed a enlace directo de video (.mp4, .m3u8)
 * GET /resolve?url=https://streamwish.to/e/xxx
 */
router.get(
  "/resolve",
  asyncHandler(async (req, res) => {
    const embedUrl = req.query.url;
    const parentUrl = req.query.parentUrl || null;
    if (!embedUrl) {
      throw new ApiError(400, "Se requiere el parametro 'url' del embed");
    }

    const directUrl = await withTimeout(resolveEmbedUrl(embedUrl, parentUrl), 18000, null);
    if (!directUrl) throw new ApiError(502, "El servidor no entregó un enlace reproducible. Prueba otra opción.");
    res.status(200).json({
      success: true,
      data: {
        embedUrl,
        directUrl,
      },
      source: "pelisplus",
    });
  })
);

/**
 * Iniciar la descarga de una película o capítulo de serie
 * POST /download
 * Body: { url: "https://www.pelisplushd.la/pelicula/xxx", variant: "Latino", preferredServer: "streamwish" }
 */
router.post(
  "/download",
  asyncHandler(async (req, res) => {
    const baseUrl = `${req.protocol}://${req.get("host")}`;
    const data = downloadService.createDownload(req.body || {}, baseUrl);

    res.status(200).json({
      success: true,
      data,
      source: "pelisplus",
    });
  })
);

/**
 * Obtener estado de una descarga específica
 * GET /download/:id
 */
router.get(
  "/download/:id",
  asyncHandler(async (req, res) => {
    const data = downloadService.getDownload(req.params.id);

    res.status(200).json({
      success: true,
      data,
      source: "pelisplus",
    });
  })
);

/**
 * Iniciar descargas en lote (batch) para múltiples capítulos de una serie
 * POST /batch
 * Body: { mediaUrl: "https://www.pelisplushd.la/serie/xxx", season: 1, episodes: [1, 2, 3], variant: "Latino" }
 */
router.post(
  "/batch",
  asyncHandler(async (req, res) => {
    const baseUrl = `${req.protocol}://${req.get("host")}`;
    const data = downloadService.createBatch(req.body || {}, baseUrl);

    res.status(200).json({
      success: true,
      data,
      source: "pelisplus",
    });
  })
);

/**
 * Obtener estado de una descarga en lote específica
 * GET /batch/:id
 */
router.get(
  "/batch/:id",
  asyncHandler(async (req, res) => {
    const data = downloadService.getBatch(req.params.id);

    res.status(200).json({
      success: true,
      data,
      source: "pelisplus",
    });
  })
);

/**
 * Entrega únicamente el manifiesto de texto #EXTM3U (~3 KB) para streams HLS sin extensión `.m3u8`
 * previamente verificados por `/preflight`. Los segmentos de video se descargan directo del CDN.
 * GET /hls-manifest/:token/master.m3u8
 */
router.get(
  "/hls-manifest/:token/master.m3u8",
  asyncHandler(async (req, res) => {
    const token = String(req.params.token || "").trim();
    const entry = hlsManifestStore.get(token);
    if (!entry || Date.now() - entry.createdAt > HLS_MANIFEST_TTL_MS) {
      hlsManifestStore.delete(token);
      throw new ApiError(404, "Manifiesto HLS expirado o inválido");
    }
    const upstream = await axios.get(entry.upstreamUrl, {
      timeout: 6000,
      responseType: "text",
      validateStatus: () => true,
      headers: entry.headers || {},
    });
    const text = String(upstream.data || "").replace(/^\uFEFF/, "").trim();
    if (upstream.status < 200 || upstream.status >= 300 || !text.startsWith("#EXTM3U")) {
      throw new ApiError(502, "El servidor de origen no entregó un manifiesto HLS válido");
    }
    const base = upstream.request?.res?.responseUrl || entry.upstreamUrl;
    const rewritten = rewritePlaylistRelativeUrls(text, base);
    res.setHeader("Content-Type", "application/vnd.apple.mpegurl; charset=utf-8");
    res.setHeader("Cache-Control", "no-store");
    res.status(200).send(rewritten);
  })
);

/**
 * Subtítulos universales (OpenSubtitles v3 + traducción automática en vivo a español).
 * GET /subtitles?title=...&type=movie&year=2022&season=1&episode=1
 */
router.get(
  "/subtitles",
  asyncHandler(async (req, res) => {
    const publicBaseUrl = buildPublicBaseUrl(req);
    const tracks = await subtitlesService.findUniversalSubtitles({
      title: req.query.title,
      originalTitle: req.query.originalTitle,
      year: req.query.year,
      type: req.query.type || "movie",
      season: req.query.season,
      episode: req.query.episode,
      imdbId: req.query.imdbId,
      publicBaseUrl,
    });
    res.status(200).json({ success: true, data: { subtitles: tracks } });
  })
);

/**
 * Entrega subtítulo WebVTT limpio (convertido desde SRT y traducido en vivo si `?translateTo=es`).
 * GET /subtitles/vtt/:token.vtt?translateTo=es
 */
router.get(
  "/subtitles/vtt/:token.vtt",
  asyncHandler(async (req, res) => {
    const token = String(req.params.token || "").replace(/\.vtt$/i, "").trim();
    const translateTo = String(req.query.translateTo || "").trim();
    const vtt = await subtitlesService.renderWebVttForToken(token, { translateTo });
    if (!vtt) throw new ApiError(404, "Subtítulo no disponible o expirado");
    res.setHeader("Content-Type", "text/vtt; charset=utf-8");
    res.setHeader("Cache-Control", "public, max-age=3600");
    res.status(200).send(vtt);
  })
);

/**
 * Catálogo exclusivo 4K UHD verificado (solo títulos cuya fuente/manifiesto ofrece >= 2160p real).
 * Nunca devuelve contenido 1080p o inferior disfrazado de 4K.
 * Si el cliente envía `X-Real-Debrid-Token`, incluye también los estrenos modernos 2160p de Real-Debrid.
 * GET /uhd-4k?q=...
 */
router.get(
  "/uhd-4k",
  asyncHandler(async (req, res) => {
    const rdToken = realDebridService.sanitizeToken(req.headers?.["x-real-debrid-token"]);
    const query = String(req.query.q || req.query.s || "").trim().toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "");

    const freeItems = uhd4kService.getCatalog();
    const rdItems = rdToken ? await withTimeout(realDebridService.getModern4kCatalog(36), 5500, []) : [];

    let items = [...rdItems, ...freeItems];
    if (query) {
      items = items.filter((item) => {
        const hay = `${item.title || ""} ${item.originalTitle || ""} ${(item.genres || []).map((g) => g.name || g).join(" ")}`
          .toLowerCase()
          .normalize("NFD")
          .replace(/[\u0300-\u036f]/g, "");
        return hay.includes(query);
      });
    }

    res.status(200).json({
      success: true,
      data: {
        items,
        page: 1,
        hasNextPage: false,
        verifiedMinHeightPx: 2160,
        realDebridEnabled: Boolean(rdToken),
      },
      source: rdItems.length > 0 ? "uhd-4k+rd" : "uhd-4k",
    });
  })
);

function qualityRank(q) {
  const s = String(q || "").toLowerCase();
  if (s.includes("2160") || s.includes("4k") || s.includes("uhd")) return 5;
  if (s.includes("1440") || s.includes("2k")) return 4;
  if (s.includes("1080") || s.includes("fhd")) return 3;
  if (s.includes("720") || s.includes("hd")) return 2;
  if (s.includes("480") || s.includes("sd")) return 1;
  return 0; // la calidad desconocida no se presenta como HD
}

function reliabilityRank(srv) {
  const candidateUrl = String(srv?.directUrl || srv?.embedUrl || srv?.url || "");
  let host = "";
  let pathname = "";
  try {
    const parsed = new URL(candidateUrl);
    host = parsed.hostname.replace(/^www\./, "").toLowerCase();
    pathname = parsed.pathname.toLowerCase();
  } catch {}
  if (host) {
    if (/(?:^|\.)nupload\.(?:my|me|to|co|cc|tv)$/i.test(host)) return 5;
    if (/(?:^|\.)jkanime\.(?:net|org)$/i.test(host) && pathname.includes("/jkplayer/")) return 5;
    if (/(streamwish|asnwish|cdnwish|hgcloud|hglink|hgplay|hglamioz|vidhide|filelions|earnvids|streamtape|goodstream)/i.test(host)) return 5;
    if (/(?:^|\.)jkplayers\.com$/i.test(host)) return 4;
    if (/(mixdrop|dropload|vimeos|ok\.ru|okru|fembed|filemoon|bysekoze|streamhide)/i.test(host)) return 4;
    if (/mp4upload/i.test(host)) return 3;
    if (/(voe\.sx|voesx|dood|dstream|ds2play|netu|hqq|waaw|mediafire|playmogo)/i.test(host)) return 1;
    return 2;
  }
  const raw = `${srv?.name || ""} ${srv?.server || ""} ${candidateUrl}`.toLowerCase();
  if (/(nupload|streamwish|asnwish|cdnwish|hgcloud|vidhide|filelions|earnvids|streamtape)/i.test(raw)) return 5;
  if (/(mixdrop|dropload|filemoon|ok\.ru)/i.test(raw)) return 4;
  if (/mp4upload/i.test(raw)) return 3;
  if (/(voe|dood|netu|hqq|waaw|mediafire)/i.test(raw)) return 1;
  return 2;
}

function sortServersForPreflight(list) {
  return uniqueServerCandidates(
    [...(list || [])].sort(
      (a, b) => (qualityRank(b.quality) - qualityRank(a.quality)) || (reliabilityRank(b) - reliabilityRank(a))
    )
  );
}

router.sortServersForPreflight = sortServersForPreflight;
module.exports = router;
