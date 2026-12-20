const { withTimeout } = require('../utils/async-budget');

function normalizeIdentity(value) {
  return String(value || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '')
    .toLowerCase().replace(/\s*\((?:latino|castellano|subtitulado)\)\s*$/i, '')
    .replace(/[^\p{L}\p{N}]/gu, '');
}

function contentType(value) {
  const type = String(value || '').toLowerCase();
  if (['movie', 'pelicula', 'película', 'film'].includes(type)) return 'movie';
  if (['series', 'serie', 'tv'].includes(type)) return 'series';
  return type;
}

function aliases(info) {
  return [info?.title, info?.originalTitle, info?.original_title].map(normalizeIdentity).filter(Boolean);
}

function sameContent(expected, candidate) {
  if (contentType(expected.type) !== contentType(candidate.type)) return false;
  if (!aliases(expected).some(title => aliases(candidate).includes(title))) return false;
  const year = value => String(value || '').match(/\b(?:18|19|20|21)\d{2}\b/)?.[0];
  const expectedYear = year(expected.year);
  const candidateYear = year(candidate.year);
  return !expectedYear || !candidateYear || expectedYear === candidateYear;
}

function titleFromSlug(slug) {
  const leaf = String(slug || '').split('/').filter(Boolean).pop() || '';
  return /^\d+$/.test(leaf) ? '' : leaf.replace(/-/g, ' ').trim();
}

function hasEpisode(info, season, episode) {
  const seasons = Array.isArray(info?.seasons) ? info.seasons : [];
  if (seasons.length) {
    const selected = seasons.find(item => Number(item.number ?? item.season) === Number(season));
    return selected?.episodes?.some(item => Number(item.number ?? item.episode) === Number(episode) &&
      (item.season == null || Number(item.season) === Number(season))) || false;
  }
  return (info?.episodes || []).some(item => Number(item.season ?? 1) === Number(season) &&
    Number(item.number ?? item.episode) === Number(episode));
}

function matchesEpisodeIdentity(info, request, result) {
  if (result?.season != null && Number(result.season) !== Number(request.season)) return false;
  if (result?.episode != null && Number(result.episode) !== Number(request.episode)) return false;
  if (!result?.title) return true;
  const title = String(result.title).trim();
  if (aliases(info).includes(normalizeIdentity(title))) return true;
  const shortMarkers = /\b(\d+)\s*x\s*(\d+)\b|\bT(\d+)\s*E(\d+)\b/gi;
  const namedMarkers = /\b(?:temporada|season)\s*(\d+)[,.\s:-]*(?:cap[ií]tulo|episodio|episode)\s*(\d+)\b/gi;
  for (const marker of title.matchAll(shortMarkers)) {
    if (Number(marker[1] || marker[3]) !== Number(request.season) || Number(marker[2] || marker[4]) !== Number(request.episode)) return false;
  }
  for (const marker of title.matchAll(namedMarkers)) {
    if (Number(marker[1]) !== Number(request.season) || Number(marker[2]) !== Number(request.episode)) return false;
  }
  const episodeMarkers = /\b(?:cap[ií]tulo|episodio|episode)\s*(\d+)\b/gi;
  for (const marker of title.matchAll(episodeMarkers)) {
    if (Number(marker[1]) !== Number(request.episode)) return false;
  }
  const cleanSeo = value => String(value || '')
    .replace(/^(?:seriesflix(?:\s*hd)?|pelisflix(?:\s*hd)?|pelisplus(?:\s*hd)?|poseidon(?:\s*hd)?|cinecalidad|cuevana\d?|repelishd)\s*[|:\-–—]\s*/i, '')
    .replace(/^(?:ver|watch)\s+/i, '')
    .replace(/(?:\s+(?:online|gratis|en\s+hd|hd|full\s+hd|latino|castellano|subtitulado|sub\s*espa[ñn]ol|espa[ñn]ol))+$/gi, '')
    .trim();
  const base = cleanSeo(
    title.replace(shortMarkers, '').replace(namedMarkers, '').replace(episodeMarkers, '')
      .replace(/^[\s:|,-]+|[\s:|,-]+$/g, ''),
  );
  if (!base && episodeMarkers.test(title)) return true;
  return aliases(info).includes(normalizeIdentity(base));
}

/** Provider IDs are local: a fallback must search and verify its own ID and metadata. */
async function findVerifiedContent(request, services, { skipPrimary = false, accept = () => true } = {}) {
  const type = contentType(request.type);
  let reference = request.title ? { title: request.title, originalTitle: request.originalTitle, year: request.year, type } : null;
  const primary = services[request.provider];
  if (primary && !skipPrimary) {
    try {
      const data = await withTimeout(primary.getContentInfo(request.slug, type), 4500, null);
      if (data?.title && contentType(data.type || type) === type && (!reference || sameContent(reference, { ...data, type: data.type || type }))) {
        reference = { ...data, type };
        const accepted = await accept(data, request.provider, request.slug);
        if (accepted) return { data, source: request.provider, slug: request.slug, accepted };
      }
    } catch { /* A failed primary must not cause its ID to be reused elsewhere. */ }
  }
  reference ||= { title: titleFromSlug(request.slug), type, year: request.year };
  if (!reference.title) return null;
  const tasks = Object.entries(services).filter(([name, service]) => name !== request.provider && service.searchContent)
    .map(async ([name, service]) => {
      const raw = await withTimeout(service.searchContent(reference.title), 3500, null);
      const rows = Array.isArray(raw) ? raw : raw?.results || raw?.data?.results || raw?.data || [];
      const matches = (Array.isArray(rows) ? rows : []).filter(row => sameContent(reference, row));
      // Unknown-year remakes are ambiguous. Never arbitrarily choose the first match.
      if (!reference.year && new Set(matches.map(row => row.year).filter(Boolean)).size > 1) throw Error('Título ambiguo');
      for (const match of matches.slice(0, 2)) {
        const slug = match.slug;
        if (!slug) continue;
        const data = await withTimeout(service.getContentInfo(slug, type), 4500, null);
        if (data && sameContent(reference, data)) {
          const accepted = await accept(data, name, slug);
          if (accepted) return { data, source: name, slug, accepted };
        }
      }
      throw Error('Sin coincidencia verificada');
    });
  try { return await Promise.any(tasks); } catch { return null; }
}

