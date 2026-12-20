const axios = require('axios');

const categories = { news: 'Noticias', sports: 'Deportes', education: 'Educación', culture: 'Cultura',
  kids: 'Infantil', animation: 'Infantil', movies: 'Películas', entertainment: 'Entretenimiento',
  music: 'Música', documentary: 'Documentales', general: 'General', science: 'Ciencia', outdoor: 'Naturaleza' };
const height = name => Number(name.match(/\b(2160|1440|1080|720|576|480|360)p\b/i)?.[1] || (/\b4k\b/i.test(name) ? 2160 : 0));
const httpUrl = value => { try { return ['http:', 'https:'].includes(new URL(value).protocol); } catch { return false; } };
const isRawIpUrl = value => { try { return /^\d{1,3}(?:\.\d{1,3}){3}$/.test(new URL(value).hostname); } catch { return false; } };
const streamReliabilityScore = value => {
  if (!httpUrl(value)) return -10;
  if (isRawIpUrl(value)) return value.startsWith('https://') ? -1 : -3;
  return value.startsWith('https://') ? 3 : 1;
};

function parsePlaylist(text) {
  if (typeof text !== 'string' || !text.replace(/^\uFEFF/, '').trimStart().startsWith('#EXTM3U')) return [];
  const channels = new Map();
  let entry = null;
  for (const raw of text.split(/\r?\n/)) {
    const line = raw.trim();
    if (line.startsWith('#EXTINF:')) {
      let quoted = false, separator = -1;
      for (let i = 8; i < line.length; i++) { if (line[i] === '"') quoted = !quoted;
        if (line[i] === ',' && !quoted) { separator = i; break; } }
      if (separator < 0) { entry = null; continue; }
      const attributes = Object.fromEntries([...line.slice(0, separator).matchAll(/([\w-]+)="([^"]*)"/g)].map(match => [match[1], match[2]]));
      const label = line.slice(separator + 1).trim();
      if (/\[(?:geo-blocked|not 24\/7)\]/i.test(label)) { entry = null; continue; }
      const name = label.replace(/\s*[\[(](?:\d{3,4}p|4k|geo-blocked|not 24\/7)[\])]/gi, '').trim();
      const identity = attributes['tvg-id'] || name.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, '-');
      const group = attributes['group-title']?.split(';')[0].toLowerCase();
      entry = { id: 'iptv-' + identity, name, logo: httpUrl(attributes['tvg-logo']) ? attributes['tvg-logo'] : null,
        category: categories[group] || 'General', quality: height(label) ? height(label) + 'p' : null, headers: {} };
    } else if (line.startsWith('#EXTVLCOPT:') && entry) {
      const option = line.slice(11).match(/^(http-referrer|http-user-agent)=(.+)$/);
      if (option && !/[\r\n]/.test(option[2])) entry.headers[option[1] === 'http-referrer' ? 'Referer' : 'User-Agent'] = option[2];
    } else if (line && !line.startsWith('#') && entry) {
      if (httpUrl(line) && entry.name) {
        const channel = { ...entry, url: line, type: /\.mp4(?:\?|$)/i.test(line) ? 'mp4' : 'm3u8' };
        const previous = channels.get(channel.id);
        if (!previous) channels.set(channel.id, channel);
        else if (previous.url !== channel.url) {
          const scoreDiff = streamReliabilityScore(channel.url) - streamReliabilityScore(previous.url);
          const best = scoreDiff > 0 || (scoreDiff === 0 && height(channel.quality || '') > height(previous.quality || '')) ? channel : previous;
          const other = best === channel ? previous : channel;
          channels.set(channel.id, { ...best, logo: best.logo || other.logo,
            alternatives: [...(previous.alternatives || []), { url: other.url, quality: other.quality, headers: other.headers }] });
        }
      }
      entry = null;
    }
  }
  return [...channels.values()];
}

async function discoverPlaylists(urls, { fetchText = async url => (await axios.get(url, {
  timeout: 4500, responseType: 'text', maxContentLength: 3 * 1024 * 1024,
})).data, maxChannels = 240 } = {}) {
  const results = await Promise.allSettled(urls.filter(httpUrl).slice(0, 4).map(async url => parsePlaylist(await fetchText(url))));
  const channels = new Map();
  // Alternate countries so a large first list cannot hide every channel from the next one.
  const lists = results.filter(result => result.status === 'fulfilled').map(result => result.value);
  const length = Math.max(0, ...lists.map(list => list.length));
  for (let i = 0; i < length && channels.size < maxChannels; i++) {
    for (const list of lists) { const channel = list[i]; if (channel && !channels.has(channel.id)) channels.set(channel.id, channel);
      if (channels.size >= maxChannels) break; }
  }
  return [...channels.values()];
}

const DEFAULT_PUBLIC_PLAYLISTS = [
  'https://www.tdtchannels.com/lists/tv.m3u8',
];

let cached = [], cachedAt = 0, pending;
async function getLiveChannels() {
  const configured = (process.env.IPTV_PLAYLIST_URLS || '').split(',').map(value => value.trim()).filter(Boolean);
  const urls = [...new Set([...configured, ...DEFAULT_PUBLIC_PLAYLISTS])];
  if (!urls.length) return [];
  if (cached.length && Date.now() - cachedAt < 60 * 60 * 1000) return cached;
  if (!pending) pending = discoverPlaylists(urls, { maxChannels: Math.max(1, Math.min(400, Number(process.env.IPTV_MAX_CHANNELS) || 260)) })
    .then(result => { if (result.length) { cached = result; cachedAt = Date.now(); } return cached; })
    .finally(() => { pending = null; });
  return pending;
}
module.exports = { parsePlaylist, discoverPlaylists, getLiveChannels, isRawIpUrl, streamReliabilityScore };
