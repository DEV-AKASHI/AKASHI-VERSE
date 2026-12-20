const cache = new Map();

function rememberResolvedHeaders(url, values) {
  const headers = {};
  const allowed = { referer: 'Referer', origin: 'Origin', 'user-agent': 'User-Agent' };
  for (const [name, value] of Object.entries(values || {})) {
    const canonical = allowed[name.toLowerCase()];
    if (canonical && typeof value === 'string' && !/[\r\n]/.test(value)) headers[canonical] = value;
  }
  cache.set(url, { headers, at: Date.now() });
  if (cache.size > 256) cache.delete(cache.keys().next().value);
}

function getResolvedHeaders(url) {
  const entry = cache.get(url);
  if (!entry || Date.now() - entry.at > 5 * 60 * 1000) { cache.delete(url); return {}; }
  return { ...entry.headers };
}

module.exports = { rememberResolvedHeaders, getResolvedHeaders };
