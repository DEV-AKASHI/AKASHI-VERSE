const cheerio = require('cheerio');
const { fetchHtml, isAdvertisementUrl } = require('../utils/http');
const { normalizeIdentity } = require('./verified-content');
const BASE = 'https://animegratis.net';
const cache = new Map();

function safeUrl(value, base = BASE) {
  try {
    const url = new URL(value, base);
    return ['http:', 'https:'].includes(url.protocol) ? url.href : null;
  } catch { return null; }
}

function structured($) {
  const values = [];
  const collect = value => {
    if (Array.isArray(value)) value.forEach(collect);
    else if (value && typeof value === 'object') {
      values.push(value);
      if (value['@graph']) collect(value['@graph']);
    }
  };
  $('script[type="application/ld+json"]').each((_, node) => {
    try { collect(JSON.parse($(node).text())); } catch { /* Optional metadata. */ }
  });
  return values;
}

function parseCatalog(html) {
  const $ = cheerio.load(html);
  const items = [];
  $('main a[href]').each((_, node) => {
    const link = $(node);
    const url = safeUrl(link.attr('href'));
    const parts = url && new URL(url).pathname.split('/').filter(Boolean);
    const image = link.find('img').first();
    if (!parts || parts.length !== 2 || parts[0] !== 'anime' || new URL(url).hostname !== 'animegratis.net' || !image.length) return;
    const title = link.find('.home-anime-title, h3, h2').first().text().trim() || image.attr('alt')?.trim();
    const poster = safeUrl(image.attr('src') || image.attr('data-src'));
    if (!title || !poster) return;
    items.push({ id: parts[1], slug: parts[1], title, poster, type: 'anime', provider: 'animegratis' });
  });
  return [...new Map(items.map(item => [item.slug, item])).values()];
}

function parseEpisode(html, { title, episode } = {}) {
  const $ = cheerio.load(html);
  const identity = $('#ep-watched-btn[data-episode]').first();
  const actualEpisode = Number(identity.attr('data-episode'));
  const actualTitle = identity.attr('data-content-title') || '';
  if (episode != null && actualEpisode !== Number(episode)) throw Error('El proveedor devolvió otro episodio');
  if (title && normalizeIdentity(title) !== normalizeIdentity(actualTitle)) throw Error('El proveedor devolvió otro anime');
  let player, episodeList;
  try { player = JSON.parse($('#player-ui-data').text()); } catch { throw Error('No hay configuración de reproducción'); }
  try { episodeList = JSON.parse($('#episode-list-data').text()); } catch { episodeList = null; }
  const links = [];
  for (const [language, groups] of Object.entries(player.groups || {})) {
    for (const group of Array.isArray(groups) ? groups : []) {
      for (const source of group.players || []) {
        const url = safeUrl(source.url);
        if (!url || isAdvertisementUrl(url) || source.name?.toLowerCase() === 'mega') continue;
        links.push({ server: source.label || source.name || 'Servidor', url,
          language: language === 'lat' ? 'Latino' : language === 'cast' ? 'Castellano' : 'Subtitulado' });
      }
    }
  }
  return { title: actualTitle, episode: actualEpisode, links: [...new Map(links.map(link => [link.url, link])).values()],
    episodeList, providerSlug: identity.attr('data-anime-slug') };
}

