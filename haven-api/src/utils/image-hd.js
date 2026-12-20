/**
 * Utilidad gratuita para mejorar la resolución de portadas y backdrops en Haven API.
 * 1) Escala automáticamente URLs de TMDB (cualquier variante reducida -> original).
 * 2) Para títulos sin imagen HD (o miniaturas bajas), consulta APIs gratuitas sin API key
 *    (Jikan v4 para anime, TVMaze para series, iTunes Search API para películas) con caché en memoria.
 */
const axios = require("axios");

const hdCache = new Map();
const HD_CACHE_TTL_MS = 12 * 60 * 60 * 1000;
const HD_CACHE_MAX = 600;

function upgradePosterUrl(rawUrl, isBackdrop = false) {
  if (!rawUrl || typeof rawUrl !== "string") return rawUrl || "";
  let url = rawUrl.trim();
  if (!url) return "";

  let parsed;
  try { parsed = new URL(url); } catch { return url; }
  const host = parsed.hostname.toLowerCase();
  const path = parsed.pathname;
  let upgradedPath = path;
  if (host === "pelisplushd.la" || host === "www.pelisplushd.la") {
    upgradedPath = path.replace(/-thumb(?=\.(?:jpg|jpeg|png|webp)$)/i, "");
  } else if (host === "image.tmdb.org") {
    upgradedPath = path.replace(/^\/t\/p\/(?:w[0-9]+|h[0-9]+|original)\//i, "/t/p/original/");
  } else if (host === "static.tvmaze.com") {
    upgradedPath = path.replace(/^\/uploads\/images\/medium_[^/]+\//, "/uploads/images/original_untouched/");
  } else if (host === "mzstatic.com" || host.endsWith(".mzstatic.com")) {
    upgradedPath = path.replace(/\/([0-9]+)x([0-9]+)bb(?=[.-])/g, (match, width, height) =>
      Math.max(Number(width), Number(height)) < 2000 ? "/2000x2000bb" : match);
  }
  // Replace only the path so signatures/query values keep their original encoding.
  const start = url.indexOf(path, url.indexOf("://") + 3);
  return path && start >= 0 ? url.slice(0, start) + upgradedPath + url.slice(start + path.length) : url;
}

function isAlreadyHd(url) {
  if (!url) return false;
  return (
    /image\.tmdb\.org\/t\/p\/(?:w780|w1280|original)\//i.test(url) ||
    /mzstatic\.com.*1000x1000bb/i.test(url) ||
    /static\.tvmaze\.com\/uploads\/images\/original_untouched/i.test(url) ||
    /cdn\.myanimelist\.net\/images\/anime\/.*l\.(?:jpg|webp)/i.test(url)
  );
}

function normalizeArtworkTree(value) {
  if (Array.isArray(value)) return value.map(normalizeArtworkTree);
  if (!value || typeof value !== "object") return value;
  const result = { ...value };
  for (const key of ["poster", "posterUrl", "image", "backdrop", "backdropUrl", "thumbnail", "thumbnailUrl"]) {
    if (typeof value[key] === "string") {
      result[key] = upgradePosterUrl(value[key], key.startsWith("backdrop") || key.startsWith("thumbnail"));
    }
  }
  for (const key of ["data", "items", "results", "related", "seasons", "episodes"]) {
    if (value[key] && typeof value[key] === "object") result[key] = normalizeArtworkTree(value[key]);
  }
  return result;
}

function normalizeItemsImages(items) {
  return Array.isArray(items) ? items.map(normalizeArtworkTree) : items;
}

async function fetchFreeHdArtwork(title, type = "movie") {
  const cleanTitle = String(title || "")
    .replace(/\(\d{4}\)/g, "")
    .replace(/\b(latino|castellano|subtitulado|hd|4k|1080p)\b/gi, "")
    .trim();
  if (!cleanTitle || cleanTitle.length < 2) return null;

  const key = `${type}:${cleanTitle.toLowerCase()}`;
  const cached = hdCache.get(key);
  if (cached && Date.now() - cached.at < HD_CACHE_TTL_MS) {
    return cached.value;
  }

  let result = null;
  try {
    if (type === "anime") {
      const resp = await axios.get("https://api.jikan.moe/v4/anime", {
        params: { q: cleanTitle, limit: 1 },
        timeout: 2200,
      });
      const hit = resp.data?.data?.[0];
      const poster = hit?.images?.webp?.large_image_url || hit?.images?.jpg?.large_image_url || null;
      if (poster) result = { poster, backdrop: poster };
    } else if (type === "series" || type === "serie") {
      const resp = await axios.get("https://api.tvmaze.com/singlesearch/shows", {
        params: { q: cleanTitle },
        timeout: 2200,
      });
      const poster = resp.data?.image?.original || resp.data?.image?.medium || null;
      if (poster) result = { poster, backdrop: poster };
    } else {
      const resp = await axios.get("https://itunes.apple.com/search", {
        params: { term: cleanTitle, media: "movie", limit: 1 },
        timeout: 2200,
      });
      const hit = resp.data?.results?.[0];
      const rawArt = hit?.artworkUrl100 || null;
      if (rawArt) {
        const poster = rawArt.replace(/\/\d{2,3}x\d{2,3}bb\./i, "/1000x1000bb.");
        result = { poster, backdrop: poster };
      }
    }
  } catch {
    result = null;
  }

  if (hdCache.size >= HD_CACHE_MAX) {
    const oldest = hdCache.keys().next().value;
    if (oldest) hdCache.delete(oldest);
  }
  hdCache.set(key, { at: Date.now(), value: result });
  return result;
}

async function enrichDetailWithHdArtwork(detail, type = "movie") {
  if (!detail || typeof detail !== "object") return detail;
  let poster = upgradePosterUrl(detail.poster || "", false);
  let backdrop = upgradePosterUrl(detail.backdrop || "", true);

  if (!isAlreadyHd(poster) && detail.title) {
    const freeArt = await fetchFreeHdArtwork(detail.title, type);
    if (freeArt?.poster) {
      poster = freeArt.poster;
      if (!backdrop || !isAlreadyHd(backdrop)) {
        backdrop = freeArt.backdrop || poster;
      }
    }
  }

  return {
    ...detail,
    poster: poster || detail.poster,
    backdrop: backdrop || poster || detail.backdrop,
  };
}

module.exports = {
  upgradePosterUrl,
  normalizeItemsImages,
  normalizeArtworkTree,
  enrichDetailWithHdArtwork,
};
