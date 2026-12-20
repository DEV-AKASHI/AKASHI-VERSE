const cheerio = require("cheerio");
const { fetchHtml } = require("../utils/http");
const { ApiError } = require("../utils/api-error");

const rawSeriesflixUrl = process.env.SERIESFLIX_DOMAIN || "https://seriesflixhd.homes";
const BASE_URL = rawSeriesflixUrl.startsWith("http") ? rawSeriesflixUrl : `https://${rawSeriesflixUrl}`;

function getAbsoluteUrl(path) {
  if (!path) return "";
  if (path.startsWith("http://") || path.startsWith("https://")) {
    return path;
  }
  return `${BASE_URL}${path.startsWith("/") ? "" : "/"}${path}`;
}

function extractSlugFromUrl(url) {
  if (!url) return "";
  const parts = url.split("/").filter(Boolean);
  return parts[parts.length - 1] || "";
}

async function searchContent(query) {
  if (!query) {
    throw new ApiError(400, "El parametro de busqueda 's' o 'q' es requerido");
  }

  const url = `${BASE_URL}/?s=${encodeURIComponent(query)}`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);
  const results = [];

  $("article").each((_, element) => {
    const el = $(element);
    const linkEl = el.find("a").first();
    const href = linkEl.attr("href") || "";
    const title = el.find(".title, h2, h3").first().text().trim() || linkEl.text().trim() || "";
    
    // SeriesFlixHD has posters inside lazy load attributes or src
    const imgEl = el.find("img").first();
    const poster = getAbsoluteUrl(imgEl.attr("src") || imgEl.attr("data-src") || "");

    const slug = extractSlugFromUrl(href);

    if (slug) {
      results.push({
        id: `seriesflix-${slug}`,
        slug,
        title,
        poster,
        rating: null,
        year: null,
        type: href.includes("/serie/") ? "series" : "movie",
        url: getAbsoluteUrl(href),
        provider: "seriesflix",
      });
    }
  });

  return results;
}

async function getContentInfo(slug, type = "series") {
  if (!slug) {
    throw new ApiError(400, "El slug del contenido es requerido");
  }

  // Si el tipo es pelicula, redireccionar a pelisplus o retornar error ya que SeriesFlixHD se enfoca en series
  const path = type === "movie" ? `/pelicula/${slug}/` : `/serie/${slug}/`;
  const url = `${BASE_URL}${path}`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);

  const title = $("h1").text().replace("Serie", "").trim() || "";
  if (!title) {
    throw new ApiError(404, "Contenido no encontrado en SeriesFlixHD");
  }

  const synopsis = $(".description p").text().trim() || $(".description").text().trim() || "";
  
  // Buscar poster
  const poster = getAbsoluteUrl($(".poster img").first().attr("src") || $(".poster img").first().attr("data-src") || "");

  const genres = [];
  $('a[href*="/genero/"]').each((_, el) => {
    const text = $(el).text().trim();
    const href = $(el).attr("href") || "";
    const gSlug = href.split("/genero/").pop().replace(/\//g, "");
    if (text) {
      genres.push({ name: text, slug: gSlug });
    }
  });

  const contentInfo = {
    id: `seriesflix-${slug}`,
    slug,
    title,
    originalTitle: title,
    synopsis,
    poster,
    rating: null,
    year: null,
    genres,
    cast: [],
    directors: [],
    type: "series",
    url,
    provider: "seriesflix",
    seasons: [],
  };

  // Buscar temporadas
  const seasonLinks = [];
  $("a[href*='/temporada/']").each((_, el) => {
    const href = $(el).attr("href") || "";
    const text = $(el).text().trim();
    const match = text.match(/\d+/);
    if (href && match) {
      seasonLinks.push({
        number: Number(match[0]),
        url: href,
        name: text,
      });
    }
  });

  // Ordenar temporadas
  seasonLinks.sort((a, b) => a.number - b.number);

  // Obtener episodios para cada temporada
  for (const s of seasonLinks) {
    try {
      const sHtml = await fetchHtml(s.url);
      const s$ = cheerio.load(sHtml);
      const episodes = [];

      s$('a[href*="/episodio/"]').each((_, epEl) => {
        const epHref = s$(epEl).attr("href") || "";
        const epText = s$(epEl).text().trim();
        
        // Formato href: /episodio/slug-seasonxepisode/
        const match = epHref.match(/(\d+)x(\d+)\/?$/);
        if (match) {
          const epNum = Number(match[2]);
          // Evitar duplicados
          if (!episodes.some(e => e.number === epNum)) {
            episodes.push({
              number: epNum,
              title: epText || `Episodio ${epNum}`,
              url: epHref,
              season: s.number,
            });
          }
        }
      });

      episodes.sort((a, b) => a.number - b.number);

      contentInfo.seasons.push({
        number: s.number,
        name: s.name,
        episodes,
      });
    } catch (err) {
      console.error(`Error loading season ${s.number} of ${slug}:`, err.message);
    }
  }

  return contentInfo;
}

