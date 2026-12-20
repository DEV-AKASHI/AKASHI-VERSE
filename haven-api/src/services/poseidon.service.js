const cheerio = require("cheerio");
const { fetchHtml, fetchHtmlWithHeaders } = require("../utils/http");
const { ApiError } = require("../utils/api-error");
const { toGenreSlug } = require("../utils/cache");

const BASE_URL = "https://www.poseidonhd2.co";
const PLAYER_URL = "https://player.poseidonhd2.co";

function extractNextData(html) {
  const match = html.match(/<script id="__NEXT_DATA__"[^>]*>([\s\S]*?)<\/script>/);
  if (!match) return null;
  try {
    return JSON.parse(match[1]);
  } catch {
    return null;
  }
}

function normalizeUrlSlug(url) {
  if (!url) return "";
  if (url.startsWith("http")) return url;
  return url.startsWith("/") ? url : `/${url}`;
}

function extractTmdbId(path) {
  const raw = String(path || "").trim();
  if (!raw) return "";
  if (/^\d+$/.test(raw)) return raw;
  const pathMatch = raw.match(/^\/?(?:pelicula|serie|movies|series)\/(\d+)\b/i);
  if (pathMatch) return pathMatch[1];
  const prefixMatch = raw.match(/^poseidon-(\d+)$/i);
  if (prefixMatch) return prefixMatch[1];
  return "";
}

async function fetchPoseidonPage(path) {
  const url = `${BASE_URL}${normalizeUrlSlug(path)}`;
  const html = await fetchHtml(url);
  const data = extractNextData(html);
  if (!data) {
    throw new ApiError(404, `No se pudo cargar la pagina: ${url}`);
  }
  return data;
}

async function resolvePlayerUrl(playerPhpUrl) {
  try {
    const html = await fetchHtml(playerPhpUrl);
    const match = html.match(/var url = '([^']+)'/);
    if (match && match[1]) {
      return match[1];
    }
    return null;
  } catch {
    return null;
  }
}

