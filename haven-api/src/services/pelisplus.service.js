const cheerio = require("cheerio");
const { fetchHtml } = require("../utils/http");
const { ApiError } = require("../utils/api-error");
const { toGenreSlug, cleanContentTitle } = require("../utils/cache");

const rawBaseUrl = process.env.PELISPLUS_DOMAIN || process.env.DEFAULT_PELISPLUS_DOMAIN || "https://www.pelisplushd.la";
const BASE_URL = rawBaseUrl.startsWith("http") ? rawBaseUrl : `https://${rawBaseUrl}`;

/**
 * Normaliza las URLs para que siempre apunten a nuestro dominio o sean absolutas
 */
function getAbsoluteUrl(path) {
  if (!path) return "";
  if (path.startsWith("http://") || path.startsWith("https://")) {
    return path;
  }
  return `${BASE_URL}${path.startsWith("/") ? "" : "/"}${path}`;
}

/**
 * Obtiene el tipo del contenido (movie, series, anime) a partir del path
 */
function detectTypeFromPath(path) {
  if (!path) return "movie";
  if (path.includes("/pelicula/")) return "movie";
  if (path.includes("/serie/")) return "series";
  if (path.includes("/anime/")) return "anime";
  return "movie";
}

/**
 * Extrae el slug a partir del path de PelisPlus
 */
function extractSlugFromPath(path) {
  if (!path) return "";
  const parts = path.split("/").filter(Boolean);
  // Ejemplos:
  // /pelicula/el-padrino -> "el-padrino"
  // /serie/breaking-bad -> "breaking-bad"
  // /anime/naruto -> "naruto"
  return parts[parts.length - 1] || "";
}

/**
 * Busca contenido en PelisPlus
 */
async function searchContent(query) {
  if (!query) {
    throw new ApiError(400, "El parametro de busqueda 's' o 'q' es requerido");
  }

  const url = `${BASE_URL}/search?s=${encodeURIComponent(query)}`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);
  const results = [];

  $("a.Posters-link").each((_, element) => {
    const el = $(element);
    const href = el.attr("href") || "";
    const slug = extractSlugFromPath(href);
    const rawTitle = el.attr("data-title") || el.find(".listing-content p").text().trim() || "";
    const title = cleanContentTitle(rawTitle, slug);
    const poster = getAbsoluteUrl(el.find("img.Posters-img").attr("src") || "");
    const ratingText = el.find(".rating span").text().trim();
    const rating = ratingText ? ratingText.split("/")[0] : null;
    const type = detectTypeFromPath(href);

    if (slug) {
      results.push({
        id: slug,
        slug,
        title,
        poster,
        rating,
        type,
        url: getAbsoluteUrl(href),
      });
    }
  });

  return results;
}

/**
 * Extrae tarjetas de contenido desde un documento Cheerio de PelisPlus.
 */
function parsePosterCards($, fallbackYear = null) {
  const items = [];
  $("a.Posters-link").each((_, element) => {
    const el = $(element);
    const href = el.attr("href") || "";
    const slug = extractSlugFromPath(href);
    const rawTitle = el.attr("data-title") || el.find(".listing-content p").text().trim() || "";
    const title = cleanContentTitle(rawTitle, slug);
    const poster = getAbsoluteUrl(el.find("img.Posters-img").attr("src") || "");
    const ratingText = el.find(".rating span").text().trim();
    const rating = ratingText ? ratingText.split("/")[0] : null;
    const yearMatch = (el.find(".listing-content").text() || rawTitle).match(/\b(20\d{2}|19\d{2})\b/);
    const extractedYear = yearMatch ? Number(yearMatch[1]) : fallbackYear;
    const contentType = detectTypeFromPath(href);

    if (slug) {
      items.push({
        id: slug,
        slug,
        title,
        poster,
        rating,
        year: extractedYear,
        type: contentType,
        url: getAbsoluteUrl(href),
      });
    }
  });
  return items;
}

/**
 * Obtiene el catalogo por tipo (movies, series, anime, all), genero, año y orden.
 */
