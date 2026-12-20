const axios = require("axios");

const OPENPLAYER_BASE = "https://openplayer.sbs";
const CACHE_TTL_MS = 10 * 60 * 1000;
const cache = { at: 0, channels: [] };

const client = axios.create({
  timeout: 7000,
  validateStatus: () => true,
  headers: {
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
  },
});

function normalizeCategory(raw) {
  const cat = String(raw || "").trim().toUpperCase();
  if (cat.includes("DEPORT")) return "Deportes";
  if (cat.includes("CINE") || cat.includes("MOVIE")) return "Cine";
  if (cat.includes("NOTIC") || cat.includes("NEWS")) return "Noticias";
  if (cat.includes("INFANT") || cat.includes("KIDS")) return "Infantil";
  return "Entretenimiento";
}

function mapOpenPlayerChannel(row) {
  const name = String(row?.name || "").trim();
  const embed = String(row?.embed || "").trim();
  if (!name || !/^https:\/\/openplayer\.sbs\/e\/channel\/[a-z0-9_-]+$/i.test(embed)) return null;
  const slug = embed.split("/").pop();
  return {
    id: `openplayer-hybrid-${slug}`,
    name: `${name} · Híbrido`,
    url: embed,
    logo: typeof row.img === "string" && /^https?:\/\//i.test(row.img) ? row.img : null,
    category: normalizeCategory(row.category),
    type: "embed",
    hybrid: true,
    headers: {
      "X-Haven-Playback": "embed",
      Referer: `${OPENPLAYER_BASE}/`,
    },
  };
}

/**
 * Obtiene la parrilla oficial de canales embed de openplayer.sbs (/api/channels)
 * para el modo híbrido opcional de TV en vivo (renderizado en iframe/WebView controlado).
 * Nunca evade ni consulta endpoints anti-bot internos.
 */
async function getHybridChannels() {
  if (cache.channels.length > 0 && Date.now() - cache.at < CACHE_TTL_MS) {
    return cache.channels;
  }

  const all = [];
  const seen = new Set();
  let page = 1;
  let totalPages = 1;

  while (page <= totalPages && page <= 5) {
    try {
      const res = await client.get(`${OPENPLAYER_BASE}/api/channels?page=${page}&limit=50`);
      if (res.status < 200 || res.status >= 300 || !Array.isArray(res.data?.channels)) break;
      totalPages = Math.max(1, Number(res.data.pages || 1));
      for (const row of res.data.channels) {
        const mapped = mapOpenPlayerChannel(row);
        if (mapped && !seen.has(mapped.url)) {
          seen.add(mapped.url);
          all.push(mapped);
        }
      }
      page++;
    } catch {
      break;
    }
  }

  if (all.length > 0) {
    cache.at = Date.now();
    cache.channels = all;
  }
  return cache.channels;
}

module.exports = {
  OPENPLAYER_BASE,
  mapOpenPlayerChannel,
  getHybridChannels,
};