async function findVerifiedServers(request, services, options = {}) {
  const found = await findVerifiedContent(request, services, { ...options, accept: async (data, provider, slug) => {
    if (contentType(request.type) === 'movie') {
      if (!data.servers?.length) return false;
      return data.servers;
    }
    if (!hasEpisode(data, request.season, request.episode)) return false;
    const result = await withTimeout(services[provider].getEpisodeServers(slug, Number(request.season), Number(request.episode)), 4500, null);
    if (result?.season != null && Number(result.season) !== Number(request.season)) return false;
    if (result?.episode != null && Number(result.episode) !== Number(request.episode)) return false;
    if (!matchesEpisodeIdentity(data, request, result)) return false;
    if (!result?.servers?.length) return false;
    return result.servers;
  } });
  if (!found) return null;
  return { ...found, servers: found.accepted };
}

/**
 * Busca y recopila servidores verificados en TODOS los proveedores alternativos activos en paralelo
 * para no quedarse atascado cuando el primer respaldo solo contiene embeds caídos o con CAPTCHA.
 */
async function findAllVerifiedServers(request, services, { skipPrimary = true } = {}) {
  const type = contentType(request.type);
  const reference = {
    title: request.title || titleFromSlug(request.slug),
    originalTitle: request.originalTitle,
    year: request.year,
    type,
  };
  if (!reference.title) return { servers: [], sources: [] };

  const entries = Object.entries(services).filter(
    ([name, service]) => (!skipPrimary || name !== request.provider) && typeof service?.searchContent === 'function',
  );

  const settled = await Promise.allSettled(
    entries.map(async ([name, service]) => {
      const raw = await withTimeout(service.searchContent(reference.title), 3800, null);
      const rows = Array.isArray(raw) ? raw : raw?.results || raw?.data?.results || raw?.data || [];
      const matches = (Array.isArray(rows) ? rows : []).filter((row) => sameContent(reference, row));
      if (!reference.year && new Set(matches.map((row) => row.year).filter(Boolean)).size > 1) {
        return null;
      }
      for (const match of matches.slice(0, 2)) {
        const slug = match.slug;
        if (!slug) continue;

        if (type === 'series' && service.supportsDirectEpisodeLookup && typeof service.getEpisodeServers === 'function') {
          const epRes = await withTimeout(
            service.getEpisodeServers(slug, Number(request.season), Number(request.episode)),
            4800,
            null,
          );
          if (!epRes?.servers?.length) continue;
          if (epRes.season != null && Number(epRes.season) !== Number(request.season)) continue;
          if (epRes.episode != null && Number(epRes.episode) !== Number(request.episode)) continue;
          if (!matchesEpisodeIdentity(match, request, epRes)) continue;
          return { source: name, slug, data: match, servers: epRes.servers };
        }

        const data = await withTimeout(service.getContentInfo(slug, type), 4800, null);
        if (!data || !sameContent(reference, data)) continue;

        if (type === 'movie') {
          if (Array.isArray(data.servers) && data.servers.length > 0) {
            return { source: name, slug, data, servers: data.servers };
          }
          continue;
        }

        if (!hasEpisode(data, request.season, request.episode)) continue;
        if (typeof service.getEpisodeServers !== 'function') continue;
        const epRes = await withTimeout(
          service.getEpisodeServers(slug, Number(request.season), Number(request.episode)),
          4800,
          null,
        );
        if (!epRes?.servers?.length) continue;
        if (epRes.season != null && Number(epRes.season) !== Number(request.season)) continue;
        if (epRes.episode != null && Number(epRes.episode) !== Number(request.episode)) continue;
        if (!matchesEpisodeIdentity(data, request, epRes)) continue;
        return { source: name, slug, data, servers: epRes.servers };
      }
      return null;
    }),
  );

  const mergedServers = [];
  const sources = [];
  const seenUrls = new Set();
  for (const outcome of settled) {
    if (outcome.status !== 'fulfilled' || !outcome.value) continue;
    const { source, servers } = outcome.value;
    let added = 0;
    for (const srv of servers) {
      const u = srv?.directUrl || srv?.embedUrl || srv?.url;
      if (!u || seenUrls.has(u)) continue;
      seenUrls.add(u);
      mergedServers.push(srv);
      added++;
    }
    if (added > 0 && !sources.includes(source)) sources.push(source);
  }
  return { servers: mergedServers, sources };
}

module.exports = {
  normalizeIdentity,
  sameContent,
  titleFromSlug,
  hasEpisode,
  matchesEpisodeIdentity,
  findVerifiedContent,
  findVerifiedServers,
  findAllVerifiedServers,
};