async function getCatalog(type = "movie", genre = "", page = 1, year = "", sort = "") {
  let path = "";
  const cleanGenre = toGenreSlug(genre);
  const cleanYear = String(year || "").trim();
  const cleanSort = String(sort || "").trim().toLowerCase();

  if (cleanYear && !cleanGenre) {
    path = `/year/${encodeURIComponent(cleanYear)}`;
  } else if (cleanGenre) {
    path = `/generos/${encodeURIComponent(cleanGenre)}`;
  } else if (cleanSort === "recent") {
    return getRecentReleases(type, page);
  } else {
    switch (type) {
      case "series":
      case "serie":
        path = "/series";
        break;
      case "anime":
        path = "/animes";
        break;
      case "all":
        path = `/year/${new Date().getFullYear()}`;
        break;
      case "movie":
      case "pelicula":
      default:
        path = "/peliculas";
        break;
    }
  }

  const separator = path.includes("?") ? "&" : "?";
  const url = `${BASE_URL}${path}${separator}page=${page}`;
  let html = "";
  try {
    html = await fetchHtml(url);
  } catch {
    return { items: [], page: Number(page), hasNextPage: false };
  }
  const $ = cheerio.load(html);
  // Si combinó género + año, no forzamos fallbackYear para no etiquetar películas de otros años como del año pedido.
  let items = parsePosterCards($, cleanYear && !cleanGenre ? Number(cleanYear) : null);

  if (cleanGenre && cleanYear) {
    const targetYear = Number(cleanYear);
    const yearMatched = items.filter((item) => item.year === targetYear);
    if (yearMatched.length > 0) {
      items = yearMatched;
    } else {
      try {
        const yearHtml = await fetchHtml(`${BASE_URL}/year/${encodeURIComponent(cleanYear)}?page=${page}`);
        const $y = cheerio.load(yearHtml);
        items = parsePosterCards($y, targetYear);
      } catch {
        items = [];
      }
    }
  }

  // Si se filtró por tipo específico junto a género o año
  if (type && type !== "all") {
    const normalizedTarget = type === "serie" ? "series" : type === "pelicula" ? "movie" : type;
    const typeFiltered = items.filter((item) => item.type === normalizedTarget);
    if (typeFiltered.length > 0 || cleanGenre) {
      items = typeFiltered;
    }
  }

  const hasNextPage = $(".pagination a[rel='next']").length > 0 || $(".pagination .page-item:last-child:not(.disabled) a").length > 0;

  return {
    items,
    page: Number(page),
    hasNextPage,
  };
}

/**
 * Obtiene novedades desde la sección de estrenos o el año actual sin inventar fechas.
 */
async function getRecentReleases(type = "movie", page = 1) {
  let path = "/peliculas/estrenos";
  let fallbackYear = null;
  switch (type) {
    case "series":
    case "serie":
      path = "/series/estrenos";
      break;
    case "anime":
      path = "/animes/estrenos";
      break;
    case "all":
      path = `/year/${new Date().getFullYear()}`;
      break;
    case "movie":
    case "pelicula":
    default:
      path = "/peliculas/estrenos";
      break;
  }

  const url = `${BASE_URL}${path}?page=${page}`;
  let html = "";
  try {
    html = await fetchHtml(url);
  } catch {
    return { items: [], page: Number(page), hasNextPage: false };
  }
  const $ = cheerio.load(html);
  const items = parsePosterCards($, fallbackYear).sort((a, b) => (b.year || 0) - (a.year || 0));
  const hasNextPage = $(".pagination a[rel='next']").length > 0 || $(".pagination .page-item:last-child:not(.disabled) a").length > 0;

  return {
    items,
    page: Number(page),
    hasNextPage,
  };
}

/**
 * Obtiene la información detallada de una película o serie
 */
async function getContentInfo(slug, type = "movie") {
  if (!slug) {
    throw new ApiError(400, "El slug del contenido es requerido");
  }

  const path = type === "movie" ? `/pelicula/${slug}` : `/serie/${slug}`;
  const url = `${BASE_URL}${path}`;
  const html = await fetchHtml(url);
  return parseContentInfo(html, slug, type, url);
}

