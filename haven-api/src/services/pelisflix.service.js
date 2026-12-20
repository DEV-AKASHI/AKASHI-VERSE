const cheerio = require("cheerio");
const { fetchHtml } = require("../utils/http");
const { ApiError } = require("../utils/api-error");
const { withTimeout } = require("../utils/async-budget");

const PRIMARY_DOMAIN = (process.env.PELISFLIX_DOMAIN || "https://pelisflix1.golf").replace(/\/+$/, "");

function toAbsoluteUrl(path) {
  if (!path) return "";
  if (path.startsWith("http://") || path.startsWith("https://")) return path;
  if (path.startsWith("//")) return `https:${path}`;
  return `${PRIMARY_DOMAIN}${path.startsWith("/") ? "" : "/"}${path}`;
}

function slugFromHref(href) {
  const clean = String(href || "")
    .replace(/^https?:\/\/[^/]+/i, "")
    .replace(/^\/+|\/+$/g, "");
  return clean;
}

function detectTypeFromHref(href) {
  const lower = String(href || "").toLowerCase();
  if (lower.includes("/serie/") || lower.includes("/temporada/") || lower.includes("/episodio/")) return "series";
  return "movie";
}

function decodeBase64Url(raw) {
  const val = String(raw || "").trim();
  if (!val) return "";
  if (/^https?:\/\//i.test(val)) return val;
  if (/^[A-Za-z0-9+/=_-]{16,}$/.test(val)) {
    try {
      const normalized = val.replace(/-/g, "+").replace(/_/g, "/");
      const decoded = Buffer.from(normalized, "base64").toString("utf8").trim();
      if (/^https?:\/\//i.test(decoded)) return decoded;
    } catch {
      return "";
    }
  }
  return "";
}

function detectLanguageFromLabel(label) {
  const lower = String(label || "").toLowerCase();
  if (lower.includes("latino")) return "Español Latino";
  if (lower.includes("castellano") || lower.includes("españa") || lower.includes("espana")) return "Español";
  if (lower.includes("sub")) return "Subtitulado";
  if (lower.includes("ingl") || lower.includes("english")) return "Inglés";
  return "Español Latino";
}

function detectServerName(embedUrl, label) {
  const lower = `${embedUrl} ${label}`.toLowerCase();
  if (lower.includes("nupload")) return "nupload";
  if (lower.includes("streamwish") || lower.includes("asnwish") || lower.includes("cdnwish")) return "streamwish";
  if (lower.includes("filelions") || lower.includes("vidhide")) return "vidhide";
  if (lower.includes("streamtape")) return "streamtape";
  if (lower.includes("filemoon") || lower.includes("byse")) return "filemoon";
  if (lower.includes("mixdrop")) return "mixdrop";
  if (lower.includes("voe")) return "voesx";
  if (lower.includes("dood")) return "doodstream";
  if (lower.includes("waaw") || lower.includes("netu")) return "netu";
  try {
    return new URL(embedUrl).hostname.replace(/^www\./, "").split(".")[0] || "pelisflix";
  } catch {
    return "pelisflix";
  }
}

function parseServerButtons($) {
  const servers = [];
  const seen = new Set();
  $("[data-url]").each((_, el) => {
    const $el = $(el);
    const decoded = decodeBase64Url($el.attr("data-url"));
    if (!decoded || seen.has(decoded)) return;
    if (/youtube\.com|youtu\.be/i.test(decoded)) return;
    seen.add(decoded);
    const label = $el.text().trim().replace(/\s+/g, " ");
    const quality = /\b4k\b|2160p/i.test(label) ? "2160p" : /\b1080p\b/i.test(label) ? "1080p" : "HD";
    servers.push({
      name: detectServerName(decoded, label),
      language: detectLanguageFromLabel(label),
      quality,
      embedUrl: decoded,
      url: decoded,
      parentUrl: `${PRIMARY_DOMAIN}/`,
    });
  });
  return servers;
}

function parseSearchResults(html) {
  const $ = cheerio.load(String(html || ""));
  const results = [];
  const seen = new Set();

  $("article, li.TPostMv").each((_, el) => {
    const $el = $(el);
    const link = $el.find("a[href*='/pelicula/'], a[href*='/serie/']").first();
    const href = link.attr("href") || "";
    if (!href) return;
    const slug = slugFromHref(href);
    if (!slug || seen.has(slug)) return;

    const title = $el.find(".Title, h2, h3").first().text().trim() || link.attr("title") || $el.find("img").attr("alt") || "";
    if (!title) return;

    seen.add(slug);
    const img = $el.find("img").first();
    const poster = toAbsoluteUrl(img.attr("data-src") || img.attr("data-lazy-src") || img.attr("src") || "");
    const yearMatch = ($el.find(".Year, .Date, .Qlty").text() || $el.text()).match(/\b(19\d\d|20\d\d)\b/);
    const type = detectTypeFromHref(href);

    results.push({
      id: slug,
      slug,
      title,
      poster: /loading|placeholder|data:image/i.test(poster) ? "" : poster,
      year: yearMatch ? Number(yearMatch[1]) : null,
      type,
      url: toAbsoluteUrl(href),
      provider: "pelisflix",
    });
  });

  return results;
}

async function searchContent(query) {
  if (!query) throw new ApiError(400, "El parametro 'query' es requerido");
  const html = await fetchHtml(`${PRIMARY_DOMAIN}/?s=${encodeURIComponent(query)}`);
  return parseSearchResults(html);
}

async function getCatalog(type = "movie", _genre = "", page = 1) {
  const pageNum = Math.max(1, Number(page || 1));
  const basePath = type === "series" || type === "serie" ? "/series-online" : "/peliculas-online";
  const path = pageNum > 1 ? `${basePath}/page/${pageNum}/` : `${basePath}/`;
  const html = await fetchHtml(`${PRIMARY_DOMAIN}${path}`);
  const items = parseSearchResults(html);
  return {
    items,
    page: pageNum,
    hasNextPage: items.length >= 12,
  };
}

function parseGenres($) {
  const genres = [];
  const seen = new Set();
  $("a[href*='/genero/'], a[href*='/categoria/'], .Genre a").each((_, a) => {
    const name = $(a).text().trim();
    if (!name || seen.has(name.toLowerCase())) return;
    seen.add(name.toLowerCase());
    const slug = name.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, "").replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, "");
    genres.push({ name, slug });
  });
  return genres;
}

