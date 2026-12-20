const crypto = require("node:crypto");
const axios = require("axios");

const UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
const SESSION_TTL_MS = 20 * 60 * 1000;
const CHANNELS_TTL_MS = 15 * 60 * 1000;
const VOD_TTL_MS = 30 * 60 * 1000;

let cachedSession = null;
let sessionPromise = null;
let cachedChannels = null;
let cachedChannelsAt = 0;
let cachedVod = null;
let cachedVodAt = 0;
const seasonsCache = new Map();

function normalizeText(value) {
  return String(value || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^\p{L}\p{N}\s]/gu, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function mapPlutoCategory(rawCategory, name = "") {
  const text = normalizeText(`${rawCategory || ""} ${name || ""}`);
  if (/anime|naruto|one piece|dragon ball|boruto|yu gi oh|detective conan|lupin|saint seiya|inuyasha/.test(text)) return "Anime";
  if (/deport|sport|lucha|box|futbol|soccer|mma|bellator|gol|wrestling/.test(text)) return "Deportes";
  if (/notic|news|euronews|telefe noticias|cnn|bloomberg/.test(text)) return "Noticias";
  if (/infantil|kids|nick|bob esponja|rugrats|dora|junior|toon|dibuj/.test(text)) return "Infantil";
  if (/cine|pelicul|movie|terror|accion|comedia|drama|suspenso|sci fi|ciencia ficcion|romance|western|thriller|estelar/.test(text)) return "Películas";
  if (/serie|novela|telenovela|sitcom|south park|csi|ncis|star trek|doctor who/.test(text)) return "Series";
  if (/documental|historia|naturaleza|ciencia|misterio|crimen|investigacion/.test(text)) return "Documentales";
  if (/music|mtv|concierto|vevo/.test(text)) return "Música";
  return "Entretenimiento";
}

function pickPlutoImage(item, preferredTypes = ["poster", "featuredImage", "cover", "thumbnail"]) {
  const covers = Array.isArray(item?.covers) ? item.covers : [];
  for (const kind of preferredTypes) {
    const match = covers.find((c) => String(c?.aspectRatio || "").includes(kind) || String(c?.key || "").toLowerCase().includes(kind.toLowerCase()));
    if (match?.url) return match.url;
  }
  const byRatio = covers.find((c) => c?.aspectRatio === "347:500" || c?.aspectRatio === "2:3");
  if (byRatio?.url) return byRatio.url;
  return covers[0]?.url || item?.poster?.path || item?.featuredImage?.path || item?.thumbnail?.path || "";
}

function pickPlutoBackdrop(item) {
  const covers = Array.isArray(item?.covers) ? item.covers : [];
  const wide = covers.find((c) => c?.aspectRatio === "16:9" || String(c?.key || "").toLowerCase().includes("featured"));
  return wide?.url || item?.featuredImage?.path || pickPlutoImage(item);
}

function parsePlutoYear(item) {
  const candidates = [item?.year, item?.releaseDate, item?.originalReleaseDate];
  for (const c of candidates) {
    const m = String(c || "").match(/\b(19\d{2}|20\d{2})\b/);
    if (m) return Number(m[1]);
  }
  return null;
}

async function getSession(force = false) {
  if (!force && cachedSession && Date.now() - cachedSession.fetchedAt < SESSION_TTL_MS) {
    return cachedSession;
  }
  if (sessionPromise) return sessionPromise;
  sessionPromise = (async () => {
    const clientID = crypto.randomUUID();
    const { data } = await axios.get("https://boot.pluto.tv/v4/start", {
      params: {
        appName: "web",
        appVersion: "8.0.0",
        deviceType: "web",
        deviceMake: "chrome",
        deviceModel: "web",
        deviceVersion: "126.0.0",
        clientID,
        clientModelNumber: "0",
        serverSideAds: "true",
      },
      headers: { "User-Agent": UA, Accept: "application/json" },
      timeout: 8000,
    });
    const jwt = String(data?.sessionToken || "").trim();
    if (!jwt) throw new Error("Pluto TV no devolvió sessionToken");
    const stitcher = String(data?.servers?.stitcher || "https://cfd-v4-service-channel-stitcher-use1-1.prd.pluto.tv").replace(/\/+$/, "");
    const stitcherParams = String(data?.stitcherParams || "");
    cachedSession = { jwt, stitcher, stitcherParams, fetchedAt: Date.now() };
    return cachedSession;
  })().finally(() => {
    sessionPromise = null;
  });
  return sessionPromise;
}

function buildLiveHlsUrl(session, channelId) {
  const params = session.stitcherParams ? `${session.stitcherParams}&` : "";
  return `${session.stitcher}/v2/stitch/hls/channel/${encodeURIComponent(channelId)}/master.m3u8?${params}jwt=${encodeURIComponent(session.jwt)}&masterJWTPassthrough=true`;
}

function buildVodHlsUrl(session, episodeOrMovieId) {
  const params = session.stitcherParams ? `${session.stitcherParams}&` : "";
  return `${session.stitcher}/v2/stitch/hls/episode/${encodeURIComponent(episodeOrMovieId)}/master.m3u8?${params}jwt=${encodeURIComponent(session.jwt)}&masterJWTPassthrough=true`;
}

async function resolveLiveChannelUrl(channelId) {
  const cleanId = String(channelId || "").trim();
  if (!/^[a-f0-9]{16,40}$/i.test(cleanId)) return null;
  const session = await getSession();
  return buildLiveHlsUrl(session, cleanId);
}

async function getLiveChannels(publicBaseUrl = "") {
  if (cachedChannels && Date.now() - cachedChannelsAt < CHANNELS_TTL_MS) {
    return attachLiveUrls(cachedChannels, publicBaseUrl);
  }
  try {
    const session = await getSession();
    const { data } = await axios.get("https://service-channels.clusters.pluto.tv/v2/guide/channels", {
      params: { channelIds: "", offset: 0, limit: 500, sort: "number:asc" },
      headers: { Authorization: `Bearer ${session.jwt}`, "User-Agent": UA, Accept: "application/json" },
      timeout: 9000,
    });
    const list = Array.isArray(data?.data) ? data.data : Array.isArray(data) ? data : [];
    const normalized = [];
    const seen = new Set();
    for (const ch of list) {
      const id = String(ch?.id || ch?._id || "").trim();
      const name = String(ch?.name || "").trim();
      if (!id || !name || seen.has(id)) continue;
      seen.add(id);
      const images = Array.isArray(ch?.images) ? ch.images : [];
      const logo = images.find((img) => img?.type === "colorLogoPNG")?.url
        || images.find((img) => img?.type === "logo")?.url
        || `https://images.pluto.tv/channels/${id}/colorLogoPNG.png`;
      normalized.push({
        id: `pluto-live-${id}`,
        plutoId: id,
        name,
        category: mapPlutoCategory(ch?.category, name),
        type: "m3u8",
        logo,
        source: "Pluto TV",
      });
    }
    if (normalized.length > 0) {
      cachedChannels = normalized;
      cachedChannelsAt = Date.now();
    }
    return attachLiveUrls(normalized, publicBaseUrl, session);
  } catch (err) {
    console.warn("[PlutoTV] Error obteniendo canales en vivo:", err.message);
    return cachedChannels ? attachLiveUrls(cachedChannels, publicBaseUrl) : [];
  }
}

async function attachLiveUrls(list, publicBaseUrl = "", existingSession = null) {
  const cleanBase = String(publicBaseUrl || "").replace(/\/+$/, "");
  const session = cleanBase ? null : (existingSession || await getSession().catch(() => null));
  return list
    .map((ch) => {
      const url = cleanBase
        ? `${cleanBase}/api/v1/tv/pluto/${ch.plutoId}/master.m3u8`
        : (session ? buildLiveHlsUrl(session, ch.plutoId) : "");
      if (!url) return null;
      return {
        id: ch.id,
        name: ch.name,
        category: ch.category,
        type: "m3u8",
        url,
        logo: ch.logo,
        source: "Pluto TV",
      };
    })
    .filter(Boolean);
}

async function loadVodCatalog() {
  if (cachedVod && Date.now() - cachedVodAt < VOD_TTL_MS) {
    return cachedVod;
  }
  const session = await getSession();
  const { data } = await axios.get("https://service-vod.clusters.pluto.tv/v4/vod/categories", {
    params: { includeItems: "true", includeCategoryFields: "iconSvg", offset: 1000, page: 1, sort: "number:asc" },
    headers: { Authorization: `Bearer ${session.jwt}`, "User-Agent": UA, Accept: "application/json" },
    timeout: 12000,
  });
  const categories = Array.isArray(data?.categories) ? data.categories : [];
  const byId = new Map();
  const ordered = [];
  for (const cat of categories) {
    const catName = String(cat?.name || "").trim();
    const items = Array.isArray(cat?.items) ? cat.items : [];
    for (const raw of items) {
      const id = String(raw?._id || raw?.id || "").trim();
      const title = String(raw?.name || "").trim();
      const rawType = String(raw?.type || "").toLowerCase();
      if (!id || !title || (rawType !== "movie" && rawType !== "series")) continue;
      if (byId.has(id)) continue;
      const type = rawType === "series" ? "series" : "movie";
      const entry = {
        id: `pluto/${type}/${id}`,
        slug: `pluto/${type}/${id}`,
        plutoId: id,
        title,
        originalTitle: title,
        type,
        year: parsePlutoYear(raw),
        rating: raw?.rating ? String(raw.rating) : null,
        durationMinutes: raw?.duration ? Math.round(Number(raw.duration) / 60000) : null,
        poster: pickPlutoImage(raw),
        backdrop: pickPlutoBackdrop(raw),
        synopsis: String(raw?.description || raw?.summary || "").trim(),
        genre: String(raw?.genre || catName || "Entretenimiento").trim(),
        categoryName: catName,
        provider: "pluto",
        _norm: normalizeText(title),
      };
      byId.set(id, entry);
      ordered.push(entry);
    }
  }
  cachedVod = { byId, ordered };
  cachedVodAt = Date.now();
  return cachedVod;
}

function toCatalogCard(entry) {
  return {
    id: entry.slug,
    slug: entry.slug,
    title: entry.title,
    originalTitle: entry.originalTitle,
    type: entry.type,
    year: entry.year,
    rating: entry.rating,
    poster: entry.poster,
    backdrop: entry.backdrop,
    synopsis: entry.synopsis,
    provider: "pluto",
    language: "Español Latino",
  };
}

async function getRecentVodItems(limit = 36) {
  try {
    const catalog = await loadVodCatalog();
    const movies = catalog.ordered.filter((e) => e.type === "movie").slice(0, Math.ceil(limit * 0.65));
    const series = catalog.ordered.filter((e) => e.type === "series").slice(0, Math.floor(limit * 0.35));
    return [...movies, ...series].slice(0, limit).map(toCatalogCard);
  } catch (err) {
    console.warn("[PlutoTV] Error cargando VOD reciente:", err.message);
    return [];
  }
}

async function searchContent(query) {
  const clean = normalizeText(query);
  if (!clean) return [];
  try {
    const catalog = await loadVodCatalog();
    const tokens = clean.split(" ").filter((t) => t.length >= 2);
    const localMatches = [];
    for (const item of catalog.ordered) {
      if (item._norm === clean) {
        localMatches.push({ score: 100, item });
      } else if (item._norm.startsWith(clean)) {
        localMatches.push({ score: 85, item });
      } else if (item._norm.includes(clean)) {
        localMatches.push({ score: 70, item });
      } else if (tokens.length > 1 && tokens.every((t) => item._norm.includes(t))) {
        localMatches.push({ score: 55, item });
      }
    }
    localMatches.sort((a, b) => b.score - a.score);
    return localMatches.slice(0, 20).map((m) => toCatalogCard(m.item));
  } catch (err) {
    console.warn("[PlutoTV] Error buscando VOD:", err.message);
    return [];
  }
}

function extractPlutoId(slug) {
  const clean = String(slug || "").replace(/^\/+/, "");
  const m = clean.match(/^pluto\/(?:movie|series|episode)\/([^/?#]+)/i);
  return m ? m[1] : null;
}

async function fetchSeriesSeasons(plutoSeriesId) {
  const cached = seasonsCache.get(plutoSeriesId);
  if (cached && Date.now() - cached.at < VOD_TTL_MS) return cached.seasons;
  const session = await getSession();
  const { data } = await axios.get(`https://service-vod.clusters.pluto.tv/v4/vod/series/${encodeURIComponent(plutoSeriesId)}/seasons`, {
    params: { offset: 100, page: 1 },
    headers: { Authorization: `Bearer ${session.jwt}`, "User-Agent": UA, Accept: "application/json" },
    timeout: 9000,
  });
  const rawSeasons = Array.isArray(data?.seasons) ? data.seasons : [];
  const seasons = rawSeasons.map((s, sIdx) => {
    const seasonNum = Number(s?.number || sIdx + 1);
    const eps = Array.isArray(s?.episodes) ? s.episodes : [];
    return {
      number: seasonNum,
      season: seasonNum,
      episodes: eps.map((ep, eIdx) => {
        const epNum = Number(ep?.number || eIdx + 1);
        const epId = String(ep?._id || ep?.id || "");
        return {
          number: epNum,
          episode: epNum,
          season: seasonNum,
          title: String(ep?.name || `Episodio ${epNum}`).trim(),
          synopsis: String(ep?.description || "").trim(),
          image: pickPlutoBackdrop(ep) || pickPlutoImage(ep),
          duration: ep?.duration ? Math.round(Number(ep.duration) / 60000) : null,
          slug: `pluto/series/${plutoSeriesId}`,
          plutoEpisodeId: epId,
        };
      }),
    };
  });
  seasonsCache.set(plutoSeriesId, { seasons, at: Date.now() });
  return seasons;
}

async function getContentInfo(slug, requestedType) {
  const plutoId = extractPlutoId(slug);
  if (!plutoId) return null;
  const isSeries = String(slug).startsWith("pluto/series/") || String(requestedType || "").toLowerCase() === "series";
  const session = await getSession();
  let entry = null;
  try {
    const catalog = await loadVodCatalog();
    entry = catalog.byId.get(plutoId) || null;
  } catch { /* fallback to direct item lookup */ }

  if (!entry) {
    try {
      const { data } = await axios.get("https://service-vod.clusters.pluto.tv/v4/vod/items", {
        params: { ids: plutoId },
        headers: { Authorization: `Bearer ${session.jwt}`, "User-Agent": UA, Accept: "application/json" },
        timeout: 8000,
      });
      const raw = Array.isArray(data) ? data[0] : data?.items?.[0] || data;
      if (raw?.name) {
        entry = {
          slug: `pluto/${isSeries ? "series" : "movie"}/${plutoId}`,
          plutoId,
          title: String(raw.name).trim(),
          originalTitle: String(raw.name).trim(),
          type: isSeries ? "series" : "movie",
          year: parsePlutoYear(raw),
          rating: raw.rating ? String(raw.rating) : null,
          durationMinutes: raw.duration ? Math.round(Number(raw.duration) / 60000) : null,
          poster: pickPlutoImage(raw),
          backdrop: pickPlutoBackdrop(raw),
          synopsis: String(raw.description || raw.summary || "").trim(),
          genre: String(raw.genre || "Entretenimiento").trim(),
        };
      }
    } catch { /* ignore */ }
  }
  if (!entry) return null;

  if (entry.type === "series") {
    const seasons = await fetchSeriesSeasons(plutoId).catch(() => []);
    return {
      slug: entry.slug,
      title: entry.title,
      originalTitle: entry.originalTitle,
      type: "series",
      year: entry.year,
      rating: entry.rating,
      poster: entry.poster,
      backdrop: entry.backdrop,
      synopsis: entry.synopsis,
      genres: entry.genre ? [{ name: entry.genre, slug: normalizeText(entry.genre).replace(/\s+/g, "-") }] : [],
      seasons,
      provider: "pluto",
    };
  }

  const streamUrl = buildVodHlsUrl(session, plutoId);
  return {
    slug: entry.slug,
    title: entry.title,
    originalTitle: entry.originalTitle,
    type: "movie",
    year: entry.year,
    duration: entry.durationMinutes ? `${entry.durationMinutes} min` : null,
    rating: entry.rating,
    poster: entry.poster,
    backdrop: entry.backdrop,
    synopsis: entry.synopsis,
    genres: entry.genre ? [{ name: entry.genre, slug: normalizeText(entry.genre).replace(/\s+/g, "-") }] : [],
    servers: [
      {
        name: "Pluto TV HD",
        language: "Español Latino",
        quality: "1080p",
        format: "hls",
        directUrl: streamUrl,
        embedUrl: streamUrl,
        playable: true,
        headers: { "User-Agent": UA },
      },
    ],
    provider: "pluto",
  };
}

async function getEpisodeServers(slug, season, episode) {
  const plutoSeriesId = extractPlutoId(slug);
  if (!plutoSeriesId) return null;
  const seasons = await fetchSeriesSeasons(plutoSeriesId);
  const targetSeason = seasons.find((s) => Number(s.number) === Number(season));
  const targetEpisode = targetSeason?.episodes?.find((e) => Number(e.number) === Number(episode));
  if (!targetEpisode?.plutoEpisodeId) return null;
  const session = await getSession();
  const streamUrl = buildVodHlsUrl(session, targetEpisode.plutoEpisodeId);
  return {
    season: Number(season),
    episode: Number(episode),
    title: targetEpisode.title,
    servers: [
      {
        name: "Pluto TV HD",
        language: "Español Latino",
        quality: "1080p",
        format: "hls",
        directUrl: streamUrl,
        embedUrl: streamUrl,
        playable: true,
        headers: { "User-Agent": UA },
      },
    ],
  };
}

module.exports = {
  getSession,
  resolveLiveChannelUrl,
  getLiveChannels,
  getRecentVodItems,
  searchContent,
  getContentInfo,
  getEpisodeServers,
  mapPlutoCategory,
  extractPlutoId,
};