function parseContentInfo(html, slug, type, url) {
  const $ = cheerio.load(html);
  const card = $("section.main-content .card-body:has(h1.m-b-5)").first();

  const title = card.find("h1.m-b-5").text().trim() || $(".font-size-26.font-weight-bold").text().trim() || "";
  if (!title) {
    throw new ApiError(404, "Contenido no encontrado en PelisPlus");
  }

  const originalTitle = card.find("p.text-opacity").first().text().trim() || "";
  const synopsis = card.find(".text-large, #synopsis").first().text().trim() || "";
  const poster = getAbsoluteUrl(card.find(".col-sm-3 > img.img-fluid").first().attr("src") || "");
  const ratingVal = card.find(".font-size-36.font-weight-bold").first().text().trim().split("/")[0].trim();
  const rating = ratingVal ? ratingVal : null;
  const yearMatch = card.find("a[href^='/year/']").first().text().trim().match(/\d{4}/);
  const year = yearMatch ? yearMatch[0] : null;

  const genres = [];
  card.find("a[href^='/generos/']").each((_, el) => {
    const text = $(el).text().trim();
    const gSlug = $(el).attr("href").split("/").pop();
    if (text) {
      genres.push({ name: text, slug: gSlug });
    }
  });

  // Metadatos adicionales (elenco, director, duración, estudio, clasificación)
  const cast = [];
  const directors = [];
  let durationMinutes = null;
  let certification = null;
  let studio = null;
  $(".sectionDetail").each((_, el) => {
    const text = $(el).text().replace(/\s+/g, " ").trim();
    if (text.includes("Director:")) {
      $(el).find("a").each((_, a) => directors.push($(a).text().trim()));
    } else if (text.includes("Elenco:") || text.includes("Actores:")) {
      $(el).find("a").each((_, a) => cast.push($(a).text().trim()));
    } else if (text.includes("Duración:") || text.includes("Duracion:")) {
      const m = text.match(/(\d{2,3})\s*(?:min|m)/i);
      if (m) durationMinutes = Number(m[1]);
    } else if (text.includes("Clasificación:") || text.includes("Clasificacion:")) {
      certification = text.replace(/Clasificaci[oó]n:\s*/i, "").trim() || null;
    } else if (text.includes("Estudio:") || text.includes("Productora:")) {
      studio = $(el).find("a").first().text().trim() || text.replace(/^(?:Estudio|Productora):\s*/i, "").trim() || null;
    }
  });

  if (!durationMinutes) {
    const headerMeta = $(".font-size-18").text();
    const durMatch = headerMeta.match(/\b(\d{2,3})\s*min\b/i);
    if (durMatch) durationMinutes = Number(durMatch[1]);
  }

  // Relaciones / saga / títulos relacionados presentes en la ficha
  const related = [];
  $("a.Posters-link").each((_, element) => {
    const el = $(element);
    const href = el.attr("href") || "";
    const relSlug = extractSlugFromPath(href);
    const relTitle = el.attr("data-title") || el.find(".listing-content p").text().trim() || "";
    if (!relSlug || relSlug === slug || !relTitle) return;
    if (related.some((r) => r.slug === relSlug)) return;
    const relPoster = getAbsoluteUrl(el.find("img.Posters-img").attr("src") || "");
    const relYearMatch = (el.find(".listing-content").text() || relTitle).match(/\b(20\d{2}|19\d{2})\b/);
    related.push({
      id: relSlug,
      slug: relSlug,
      title: relTitle,
      poster: relPoster,
      year: relYearMatch ? Number(relYearMatch[1]) : null,
      type: detectTypeFromPath(href),
      relationLabel: "Relacionado",
    });
  });

  const contentInfo = {
    id: slug,
    slug,
    title,
    originalTitle,
    synopsis,
    poster,
    rating,
    year,
    durationMinutes,
    certification,
    studio,
    genres,
    cast,
    directors,
    related: related.slice(0, 12),
    type,
    url,
  };

  if (type === "movie") {
    contentInfo.servers = parseServers($);
  } else {
    const path = new URL(url).pathname.replace(/\/$/, "");
    const ownHost = new URL(url).hostname.replace(/^www\./, "");
    const grouped = new Map();
    $("a[href*='/temporada/']").each((_, link) => {
      let episodeUrl;
      try { episodeUrl = new URL($(link).attr("href"), url); } catch { return; }
      if (episodeUrl.hostname.replace(/^www\./, "") !== ownHost || !episodeUrl.pathname.startsWith(path + "/temporada/")) return;
      const match = episodeUrl.pathname.match(/\/temporada\/(\d+)\/capitulo\/(\d+)\/?$/);
      if (!match) return;
      const season = Number(match[1]), number = Number(match[2]);
      if (!grouped.has(season)) grouped.set(season, new Map());
      grouped.get(season).set(number, {
        number, season, title: $(link).text().trim() || `Episodio ${number}`, url: episodeUrl.href,
      });
    });
    contentInfo.seasons = [...grouped.entries()].sort(([a], [b]) => a - b).map(([number, episodes]) => ({
      number, name: `Temporada ${number}`, episodes: [...episodes.values()].sort((a, b) => a.number - b.number),
    }));
  }

  return contentInfo;
}

