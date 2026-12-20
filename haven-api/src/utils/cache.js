const DEFAULT_COOLDOWN_MS = 5 * 60 * 1000;
const failures = new Map();

function isCircuitOpen(providerKey) {
  const entry = failures.get(providerKey);
  if (!entry) return false;
  if (Date.now() < entry.openUntil) return true;
  failures.delete(providerKey);
  return false;
}

function recordProviderFailure(providerKey, err) {
  const msg = String(err?.message || err || "");
  const isDnsOrDead =
    /ENOTFOUND|ERR_NAME_NOT_RESOLVED|ECONNREFUSED|ETIMEDOUT/i.test(msg);
  const prev = failures.get(providerKey) || { count: 0, openUntil: 0 };
  const nextCount = prev.count + 1;
  if (isDnsOrDead || nextCount >= 2) {
    failures.set(providerKey, {
      count: nextCount,
      openUntil: Date.now() + DEFAULT_COOLDOWN_MS,
    });
  } else {
    failures.set(providerKey, { count: nextCount, openUntil: 0 });
  }
}

function recordProviderSuccess(providerKey) {
  failures.delete(providerKey);
}

function normalizeLanguageLabel(raw) {
  const clean = String(raw || "").trim();
  if (!clean) return null;
  const lower = clean.toLowerCase();
  // A subtitled source is not evidence of dubbed Spanish audio.
  if (lower.includes("sub") || lower.includes("vose")) return "Subtitulado";
  if (/\b(lat|latino|latam)\b/.test(lower)) return "Español Latino";
  if (lower.includes("cast") || lower.includes("españa") || lower === "es-es") return "Castellano";
  if (lower.includes("jap") || /^(ja|jp|jpn)$/.test(lower)) return "Japonés";
  if (lower.includes("eng") || lower.includes("ing") || lower === "en") return "Inglés";
  if (lower.includes("espa") || lower.includes("spanish") || lower === "es") return "Español";
  return clean;
}

function getCached(cacheMap, key, ttlMs) {
  const entry = cacheMap.get(key);
  if (!entry) return null;
  if (Date.now() - entry.ts >= ttlMs) {
    cacheMap.delete(key);
    return null;
  }
  return entry.payload;
}

function setCached(cacheMap, key, payload, maxEntries = 250) {
  if (!cacheMap.has(key) && cacheMap.size >= maxEntries) {
    const oldestKey = cacheMap.keys().next().value;
    if (oldestKey !== undefined) cacheMap.delete(oldestKey);
  }
  cacheMap.set(key, { ts: Date.now(), payload });
}

function extractSubtitlesFromText(rawText, baseUrl) {
  const text = String(rawText || "");
  const matches = text.match(/(?:https?:\/\/|\/)[^"'\s<>\\]+\.(?:vtt|srt)(?:\?[^"'\s<>\\]*)?/gi) || [];
  const seen = new Set();
  const out = [];
  for (const raw of matches) {
    let url = raw.replace(/\\\//g, "/");
    if (url.startsWith("/") && baseUrl) {
      try {
        url = new URL(url, baseUrl).toString();
      } catch {
        continue;
      }
    }
    if (!url.startsWith("http") || seen.has(url)) continue;
    seen.add(url);
    const isEn = /en|eng|english/i.test(url);
    out.push({
      url,
      language: isEn ? "en" : "es",
      label: isEn ? "Inglés" : "Español",
    });
  }
  return out;
}

function toGenreSlug(raw) {
  return String(raw || "")
    .trim()
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/\s+/g, "-")
    .replace(/[^a-z0-9-]/g, "");
}

function repairMojibakeText(rawText) {
  let text = String(rawText || "");
  if (!/(?:[ÃÂÐÑØÙÎÏâ][\u0080-\u00BF]|[\u0080-\u009F])/.test(text)) {
    return text;
  }
  try {
    const repaired = Buffer.from(text, "latin1").toString("utf8");
    if (!repaired.includes("\uFFFD") && repaired.length < text.length) {
      return repaired;
    }
  } catch { /* ignore */ }
  return text.replace(/[\u0080-\u009F\uFFFD]/g, "");
}

function cleanContentTitle(rawTitle, slug = "") {
  let text = repairMojibakeText(String(rawTitle || "").trim());
  text = text
    .replace(/\b(?:moviepeliadguardoplus|peliadguardoplus|adguardoplus|pelisplushd|repelishd)\b/gi, " ")
    .replace(/^(?:ver\s+)+/i, "")
    .replace(/(?:\s*[-|•]?\s*(?:online\s+gratis(?:\s+hd)?|online\s+hd|gratis\s+hd|sub\s+espa[ñn]ol|latino\s+hd|en\s+espa[ñn]ol|hd\s+online|online|gratis|hd))+$/i, "")
    .replace(/\s{2,}/g, " ")
    .trim();
  if ((!text || /^[a-z0-9]+$/i.test(text) && text.length > 14) && slug) {
    const cleanSlug = String(slug).split("/").filter(Boolean).pop() || "";
    if (cleanSlug && cleanSlug.includes("-")) {
      return cleanSlug
        .replace(/-\d+$/, "")
        .split("-")
        .filter(Boolean)
        .map((w) => w.charAt(0).toUpperCase() + w.slice(1))
        .join(" ");
    }
  }
  return text;
}

module.exports = {
  isCircuitOpen,
  recordProviderFailure,
  recordProviderSuccess,
  normalizeLanguageLabel,
  getCached,
  setCached,
  extractSubtitlesFromText,
  toGenreSlug,
  cleanContentTitle,
};