function normalizePathSlug(slug, type) {
  const clean = slugFromHref(slug);
  if (clean.startsWith("pelicula/") || clean.startsWith("serie/")) return clean;
  return type === "series" || type === "serie" ? `serie/${clean}` : `pelicula/${clean}`;
}

async function parseSeasonEpisodes(seasonUrl, seasonNumber) {
  try {
    const html = await withTimeout(fetchHtml(seasonUrl), 4500, null);
    if (!html) return [];
    const $ = cheerio.load(html);
    const episodes = [];
    const seen = new Set();
    $("a[href*='/episodio/']").each((_, a) => {
      const href = $(a).attr("href") || "";
      const m = href.match(/(\d+)x(\d+)\/?$/i);
      const epNum = m ? Number(m[2]) : null;
      if (!epNum || seen.has(epNum)) return;
      seen.add(epNum);
      const epSlug = slugFromHref(href);
      episodes.push({
        number: epNum,
        episode: epNum,
        season: m ? Number(m[1]) : seasonNumber,
        title: `Episodio ${epNum}`,
        slug: epSlug,
        url: toAbsoluteUrl(href),
      });
    });
    episodes.sort((a, b) => a.number - b.number);
    return episodes;
  } catch {
    return [];
  }
}

async function getContentInfo(slug, type = "movie") {
  if (!slug) throw new ApiError(400, "El slug del contenido es requerido");
  const normalized = normalizePathSlug(slug, type);
  const url = `${PRIMARY_DOMAIN}/${normalized}/`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);

  const title = $("h1.Title, .TPMvCn h1, h1").first().text().trim();
  if (!title) throw new ApiError(404, "Contenido no encontrado en PelisFlix");

  const isSeries = normalized.startsWith("serie/") || type === "series" || type === "serie";
  const synopsis = $(".Description p, .Description").first().text().trim() || "";
  const img = $(".Image figure img, .Image img, .TPost img").first();
  const poster = toAbsoluteUrl(img.attr("data-src") || img.attr("data-lazy-src") || img.attr("src") || "");
  const yearMatch = ($(".Info .Date, .Date, .Year").first().text() || $(".Info").text() || title).match(/\b(19\d\d|20\d\d)\b/);
  const year = yearMatch ? Number(yearMatch[1]) : null;
  const genres = parseGenres($);

  if (!isSeries) {
    const servers = parseServerButtons($);
    return {
      id: normalized,
      slug: normalized,
      title,
      poster: /loading|placeholder|data:image/i.test(poster) ? "" : poster,
      synopsis,
      overview: synopsis,
      year,
      genres,
      type: "movie",
      url,
      provider: "pelisflix",
      servers,
    };
  }

  // Extraer temporadas y episodios en paralelo (hasta 6 temporadas para mantener respuesta ágil)
  const seasonLinks = [];
  const seenSeasons = new Set();
  $("a[href*='/temporada/']").each((_, a) => {
    const href = $(a).attr("href") || "";
    const numMatch = href.match(/-(\d+)\/?$/) || $(a).text().match(/(\d+)/);
    const num = numMatch ? Number(numMatch[1]) : null;
    if (!num || seenSeasons.has(num)) return;
    seenSeasons.add(num);
    seasonLinks.push({ number: num, url: toAbsoluteUrl(href) });
  });
  seasonLinks.sort((a, b) => a.number - b.number);

  const seasons = (
    await Promise.all(
      seasonLinks.slice(0, 6).map(async (s) => {
        const episodes = await parseSeasonEpisodes(s.url, s.number);
        return { number: s.number, season: s.number, name: `Temporada ${s.number}`, episodes };
      }),
    )
  ).filter((s) => s.episodes.length > 0);

  return {
    id: normalized,
    slug: normalized,
    title,
    poster: /loading|placeholder|data:image/i.test(poster) ? "" : poster,
    synopsis,
    overview: synopsis,
    year,
    genres,
    type: "series",
    url,
    provider: "pelisflix",
    seasons,
  };
}

