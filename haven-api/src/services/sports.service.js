const axios = require("axios");
const cheerio = require("cheerio");

const CACHE_TTL_MS = 60 * 1000;
let cachedEvents = null;
let cachedAt = 0;

const DIARIES_API_URL = "https://api.wqxag.com/diaries.json";
const DIARIES_IMG_BASE = "https://img.wqxag.com";

const HTTP_HEADERS = {
  "User-Agent":
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  Accept: "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
  "Accept-Language": "es-MX,es;q=0.9,en;q=0.8",
};

function decodeEmbedIframe(embedIframe) {
  if (!embedIframe || typeof embedIframe !== "string") return null;
  const match = embedIframe.match(/[?&]r=([^&]+)/);
  if (match && match[1]) {
    try {
      const decoded = Buffer.from(decodeURIComponent(match[1]), "base64").toString("utf8").trim();
      if (decoded.startsWith("http://") || decoded.startsWith("https://")) {
        return decoded;
      }
    } catch {
      /* ignore */
    }
  }
  if (embedIframe.startsWith("http://") || embedIframe.startsWith("https://")) {
    return embedIframe;
  }
  return null;
}

/**
 * diary_hour viene en zona America/Lima (UTC-5).
 * Construimos un ISO UTC válido para que el cliente pueda formatearlo en su hora local
 * y devolvemos también HH:mm en hora de México (UTC-6) como respaldo legible.
 */
function parseLimaDateTime(dateDiary, diaryHour) {
  const cleanDate = String(dateDiary || "").trim();
  const cleanHour = String(diaryHour || "").trim();
  const hhmmMatch = cleanHour.match(/^(\d{2}):(\d{2})/);
  const hhmm = hhmmMatch ? `${hhmmMatch[1]}:${hhmmMatch[2]}` : "00:00";
  if (/^\d{4}-\d{2}-\d{2}$/.test(cleanDate)) {
    const isoLima = `${cleanDate}T${hhmm}:00-05:00`;
    const parsed = new Date(isoLima);
    if (!Number.isNaN(parsed.getTime())) {
      const mxTime = parsed.toLocaleTimeString("es-MX", {
        timeZone: "America/Mexico_City",
        hour: "2-digit",
        minute: "2-digit",
        hour12: false,
      });
      const mxDate = parsed.toLocaleDateString("en-CA", {
        timeZone: "America/Mexico_City",
      });
      return {
        startTimeIso: parsed.toISOString(),
        time: mxTime,
        date: mxDate,
        sortKey: parsed.getTime(),
      };
    }
  }
  return {
    startTimeIso: null,
    time: hhmm,
    date: cleanDate || null,
    sortKey: 0,
  };
}

function extractStreamFromHtml(html) {
  const text = String(html || "");
  const m3u8 = text.match(/https?:\/\/[^"'\s<>\\]+\.m3u8[^"'\s<>\\]*/i);
  if (m3u8) {
    return { streamUrl: m3u8[0].replace(/\\u0026/g, "&"), format: "HLS" };
  }
  const mpd = text.match(/https?:\/\/[^"'\s<>\\]+\.mpd[^"'\s<>\\]*/i);
  if (mpd) {
    return { streamUrl: mpd[0].replace(/\\u0026/g, "&"), format: "DASH" };
  }
  return null;
}

/**
 * Resuelve una URL de embed de evento deportivo (ej. https://tvf90.com/1.php?stream=espn5)
 * siguiendo hasta 2 saltos de iframe para extraer el stream directo .m3u8/.mpd.
 */
async function resolveSportsStream(embedUrl) {
  if (!embedUrl || typeof embedUrl !== "string") return null;
  const cleanUrl = embedUrl.trim();
  if (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://")) return null;
  if (cleanUrl.includes(".m3u8")) {
    return { streamUrl: cleanUrl, format: "HLS", headers: { "User-Agent": HTTP_HEADERS["User-Agent"] } };
  }
  if (cleanUrl.includes(".mpd")) {
    return { streamUrl: cleanUrl, format: "DASH", headers: { "User-Agent": HTTP_HEADERS["User-Agent"] } };
  }

  let currentUrl = cleanUrl;
  let referer = "https://rojadirectago.org/";

  for (let hop = 0; hop < 3; hop += 1) {
    try {
      const res = await axios.get(currentUrl, {
        timeout: 7000,
        headers: {
          ...HTTP_HEADERS,
          Referer: referer,
        },
      });
      const html = String(res.data || "");
      const found = extractStreamFromHtml(html);
      if (found) {
        return {
          ...found,
          headers: {
            Referer: currentUrl,
            Origin: new URL(currentUrl).origin,
            "User-Agent": HTTP_HEADERS["User-Agent"],
          },
        };
      }
      const $ = cheerio.load(html);
      const nextIframe =
        $("#player-frame").attr("src") ||
        $("iframe[src]").first().attr("src") ||
        "";
      if (!nextIframe) break;
      const nextUrl = new URL(nextIframe, currentUrl).toString();
      if (nextUrl === currentUrl) break;
      referer = currentUrl;
      currentUrl = nextUrl;
    } catch {
      break;
    }
  }
  return null;
}

async function fetchDiariesAgenda() {
  try {
    const res = await axios.get(DIARIES_API_URL, {
      timeout: 8000,
      headers: {
        ...HTTP_HEADERS,
        Accept: "application/json",
        Referer: "https://rojadirectago.org/",
      },
    });
    const rows = Array.isArray(res.data?.data) ? res.data.data : [];
    const events = rows
      .map((entry) => {
        const attr = entry?.attributes || {};
        const title = String(attr.diary_description || "").replace(/\s+/g, " ").trim();
        if (!title) return null;

        const dt = parseLimaDateTime(attr.date_diary, attr.diary_hour);
        const countryAttr = attr.country?.data?.attributes || {};
        const flagPath = countryAttr.image?.data?.attributes?.url;
        const logo = flagPath
          ? (flagPath.startsWith("http") ? flagPath : `${DIARIES_IMG_BASE}${flagPath}`)
          : null;

        const embeds = Array.isArray(attr.embeds?.data) ? attr.embeds.data : [];
        const options = embeds
          .map((emb, idx) => {
            const eAttr = emb?.attributes || {};
            const label = String(eAttr.embed_name || "").trim() || `Señal ${idx + 1}`;
            const embedUrl = decodeEmbedIframe(eAttr.embed_iframe);
            if (!embedUrl) return null;
            return {
              id: `emb-${emb.id || idx + 1}`,
              label,
              embedUrl,
              streamUrl: null,
            };
          })
          .filter(Boolean);

        return {
          id: `diary-${entry.id}`,
          title,
          league: countryAttr.name ? String(countryAttr.name).trim() : null,
          date: dt.date,
          time: dt.time,
          startTimeIso: dt.startTimeIso,
          status: "AGENDA",
          isLive: false,
          streamUrl: null,
          options,
          logo,
          _sortKey: dt.sortKey,
        };
      })
      .filter(Boolean)
      .sort((a, b) => a._sortKey - b._sortKey)
      .map(({ _sortKey, ...rest }) => rest);

    return events;
  } catch {
    return [];
  }
}

async function getSportsEvents() {
  if (cachedEvents && Date.now() - cachedAt < CACHE_TTL_MS) {
    return cachedEvents;
  }
  const events = await fetchDiariesAgenda();
  cachedEvents = events;
  cachedAt = Date.now();
  return events;
}

module.exports = {
  getSportsEvents,
  resolveSportsStream,
};