function detectSlugType(slug) {
  if (!slug) return null;
  if (/^series\//.test(slug)) return "series";
  if (/^movies\//.test(slug) || /^movies\./.test(slug)) return "movie";
  return null;
}

function mapSearchResult(item, fallbackType) {
  const titles = item.titles || {};
  const name = titles.name || item.title || "";
  const slug = item.url?.slug || "";
  const images = item.images || {};
  const poster = images.poster || "";
  const backdrop = images.backdrop || "";
  const overview = item.overview || "";
  const rating = item.rate?.average || null;
  const year = item.releaseDate ? new Date(item.releaseDate).getFullYear() : null;
  const tmdbId = item.TMDbId || null;
  const genres = (item.genres || []).map(g => g.name).join(", ");

  const type = detectSlugType(slug) || fallbackType || "movie";

  let detailUrl = "";
  let fullSlug = "";
  if (type === "series" && slug) {
    const cleanSlug = slug.replace(/^series\/[^/]+\//, "");
    detailUrl = `/serie/${tmdbId || ""}/${cleanSlug}`;
    fullSlug = `serie/${tmdbId || ""}/${cleanSlug}`;
  } else if (slug) {
    const cleanSlug = slug.replace(/^movies\/[^/]+\//, "");
    detailUrl = `/pelicula/${tmdbId || ""}/${cleanSlug}`;
    fullSlug = `pelicula/${tmdbId || ""}/${cleanSlug}`;
  }

  return {
    id: `poseidon-${tmdbId || slug}`,
    title: name,
    poster,
    backdrop,
    overview,
    rating,
    year,
    genres,
    type,
    url: detailUrl,
    slug: fullSlug || String(tmdbId || slug),
    tmdbId,
    provider: "poseidon",
  };
}

function mapServers(videos, downloads) {
  const servers = [];
  const langMap = {
    latino: "Español Latino",
    spanish: "Español",
    english: "Inglés",
    sub: "Subtitulado",
    subtitulado: "Subtitulado",
  };

  for (const [langKey, serversList] of Object.entries(videos || {})) {
    if (!Array.isArray(serversList) || serversList.length === 0) continue;
    const language = langMap[langKey] || langKey;

    for (const server of serversList) {
      servers.push({
        name: server.cyberlocker || "unknown",
        language,
        quality: server.quality || "HD",
        url: server.result || "",
        embedUrl: server.result || "",
        _playerUrl: server.result || "",
      });
    }
  }

  return servers;
}

async function resolveAllPlayerUrls(servers) {
  const resolvePromises = servers.map(async (server) => {
    if (server._playerUrl && server._playerUrl.includes("player.php")) {
      try {
        const embedUrl = await resolvePlayerUrl(server._playerUrl);
        if (embedUrl) {
          server.embedUrl = embedUrl;
          server.url = embedUrl;
        }
      } catch {
        // Keep original URL if resolution fails
      }
    }
    delete server._playerUrl;
  });
  await Promise.all(resolvePromises);
  return servers;
}

async function searchContent(query) {
  if (!query) throw new ApiError(400, "El parametro 'query' es requerido");

  const data = await fetchPoseidonPage(`/search?q=${encodeURIComponent(query)}`);
  const pageProps = data?.props?.pageProps || {};

  const allItems = [
    ...(pageProps.movies || []).map(item => mapSearchResult(item, "movie")),
    ...(pageProps.series || []).map(item => mapSearchResult(item, "series")),
  ];
  const allResults = allItems;

  if (allResults.length === 0) {
    throw new ApiError(404, `No se encontraron resultados para: ${query}`);
  }

  return allResults;
}

async function getContentInfo(path, type) {
  if (!path) throw new ApiError(400, "Se requiere una ruta o ID de contenido");

  let data;

  // Si el path es solo un número, buscar por ese TMDbId
  const pureNumber = extractTmdbId(path);
  const isNumericOnly = /^\d+$/.test(path.trim());

  if (isNumericOnly && pureNumber) {
    const prefix = type === "series" ? "serie" : "pelicula";
    // Buscar en PoseidonHD por el TMDbId y usar el primer resultado
    try {
      const searchUrl = `${BASE_URL}/search?q=${pureNumber}`;
      const searchHtml = await fetchHtml(searchUrl);
      const searchData = extractNextData(searchHtml);
      const list = type === "series"
        ? (searchData?.props?.pageProps?.series || searchData?.props?.pageProps?.movies || [])
        : (searchData?.props?.pageProps?.movies || []);
      const match = list.find(m => String(m.TMDbId) === pureNumber);
      if (match?.url?.slug) {
        const clean = match.url.slug.replace(/^(?:movies|series)\/[^/]+\//, "");
        const slugPath = `/${prefix}/${pureNumber}/${clean}`;
        data = await fetchPoseidonPage(slugPath);
      } else {
        data = await fetchPoseidonPage(`/${prefix}/${pureNumber}/`);
      }
    } catch {
      throw new ApiError(404, `No se encontro contenido con TMDbId ${pureNumber} en PoseidonHD`);
    }
  } else {
    try {
      data = await fetchPoseidonPage(path);
    } catch {
      if (pureNumber) {
        const prefix = type === "series" ? "serie" : "pelicula";
        data = await fetchPoseidonPage(`/${prefix}/${pureNumber}/`);
      } else {
        throw new ApiError(404, `No se pudo obtener info para: ${path}`);
      }
    }
  }

  const pageProps = data?.props?.pageProps || {};
  const isMovie = type === "movie" || /^\/?pelicula\//.test(path);

  let contentData;
  if (isMovie) {
    contentData = pageProps.thisMovie || {};
  } else {
    contentData = pageProps.thisSerie || {};
  }

  if (!contentData || Object.keys(contentData).length === 0) {
    throw new ApiError(404, `Contenido no encontrado en PoseidonHD`);
  }

  const titles = contentData.titles || {};
  const name = titles.name || contentData.title || "";
  const slug = contentData.url?.slug || path;
  const images = contentData.images || {};
  const poster = images.poster || "";
  const backdrop = images.backdrop || "";
  const overview = contentData.overview || "";
  const rating = contentData.rate?.average || null;
  const year = contentData.releaseDate ? new Date(contentData.releaseDate).getFullYear() : null;
  const tmdbId = contentData.TMDbId || null;
  const genres = (contentData.genres || [])
    .map(g => {
      if (typeof g === "string") return { name: g.trim(), slug: toGenreSlug(g) };
      const genreName = String(g?.name || "").trim();
      return { name: genreName, slug: g?.slug || toGenreSlug(genreName) };
    })
    .filter(g => g.name);
  const runtime = contentData.runtime || null;
  const cleanLeaf = String(slug || "")
    .replace(/^\/?(?:movies|series|pelicula|serie)\/[^/]+\//, "")
    .replace(/^\/+|\/+$/g, "");
  const canonicalSlug = tmdbId && cleanLeaf
    ? `${isMovie ? "pelicula" : "serie"}/${tmdbId}/${cleanLeaf}`
    : (tmdbId ? String(tmdbId) : String(path).replace(/^\//, ""));

  const result = {
    id: `poseidon-${tmdbId || slug}`,
    title: name,
    poster,
    backdrop,
    synopsis: overview,
    overview,
    rating,
    year,
    genres,
    runtime,
    durationMinutes: runtime,
    type: isMovie ? "movie" : "series",
    slug: canonicalSlug,
    tmdbId,
    provider: "poseidon",
  };

  if (isMovie) {
    const videos = contentData.videos || {};
    const downloads = contentData.downloads || [];
    result.servers = await resolveAllPlayerUrls(mapServers(videos, downloads));
    result.variants = Object.keys(videos).map(lang => {
      const langMap = {
        latino: "Español Latino",
        spanish: "Español",
        english: "Inglés",
        sub: "Subtitulado",
      };
      return langMap[lang] || lang;
    });
  } else {
    const seasons = (contentData.seasons || [])
      .filter(s => s.number > 0 && s.episodes && s.episodes.length > 0)
      .map(s => ({
        number: s.number,
        episodeCount: s.episodes.length,
        episodes: s.episodes.map(ep => ({
          number: ep.number,
          title: ep.title || `Episodio ${ep.number}`,
          url: ep.url?.slug || "",
          tmdbId: ep.TMDbId || null,
          image: ep.image || "",
          releaseDate: ep.releaseDate || null,
        })),
      }));
    result.seasons = seasons;
  }

  return result;
}

async function getEpisodeServers(slug, season, episode) {
  if (!slug) throw new ApiError(400, "Se requiere el slug/ID de la serie");

  const tmdbId = extractTmdbId(slug);
  if (!tmdbId) {
    throw new ApiError(400, "Se requiere el TMDbId de la serie para PoseidonHD");
  }

  let pagePath = `/serie/${tmdbId}/_/temporada/${season}/episodio/${episode}`;

  let data;
  try {
    data = await fetchPoseidonPage(pagePath);
  } catch {
    const altPath = `/serie/${tmdbId}/_/seasons/${season}/episodes/${episode}`;
    try {
      data = await fetchPoseidonPage(altPath);
    } catch {
      throw new ApiError(404, `No se encontro el episodio ${season}x${episode} en PoseidonHD`);
    }
  }

  const pageProps = data?.props?.pageProps || {};
  const episodeData = pageProps.episode || {};

  if (!episodeData || Object.keys(episodeData).length === 0) {
    throw new ApiError(404, `No se encontraron servidores para el episodio ${season}x${episode}`);
  }

  const videos = episodeData.videos || {};
  const downloads = episodeData.downloads || [];
  const servers = await resolveAllPlayerUrls(mapServers(videos, downloads));

  return {
    title: episodeData.title || `Episodio ${season}x${episode}`,
    season,
    episode,
    servers,
    variants: Object.keys(videos).map(lang => {
      const langMap = {
        latino: "Español Latino",
        spanish: "Español",
        english: "Inglés",
        sub: "Subtitulado",
      };
      return langMap[lang] || lang;
    }),
  };
}

async function getEpisodeServersByTitle(title, season, episode) {
  if (!title) return null;

  try {
    const results = await searchContent(title);
    if (!results || results.length === 0) return null;

    const seriesResult = results.find(r => r.type === "series") || results[0];
    if (!seriesResult?.slug) return null;

    return await getEpisodeServers(seriesResult.slug, season, episode);
  } catch {
    return null;
  }
}

async function getMovieServers(slug) {
  if (!slug) throw new ApiError(400, "Se requiere el slug/ID de la pelicula");

  const tmdbId = extractTmdbId(slug);
  if (!tmdbId) {
    throw new ApiError(400, "Se requiere el TMDbId de la pelicula para PoseidonHD");
  }

  let pagePath = `/pelicula/${tmdbId}/_`;

  let data;
  try {
    data = await fetchPoseidonPage(pagePath);
  } catch {
    throw new ApiError(404, `No se encontro la pelicula en PoseidonHD`);
  }

  const pageProps = data?.props?.pageProps || {};
  const movieData = pageProps.thisMovie || {};

  if (!movieData || Object.keys(movieData).length === 0) {
    throw new ApiError(404, `No se encontraron servidores para la pelicula`);
  }

  const videos = movieData.videos || {};
  const downloads = movieData.downloads || [];
  const servers = await resolveAllPlayerUrls(mapServers(videos, downloads));

  return {
    title: movieData.titles?.name || "Pelicula",
    servers,
    variants: Object.keys(videos).map(lang => {
      const langMap = {
        latino: "Español Latino",
        spanish: "Español",
        english: "Inglés",
        sub: "Subtitulado",
      };
      return langMap[lang] || lang;
    }),
  };
}

function parseCatalogFromNextData(data, type = "movie", page = 1, year = "", sort = "") {
  const pageProps = data?.props?.pageProps || {};
  const normalizedType = type === "serie" ? "series" : type === "pelicula" ? "movie" : type;
  const rawList = Array.isArray(pageProps.movies)
    ? pageProps.movies
    : Array.isArray(pageProps.series)
      ? pageProps.series
      : [];

  let items = rawList
    .map(item => mapSearchResult(item, normalizedType === "all" ? "movie" : normalizedType))
    .filter(item => item.title && item.slug);

  if (normalizedType && normalizedType !== "all") {
    const byType = items.filter(item => item.type === normalizedType);
    if (byType.length > 0) items = byType;
  }

  const cleanYear = String(year || "").trim();
  if (cleanYear) {
    const targetYear = Number(cleanYear);
    const byYear = items.filter(item => item.year === targetYear);
    if (byYear.length > 0) items = byYear;
  }

  const cleanSort = String(sort || "").trim().toLowerCase();
  if (cleanSort === "rating") {
    items.sort((a, b) => (parseFloat(b.rating) || 0) - (parseFloat(a.rating) || 0));
  } else if (cleanSort === "recent") {
    items.sort((a, b) => (Number(b.year) || 0) - (Number(a.year) || 0));
  }

  const totalPages = Number(pageProps.pages || 0);
  const currentPage = Math.max(1, Number(page) || 1);
  const hasNextPage = totalPages > 0 ? currentPage < totalPages : items.length >= 20;

  return {
    items,
    page: currentPage,
    hasNextPage,
  };
}

async function getCatalog(type = "movie", genre = "", page = 1, year = "", sort = "") {
  const normalizedType = type === "serie" ? "series" : type === "pelicula" ? "movie" : type;
  const currentPage = Math.max(1, Number(page) || 1);
  const cleanGenre = toGenreSlug(genre);
  const cleanSort = String(sort || "").trim().toLowerCase();

  if (normalizedType === "all" && !cleanGenre) {
    const [moviesRes, seriesRes] = await Promise.all([
      getRecentReleases("movie", currentPage).catch(() => ({ items: [], hasNextPage: false })),
      getRecentReleases("series", currentPage).catch(() => ({ items: [], hasNextPage: false })),
    ]);
    const merged = [];
    const maxLen = Math.max(moviesRes.items.length, seriesRes.items.length);
    for (let i = 0; i < maxLen; i++) {
      if (moviesRes.items[i]) merged.push(moviesRes.items[i]);
      if (seriesRes.items[i]) merged.push(seriesRes.items[i]);
    }
    return {
      items: merged,
      page: currentPage,
      hasNextPage: Boolean(moviesRes.hasNextPage || seriesRes.hasNextPage),
    };
  }

  let path;
  if (cleanGenre) {
    path = `/genero/${encodeURIComponent(cleanGenre)}?page=${currentPage}`;
  } else if (normalizedType === "series") {
    path = cleanSort === "recent"
      ? `/series/estrenos?page=${currentPage}`
      : `/series?page=${currentPage}`;
  } else {
    path = cleanSort === "recent"
      ? `/peliculas/estrenos?page=${currentPage}`
      : `/peliculas?page=${currentPage}`;
  }

  const data = await fetchPoseidonPage(path);
  return parseCatalogFromNextData(data, normalizedType, currentPage, year, sort);
}

async function getRecentReleases(type = "movie", page = 1) {
  const normalizedType = type === "serie" ? "series" : type === "pelicula" ? "movie" : type;
  const currentPage = Math.max(1, Number(page) || 1);

  if (normalizedType === "all") {
    return getCatalog("all", "", currentPage, "", "recent");
  }

  const path = normalizedType === "series"
    ? `/series/estrenos?page=${currentPage}`
    : `/peliculas/estrenos?page=${currentPage}`;

  const data = await fetchPoseidonPage(path);
  return parseCatalogFromNextData(data, normalizedType, currentPage, "", "recent");
}

function parseLatestEpisodesFromNextData(data) {
  const episodes = data?.props?.pageProps?.episodes;
  if (!Array.isArray(episodes)) return [];

  const items = [];
  const seen = new Set();
  for (const ep of episodes) {
    const rawSlug = String(ep?.url?.slug || "").trim();
    const match = rawSlug.match(/^series\/(\d+)\/([^/]+)\/seasons\/(\d+)\/episodes\/(\d+)$/);
    if (!match) continue;
    const tmdbId = match[1];
    const showSlug = match[2];
    const seasonNumber = Number(match[3]);
    const episodeNumber = Number(match[4]);
    if (seasonNumber <= 0 || episodeNumber <= 0) continue;

    const rawTitle = String(ep.title || "").replace(/\s+/g, " ").trim();
    const title = rawTitle.replace(/\s+\d+\s*x\s*\d+\s*$/i, "").trim();
    if (!title) continue;

    const slug = `serie/${tmdbId}/${showSlug}`;
    const dedupeKey = `${slug}:${seasonNumber}x${episodeNumber}`;
    if (seen.has(dedupeKey)) continue;
    seen.add(dedupeKey);

    items.push({
      slug,
      title,
      type: "series",
      provider: "poseidon",
      seasonNumber,
      episodeNumber,
      episodeUrl: `${BASE_URL}/serie/${tmdbId}/${showSlug}/temporada/${seasonNumber}/episodio/${episodeNumber}`,
      poster: ep.image || null,
      year: ep.releaseDate ? new Date(ep.releaseDate).getFullYear() : null,
    });
  }
  return items;
}

async function getLatestEpisodes() {
  const data = await fetchPoseidonPage("/episodios");
  return { items: parseLatestEpisodesFromNextData(data) };
}

module.exports = {
  extractTmdbId,
  parseCatalogFromNextData,
  parseLatestEpisodesFromNextData,
  getCatalog,
  getRecentReleases,
  getLatestEpisodes,
  searchContent,
  getContentInfo,
  getEpisodeServers,
  getEpisodeServersByTitle,
  getMovieServers,
  resolvePlayerUrl,
};