async function getEpisodeServers(slug, season = 1, episode = 1) {
  if (!slug) throw new ApiError(400, "El slug de la serie es requerido");
  const seasonNum = Math.max(1, Number(season || 1));
  const epNum = Math.max(1, Number(episode || 1));
  const baseSlug = slugFromHref(slug).replace(/^serie\//, "").replace(/^episodio\//, "").replace(/-\d+x\d+$/, "");

  const directEpisodeUrl = `${PRIMARY_DOMAIN}/episodio/${baseSlug}-${seasonNum}x${epNum}/`;
  let html = await fetchHtml(directEpisodeUrl).catch(() => null);

  if (!html) {
    // Fallback: localizar enlace exacto en la página de temporada
    const seasonUrl = `${PRIMARY_DOMAIN}/temporada/${baseSlug}-${seasonNum}/`;
    const seasonHtml = await fetchHtml(seasonUrl).catch(() => null);
    if (seasonHtml) {
      const $s = cheerio.load(seasonHtml);
      let foundHref = "";
      $s("a[href*='/episodio/']").each((_, a) => {
        const href = $s(a).attr("href") || "";
        const m = href.match(/(\d+)x(\d+)\/?$/i);
        if (m && Number(m[1]) === seasonNum && Number(m[2]) === epNum) {
          foundHref = href;
        }
      });
      if (foundHref) {
        html = await fetchHtml(toAbsoluteUrl(foundHref)).catch(() => null);
      }
    }
  }

  if (!html) throw new ApiError(404, "Episodio no encontrado en PelisFlix");
  const $ = cheerio.load(html);
  const title = $("h1.Title, h1").first().text().trim();
  const servers = parseServerButtons($);
  return {
    title,
    season: seasonNum,
    episode: epNum,
    servers,
  };
}

module.exports = {
  PRIMARY_DOMAIN,
  supportsDirectEpisodeLookup: true,
  decodeBase64Url,
  detectLanguageFromLabel,
  parseServerButtons,
  parseSearchResults,
  searchContent,
  getCatalog,
  getContentInfo,
  getEpisodeServers,
};