async function getEpisodeServers(serieSlug, seasonNumber, episodeNumber) {
  if (!serieSlug || !seasonNumber || !episodeNumber) {
    throw new ApiError(400, "Los parametros serieSlug, seasonNumber y episodeNumber son requeridos");
  }

  const url = `${BASE_URL}/episodio/${serieSlug}-${seasonNumber}x${episodeNumber}/`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);

  const rawTitle = $("h1").text().trim();
  const title = rawTitle
    .replace(/^(?:seriesflix(?:\s*hd)?\s*[|:\-–—]\s*)+/i, "")
    .replace(/^ver\s+/i, "")
    .replace(/\s+(?:online|gratis|hd|sub\s*espa[ñn]ol|latino|castellano|subtitulado)+$/gi, "")
    .trim() || `Episodio ${episodeNumber}`;
  const servers = [];

  $(".sgty").each((_, el) => {
    const dataUrl = $(el).attr("data-url") || "";
    const text = $(el).text().trim();
    if (dataUrl) {
      try {
        let embedUrl = Buffer.from(dataUrl, "base64").toString("utf-8");
        
        // Si el embed está dentro de un wrapper como nupload.top/iframe/?url=xxx, extraemos la URL real
        if (embedUrl.includes("?url=")) {
          const qs = new URL(embedUrl).searchParams;
          const realUrl = qs.get("url");
          if (realUrl) {
            embedUrl = realUrl;
          }
        }

        let serverKey = "unknown";
        let serverName = text.split("•").pop().trim();

        const lowerUrl = embedUrl.toLowerCase();
        if (lowerUrl.includes("streamwish") || lowerUrl.includes("wish")) serverKey = "streamwish";
        else if (lowerUrl.includes("voe.sx") || lowerUrl.includes("voe")) serverKey = "voesx";
        else if (lowerUrl.includes("streamtape")) serverKey = "streamtape";
        else if (lowerUrl.includes("netu") || lowerUrl.includes("hqq") || lowerUrl.includes("waaw")) serverKey = "netu";
        else if (lowerUrl.includes("vidhide")) serverKey = "vidhide";

        servers.push({
          name: serverName || serverKey,
          server: serverKey,
          language: text.includes("LATINO") ? "Español Latino" : (text.includes("CASTELLANO") ? "Español" : "Subtitulado"),
          embedUrl,
        });
      } catch (e) {
        console.error("Error parsing base64 data-url:", e.message);
      }
    }
  });

  return {
    serieSlug,
    season: Number(seasonNumber),
    episode: Number(episodeNumber),
    title,
    servers,
    url,
  };
}

async function getEpisodeServersByTitle(title, season, episode) {
  if (!title) return null;
  try {
    const results = await searchContent(title);
    if (!results || results.length === 0) return null;
    const series = results.find(r => r.type === "series") || results[0];
    if (!series?.slug) return null;
    return await getEpisodeServers(series.slug, season, episode);
  } catch {
    return null;
  }
}

function parseLatestEpisodes(html) {
  const $ = cheerio.load(html);
  const { normalizeIdentity } = require('./verified-content');
  const ownHosts = new Set(['seriesflixhd.homes', 'seriesflixhd.ws', 'seriesflixhd.digital']);
  try { ownHosts.add(new URL(BASE_URL).hostname); } catch { /* ignore invalid env override */ }
  function ownUrl(value) {
    try {
      const url = new URL(value, BASE_URL);
      return ['http:', 'https:'].includes(url.protocol) && ownHosts.has(url.hostname) ? url : null;
    } catch { return null; }
  }
  const posters = new Map();
  $('article.TPost > a[href]').each((_, node) => {
    const link = $(node);
    const url = ownUrl(link.attr('href'));
    const match = url?.pathname.match(/^\/serie\/([a-z0-9-]+)\/$/);
    if (!match) return;
    const title = normalizeIdentity(link.find('h2.Title').text());
    const image = link.find('.Image img').first();
    const rawPoster = image.attr('data-src') || image.attr('src');
    let poster = null;
    try {
      const candidate = new URL(rawPoster, url.origin);
      if (rawPoster && ['http:', 'https:'].includes(candidate.protocol)) poster = candidate.href;
    } catch { /* No replacement with another show's poster. */ }
    const key = match[1] + ':' + title;
    if (!posters.has(key)) posters.set(key, poster);
    else if (posters.get(key) !== poster) posters.set(key, null);
  });
  const items = [];
  const seen = new Set();
  $('main > section > ul.MovieList.Episodes').each((_, list) => {
    const heading = $(list).prev('.Top').find('.Title').text().replace(/\s+/g, ' ').trim();
    if (normalizeIdentity(heading) !== normalizeIdentity('Últimos Episodios')) return;
    $(list).find('li.TPostMv > article.TPost > a[href]').each((__, node) => {
      const card = $(node);
      const url = ownUrl(card.attr('href'));
      const match = url?.pathname.match(/^\/episodio\/([a-z0-9-]+)-(\d+)x(\d+)\/$/);
      const titleNode = card.find('h2.Title[data-subtitle]').first();
      const label = titleNode.attr('data-subtitle')?.trim().match(/^Episodio\s+(\d+)x(\d+)$/i);
      const title = titleNode.text().replace(/\s+/g, ' ').trim();
      if (!match || !label || !title || Number(match[2]) <= 0 || Number(match[3]) <= 0 ||
          Number(match[2]) !== Number(label[1]) || Number(match[3]) !== Number(label[2]) || seen.has(url.href)) return;
      seen.add(url.href);
      items.push({ slug: match[1], title, type: 'series', provider: 'seriesflix',
        seasonNumber: Number(match[2]), episodeNumber: Number(match[3]), episodeUrl: url.href,
        poster: posters.get(match[1] + ':' + normalizeIdentity(title)) || null });
    });
  });
  return items;
}

async function getLatestEpisodes() {
  return { items: parseLatestEpisodes(await fetchHtml(BASE_URL + '/')) };
}

module.exports = {
  getLatestEpisodes,
  parseLatestEpisodes,
  searchContent,
  getContentInfo,
  getEpisodeServers,
  getEpisodeServersByTitle,
};
