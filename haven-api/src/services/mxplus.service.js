const cheerio = require('cheerio');
const { fetchHtml } = require('../utils/http');
const BASE = 'https://mxplus.tv';

function parseListing(html) {
  const $ = cheerio.load(html);
  const channels = [];
  $('main .page-channels').each((_, group) => {
    const category = $(group).find('h4').first().text().trim();
    $(group).find('.channel-card-page').each((_, card) => {
      const href = $(card).find('.channels-btn.vivo a').first().attr('href');
      const image = $(card).find('.channel-bg-page a img').first();
      if (!href || !image.attr('alt') || !image.attr('src')) return;
      const detailUrl = new URL(href, BASE);
      if (detailUrl.hostname !== 'mxplus.tv' || !detailUrl.pathname.startsWith('/television/')) return;
      channels.push({ id: 'mxplus-' + detailUrl.pathname.split('/').filter(Boolean).pop(),
        name: image.attr('alt').trim(), logo: new URL(image.attr('src'), BASE).href, category, detailUrl: detailUrl.href });
    });
  });
  return [...new Map(channels.map(channel => [channel.id, channel])).values()];
}

function parseChannel(html, listing) {
  const $ = cheerio.load(html);
  const script = $('script:not([src])').toArray().map(el => $(el).text())
    .find(text => text.includes('var source') && text.includes('bitmovin.player.Player'));
  const stream = script?.match(/\bvar\s+source\s*=\s*\{\s*hls\s*:\s*["'](https?:\/\/[^"']+)/)?.[1];
  if (!stream || !/\.m3u8(?:\?|$)/i.test(stream)) return null;
  const title = $('#canal-titulo').text().trim();
  if (title && title.toLowerCase() !== listing.name.toLowerCase()) return null;
  return { id: listing.id, name: listing.name, logo: listing.logo, category: listing.category,
    type: 'm3u8', url: stream.replace(/\\\//g, '/'), headers: {} };
}

let cached = [];
let cachedAt = 0;
let pending;
async function getLiveChannels() {
  if (cached.length && Date.now() - cachedAt < 5 * 60 * 1000) return cached;
  if (pending) return pending;
  pending = (async () => {
    const listing = parseListing(await fetchHtml(BASE + '/television'));
    const result = [];
    let index = 0;
    await Promise.all(Array.from({ length: 3 }, async () => {
      while (index < listing.length) {
        const channel = listing[index++];
        try {
          const parsed = parseChannel(await fetchHtml(channel.detailUrl), channel);
          if (parsed) result.push(parsed);
        } catch { /* One unavailable broadcaster must not hide the rest. */ }
      }
    }));
    if (result.length) { cached = result; cachedAt = Date.now(); }
    return cached;
  })().finally(() => { pending = null; });
  return pending;
}

module.exports = { getLiveChannels, parseListing, parseChannel };