/**
 * Obtiene los servidores y URLs de reproducción de un episodio específico
 */
async function getEpisodeServers(serieSlug, seasonNumber, episodeNumber, overrideUrl = "") {
  if (!serieSlug || !seasonNumber || !episodeNumber) {
    throw new ApiError(400, "Los parametros serieSlug, seasonNumber y episodeNumber son requeridos");
  }

  const url = overrideUrl ? getAbsoluteUrl(overrideUrl) : `${BASE_URL}/serie/${serieSlug}/temporada/${seasonNumber}/capitulo/${episodeNumber}`;
  const html = await fetchHtml(url);
  const $ = cheerio.load(html);

  const title = $("h1.m-b-5").text().trim() || "";
  const servers = parseServers($);

  // PelisPlus carga los servidores vía AJAX/JS. Si Cheerio no encontró ninguno
  // (HTML estático vacío), lanzamos error para que el cascade intente otros proveedores.
  if (servers.length === 0) {
    throw new ApiError(404, `PelisPlus: no se encontraron servidores para ${serieSlug} S${seasonNumber}E${episodeNumber} (posible carga dinámica via JS)`);
  }

  return {
    serieSlug,
    season: Number(seasonNumber),
    episode: Number(episodeNumber),
    title,
    servers,
    url,
  };
}

/**
 * Parsea los servidores de la página cargada en Cheerio ($)
 */