function parseDetail(html, slug) {
  const $ = cheerio.load(html);
  const meta = structured($).find(value => value['@type'] === 'TVSeries' || value['@type'] === 'Movie') || {};
  const title = $('main h1').first().text().trim();
  if (!title) throw Error('Anime no encontrado');
  const providerSlug = $('#watchlist-btn').attr('data-anime-slug');
  if (!providerSlug) throw Error('El proveedor no identifica el anime');
  const episodes = [];
  $('main a[href*="/episodio-"]').each((_, node) => {
    const url = safeUrl($(node).attr('href'));
    if (!url) return;
    const path = new URL(url).pathname;
    const match = path.match(/\/anime\/([^/]+)\/episodio-(\d+)\/?$/);
    if (!match || match[1] !== providerSlug) return;
    const number = Number(match[2]);
    episodes.push({ number, title: 'Episodio ' + number, url,
      thumbnail: safeUrl($(node).find('img').first().attr('src')) });
  });
  const genres = [];
  $('main a[href^="/directorio/genero/"]').each((_, node) => {
    const name = $(node).text().trim();
    if (name && !genres.some(genre => genre.name === name)) genres.push({ name, slug: $(node).attr('href').split('/').filter(Boolean).pop() });
  });
  const date = String(meta.datePublished || meta.startDate || '');
  return { slug, title, type: 'anime', provider: 'animegratis', providerSlug,
    poster: safeUrl($('main img[fetchpriority="high"][width="220"]').attr('src') || meta.image),
    synopsis: $('#anime-synopsis-text').text().trim(), genres,
    year: date.match(/\b(?:19|20)\d{2}\b/)?.[0] || null,
    trailer: safeUrl($('main button[data-trailer]').attr('data-trailer')),
    episodes: [...new Map(episodes.map(value => [value.number, value])).values()].sort((a, b) => a.number - b.number),
    totalEpisodes: Number($('#episodes-grid').attr('data-total-episodes') || meta.numberOfEpisodes || 0) };
}

async function getAnimeInfo(slug) {
  const key = String(slug).split('/').filter(Boolean).pop();
  if (!key || !/^[a-z0-9-]+$/i.test(key)) throw Error('Identificador de anime inválido');
  const stored = cache.get(key);
  if (stored && Date.now() - stored.at < 5 * 60 * 1000) return { data: stored.data };
  const data = parseDetail(await fetchHtml(BASE + '/anime/' + key), key);
  if (data.totalEpisodes > data.episodes.length && data.episodes[0]) {
    const first = parseEpisode(await fetchHtml(data.episodes[0].url), { title: data.title, episode: data.episodes[0].number });
    if (first.episodeList?.slug === data.providerSlug && Array.isArray(first.episodeList.numbers)) {
      // Episode numbers come from the provider's complete episode-list-data, not guessed ranges.
      data.episodes = [...new Set(first.episodeList.numbers.filter(number => Number.isInteger(number) && number > 0))]
        .sort((a, b) => a - b).map(number => ({ number, title: 'Episodio ' + number,
          url: BASE + '/anime/' + data.providerSlug + '/episodio-' + number }));
    }
  }
  cache.set(key, { at: Date.now(), data });
  if (cache.size > 100) cache.delete(cache.keys().next().value);
  return { data };
}

async function getEpisodeLinksFor(slug, episode) {
  const { data } = await getAnimeInfo(slug);
  const selected = data.episodes.find(item => item.number === Number(episode));
  if (!selected) throw Error('Este episodio no está declarado por el proveedor');
  const result = parseEpisode(await fetchHtml(selected.url), { title: data.title, episode });
  return { data: { links: result.links.map(link => ({ ...link, parentUrl: selected.url })) } };
}

function directoryItems(result) {
  return (result.animes || []).filter(item => item.sl && item.t).map(item => ({
    id: item.sl + '-anime', slug: item.sl + '-anime', title: item.t, poster: safeUrl(item.im),
    year: Number(item.yr) || null, rating: item.sc ?? null, type: 'anime', provider: 'animegratis',
  }));
}

async function searchAnime(query) {
  const url = new URL('/api/animes/directory', BASE);
  url.searchParams.set('page', '1'); url.searchParams.set('limit', '12'); url.searchParams.set('q', query);
  const result = JSON.parse(await fetchHtml(url.href));
  return { data: directoryItems(result) };
}

async function getCatalog({ page = 1 } = {}) {
  const url = new URL('/api/animes/directory', BASE);
  url.searchParams.set('page', String(page)); url.searchParams.set('limit', '24');
  const result = JSON.parse(await fetchHtml(url.href));
  return { data: { results: directoryItems(result), hasNextPage: Number(result.page) < Number(result.totalPages) } };
}

module.exports = { getAnimeInfo, getEpisodeLinksFor, searchAnime, getCatalog, parseCatalog, parseDetail, parseEpisode };
