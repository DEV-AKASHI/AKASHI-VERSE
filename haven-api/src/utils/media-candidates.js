const { isLikelyVideoUrl } = require('./http');

function isAdResource(value) {
  if (typeof value !== 'string') return true;
  try {
    const url = new URL(value);
    return !['http:', 'https:'].includes(url.protocol) ||
      /(?:^|\.)(?:doubleclick\.net|googlesyndication\.com|adsterra\.com|exoclick\.com|popads\.net|adnxs\.com|realsrv\.com|adsrv\.com)$/i.test(url.hostname) ||
      /(?:^|[\/_.-])(?:ads|advertisements?|preroll|pre-roll|midroll|postroll|vast|vpaid|adserver|adstoken)(?:[\/_.-]|$)/i.test(url.pathname) ||
      [...url.searchParams.keys()].some(key => /^(?:vast|vpaid|adtag|ad_tag|adunit|ad_unit|preroll)$/i.test(key));
  } catch { return true; }
}

function chooseMediaCandidate({ configured = [] } = {}) {
  // Network requests alone do not establish that a video belongs to the main player.
  const candidates = [...new Set(configured)].filter(url => isLikelyVideoUrl(url) && !isAdResource(url));
  const rank = url => /(?:2160|4k)/i.test(url) ? 5 : /(?:master|manifest).*\.m3u8|\.mpd(?:\?|$)/i.test(url) ? 4 :
    /1080/.test(url) ? 3 : /720/.test(url) ? 2 : /\.m3u8(?:\?|$)/i.test(url) ? 1 : 0;
  candidates.sort((a, b) => rank(b) - rank(a));
  if (candidates.length > 1 && rank(candidates[0]) === rank(candidates[1])) return null;
  return candidates[0] || null;
}

function uniqueServerCandidates(servers) {
  const unique = new Map();
  for (const server of servers || []) {
    const url = server.directUrl || server.embedUrl || server.url;
    if (!url || isAdResource(url)) continue;
    const key = url + '\n' + (server.parentUrl || server.headers?.Referer || server.headers?.referer || '');
    const previous = unique.get(key);
    if (!previous) unique.set(key, { ...server });
    else if (previous.language !== server.language) previous.language = 'Automático';
  }
  return [...unique.values()];
}
module.exports = { chooseMediaCandidate, isAdResource, uniqueServerCandidates };
