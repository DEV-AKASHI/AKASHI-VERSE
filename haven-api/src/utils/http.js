const axios = require("axios");
const { URL } = require("node:url");
const { ApiError } = require("./api-error");
const { htmlTransport } = require("./html-transport");

const DEFAULT_HEADERS = {
  "User-Agent":
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  Accept: "*/*",
};

const HTML_HEADERS = {
  "User-Agent": DEFAULT_HEADERS["User-Agent"],
  Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
  "Accept-Language": "es-ES,es;q=0.9,en;q=0.8",
};

function decodeHtmlBuffer(data, headers) {
  const buf = Buffer.from(data);
  const utf8Text = buf.toString("utf8");
  const contentType = String(headers?.["content-type"] || "").toLowerCase();
  const header8859 = /charset\s*=\s*["']?(?:iso-8859-1|latin1)/i.test(contentType);
  const metaUtf8 = /<meta[^>]+charset\s*=\s*["']?utf-?8/i.test(utf8Text.slice(0, 4096));
  if (!utf8Text.includes("\uFFFD") && (metaUtf8 || !header8859 || /[ÃÂÐÑ][\u0080-\u00BF]/.test(buf.toString("latin1")))) {
    return utf8Text;
  }
  return header8859 ? buf.toString("latin1") : utf8Text;
}

async function fetchHtml(url, customHeaders = {}) {
  try {
    const timeout = Number(process.env.REQUEST_TIMEOUT_MS || 15000);
    const response = await axios.get(url, {
      transport: htmlTransport,
      timeout,
      headers: { ...HTML_HEADERS, ...customHeaders },
      responseType: "arraybuffer",
      maxRedirects: 5,
      validateStatus: (status) => status >= 200 && status < 400,
    });
    return decodeHtmlBuffer(response.data, response.headers);
  } catch (error) {
    throw new ApiError(500, `No se pudo obtener el contenido desde ${url}`, error.message);
  }
}

async function fetchHtmlWithHeaders(url, referer, customHeaders = {}, timeoutOverrideMs = null) {
  try {
    const timeout = Number(timeoutOverrideMs || process.env.REQUEST_TIMEOUT_MS || 15000);
    const headers = { ...HTML_HEADERS, ...customHeaders };
    if (referer) {
      headers.Referer = referer;
    }

    const response = await axios.get(url, {
      transport: htmlTransport,
      timeout,
      headers,
      responseType: "arraybuffer",
      maxRedirects: 5,
      validateStatus: (status) => status >= 200 && status < 400,
    });

    return { html: decodeHtmlBuffer(response.data, response.headers), headers: response.headers };
  } catch (error) {
    throw new ApiError(500, `Error de red al consultar ${url}`, error.message);
  }
}

function resolveAbsoluteUrl(base, relative) {
  if (!relative) return "";
  try {
    return new URL(relative, base).href;
  } catch (_e) {
    return relative;
  }
}

function normalizeExtractedUrl(value) {
  if (!value || typeof value !== "string") {
    return null;
  }

  return value
    .replace(/\\u0026/g, "&")
    .replace(/\\\//g, "/")
    .replace(/&amp;/g, "&")
    .replace(/%3A/gi, ":")
    .replace(/%2F/gi, "/")
    .replace(/%3F/gi, "?")
    .replace(/%3D/gi, "=")
    .trim();
}

function decodeIfEncoded(url) {
  if (!url || typeof url !== "string") {
    return url;
  }

  try {
    if (url.includes("%") && url.match(/%[0-9A-Fa-f]{2}/)) {
      return decodeURIComponent(url);
    }
  } catch (_e) {
    // Ignore decode errors
  }
  return url;
}

function isAdvertisementUrl(value) {
  try {
    const parsed = new URL(value);
    return /(?:^|\.)(?:doubleclick\.net|google-analytics\.com|googlesyndication\.com|adsterra\.com|exoclick\.com|popads\.net|propellerads\.com|adnxs\.com|mgid\.com|outbrain\.com|taboola\.com|realsrv\.com)$/i.test(parsed.hostname) ||
      /\/(?:ads|advertisements|vast)\//i.test(parsed.pathname);
  } catch { return true; }
}

function isLikelyVideoUrl(url) {
  if (!url || typeof url !== "string" || isAdvertisementUrl(url)) {
    return false;
  }

  const lower = url.toLowerCase();
  const excludePatterns = [
    "cloudflareinsights",
    "google-analytics",
    "googletagmanager",
    "facebook.net",
    "beacon.min.js",
    ".js?",
    "analytics",
    "pixel",
    "bigbuckbunny",
    "test-videos",
    "sample-video",
    "placeholder",
  ];

  for (const pattern of excludePatterns) {
    if (lower.includes(pattern)) {
      return false;
    }
  }

  return (
    /\.(mp4|m3u8|mpd|webm)(?:[?#]|$)/i.test(url) ||
    lower.includes("video") ||
    lower.includes("stream") ||
    lower.includes(".mp4") ||
    lower.includes(".m3u8")
  );
}

function findFirstUrl(payload, patterns) {
  if (!payload || typeof payload !== "string") {
    return null;
  }

  for (const pattern of patterns) {
    try {
      const match = payload.match(pattern);
      if (match && match[1]) {
        const candidate = normalizeExtractedUrl(match[1]);
        if (candidate && isLikelyVideoUrl(candidate)) {
          return decodeIfEncoded(candidate);
        }
      }
    } catch (_e) {
      // Skip invalid patterns silently
    }
  }

  // Fallback: try to find any URL-like pattern with .m3u8 or .mp4
  const urlMatch = payload.match(/(https?:\/\/[^\s"'<>]+\.(?:m3u8|mp4)[^\s"'<>]*)/i);
  if (urlMatch && urlMatch[1]) {
    const candidate = normalizeExtractedUrl(urlMatch[1]);
    if (isLikelyVideoUrl(candidate)) {
      return decodeIfEncoded(candidate);
    }
  }

  return null;
}

module.exports = {
  isAdvertisementUrl,
  DEFAULT_HEADERS,
  HTML_HEADERS,
  fetchHtml,
  fetchHtmlWithHeaders,
  resolveAbsoluteUrl,
  normalizeExtractedUrl,
  decodeIfEncoded,
  isLikelyVideoUrl,
  findFirstUrl,
};