function parseServers($) {
  const servers = [];

  // Método 1: Estilo moderno con #link_url span + .TbVideoNv li (usado en series/capítulos)
  if ($("#link_url span").length > 0) {
    const serverNamesMap = new Map();
    $(".TbVideoNv li, .VideoPlayer li").each((_, liEl) => {
      const li = $(liEl);
      const id = li.attr("data-id") || li.attr("lid") || "";
      const name = li.text().trim();
      
      // Intentar deducir el idioma basado en el contenedor del tab (ej. si está dentro de #latino)
      let lang = "Subtitulado";
      const tabPane = li.closest(".tab-pane, .tab_content, [id*='lat'], [id*='sub'], [id*='cast']");
      if (tabPane.length) {
         const paneId = (tabPane.attr("id") || "").toLowerCase();
         if (paneId.includes("lat")) lang = "Latino";
         else if (paneId.includes("cast")) lang = "Castellano";
      } else {
         // Fallback a "Automático" cuando no hay un tab claro de idioma
         const fallbackLang = $(".divseason").text().trim();
         if (fallbackLang && (fallbackLang.toLowerCase() === 'latino' || fallbackLang.toLowerCase() === 'subtitulado' || fallbackLang.toLowerCase() === 'castellano')) {
             lang = fallbackLang;
         } else {
             lang = "Automático";
         }
      }

      if (id && name) {
        serverNamesMap.set(id, { name, language: lang });
      }
    });

    $("#link_url span").each((_, spanEl) => {
      const span = $(spanEl);
      const lid = span.attr("lid") || "";
      const embedUrl = span.attr("url") || "";
      const serverData = serverNamesMap.get(lid) || { name: "Desconocido", language: "Subtitulado" };
      const name = serverData.name;
      const language = serverData.language;

      if (embedUrl) {
        let serverKey = name.toLowerCase().replace(/[^a-z0-9]/g, "");
        if (serverKey.includes("streamwish") || embedUrl.includes("streamwish")) serverKey = "streamwish";
        else if (serverKey.includes("voesx") || serverKey.includes("voe") || embedUrl.includes("voe.sx")) serverKey = "voesx";
        else if (serverKey.includes("streamtape") || embedUrl.includes("streamtape")) serverKey = "streamtape";
        else if (serverKey.includes("netu") || serverKey.includes("hqq") || embedUrl.includes("hqq") || embedUrl.includes("waaw") || embedUrl.includes("netu")) serverKey = "netu";
        else if (serverKey.includes("vidhide") || embedUrl.includes("vidhide")) serverKey = "vidhide";

        servers.push({
          name: name,
          server: serverKey,
          language: language,
          embedUrl: embedUrl,
        });
      }
    });
  }

  // Método 2: Estilo clásico con li.playurl (usado en películas)
  if (servers.length === 0) {
    $("li.playurl").each((_, el) => {
      const element = $(el);
      const embedUrl = element.attr("data-url") || "";
      const language = element.attr("data-name") || "Subtitulado";
      const name = element.find("a").text().trim() || element.text().trim() || "Desconocido";

      if (embedUrl) {
        let serverKey = name.toLowerCase().replace(/[^a-z0-9]/g, "");
        if (serverKey.includes("streamwish") || embedUrl.includes("streamwish")) serverKey = "streamwish";
        else if (serverKey.includes("voesx") || serverKey.includes("voe") || embedUrl.includes("voe.sx")) serverKey = "voesx";
        else if (serverKey.includes("streamtape") || embedUrl.includes("streamtape")) serverKey = "streamtape";
        else if (serverKey.includes("netu") || serverKey.includes("hqq") || embedUrl.includes("hqq") || embedUrl.includes("waaw") || embedUrl.includes("netu")) serverKey = "netu";
        else if (serverKey.includes("vidhide") || embedUrl.includes("vidhide")) serverKey = "vidhide";

        servers.push({
          name: name,
          server: serverKey,
          language: language,
          embedUrl: embedUrl,
        });
      }
    });
  }

  return servers;
}

/**
 * Obtiene la lista completa de géneros disponibles
 */
async function getGenres() {
  let html = "";
  try {
    html = await fetchHtml(BASE_URL);
  } catch {
    html = "";
  }
  const $ = cheerio.load(html);
  const genres = [];

  $("a[href^='/generos/']").each((_, el) => {
    const text = $(el).text().trim();
    const slug = $(el).attr("href").split("/").pop();
    if (text && !genres.some((g) => g.slug === slug)) {
      genres.push({ name: text, slug });
    }
  });

  // Fallback si no parseó nada de la home (por ej. si está detrás de un Cloudflare simple)
  if (genres.length === 0) {
    const staticGenres = [
      { name: "Acción", slug: "accion" },
      { name: "Animación", slug: "animacion" },
      { name: "Aventura", slug: "aventura" },
      { name: "Ciencia Ficción", slug: "ciencia-ficcion" },
      { name: "Comedia", slug: "comedia" },
      { name: "Drama", slug: "drama" },
      { name: "Fantasía", slug: "fantasia" },
      { name: "Romance", slug: "romance" },
      { name: "Terror", slug: "terror" },
      { name: "Suspenso", slug: "suspenso" },
      { name: "Anime", slug: "anime" },
    ];
    return staticGenres;
  }

  return genres.sort((a, b) => a.name.localeCompare(b.name));
}

module.exports = {
  parseContentInfo,
  searchContent,
  getCatalog,
  getRecentReleases,
  getContentInfo,
  getEpisodeServers,
  getGenres,
};
