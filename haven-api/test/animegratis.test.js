const test = require('node:test');
const assert = require('node:assert/strict');
const { parseCatalog, parseDetail, parseEpisode } = require('../src/services/animegratis.service');

test('catalog skips episode links and preserves the provider detail slug', () => {
  const html = '<main><a href="/anime/demo-anime"><img src="/demo.jpg" alt="Demo"><span class="home-anime-title">Demo</span></a><a href="/anime/demo/episodio-1"><img src="/ep.jpg" alt="Episodio"></a></main>';
  assert.deepEqual(parseCatalog(html).map(item => item.slug), ['demo-anime']);
});

test('detail keeps only episode URLs for the selected anime', () => {
  const html = '<main><h1>Demo</h1><button id="watchlist-btn" data-anime-slug="demo"></button><img fetchpriority="high" width="220" src="/demo.jpg"><p id="anime-synopsis-text">Sinopsis</p><div id="episodes-grid" data-total-episodes="2"></div><a href="/anime/demo/episodio-1">1</a><a href="/anime/other/episodio-2">Otro anime</a></main>';
  const data = parseDetail(html, 'demo-anime');
  assert.equal(data.providerSlug, 'demo');
  assert.equal(data.slug, 'demo-anime');
  assert.equal(data.episodes.length, 1);
});

test('episode player identity is checked before exposing servers', () => {
  const config = JSON.stringify({ groups: { ja: [{ players: [{ name: 'HLS', url: 'https://cdn.example/video.m3u8' }, { name: 'MEGA', url: 'https://mega.nz/file/id' }] }] } });
  const html = '<button id="ep-watched-btn" data-episode="2" data-content-title="Demo" data-anime-slug="demo"></button><script id="player-ui-data" type="application/json">' + config + '</script><script id="episode-list-data" type="application/json">{"slug":"demo","numbers":[1,2],"current":2}</script>';
  assert.equal(parseEpisode(html, { title: 'Demo', episode: 2 }).links.length, 1);
  assert.throws(() => parseEpisode(html, { title: 'Other', episode: 2 }), /otro anime/);
  assert.throws(() => parseEpisode(html, { title: 'Demo', episode: 1 }), /otro episodio/);
});
