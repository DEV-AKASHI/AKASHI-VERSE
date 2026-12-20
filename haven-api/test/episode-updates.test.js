const test = require('node:test');
const assert = require('node:assert/strict');
const service = require('../src/services/jkanime.service');

function card(slug, number, badge = number, title = 'Fixture Anime') {
  return '<div class="dir1"><div class="card"><a href="https://jkanime.net/' + slug + '/' + number + '/">' +
    '<div class="badges-top"><span class="badge-primary">Ep ' + badge + '</span></div>' +
    '<div class="d-thumb"><img class="card-img-top" data-animepic="https://cdn.example/original.jpg"></div>' +
    '<h5 class="card-title">' + title + '</h5></a></div></div>';
}

test('episode updates preserve feed order and ignore catalog cards, duplicates and inconsistent episodes', () => {
  const html = card('recommended', 40) + '<div id="animes"><div class="row">' +
    card('first-show', 5, 5, 'First Show 2nd Season') + card('second-show', 1000) +
    card('first-show', 5) + card('mismatch', 7, 8) + '</div></div>';
  const rows = service.parseLatestEpisodes(html);
  assert.deepEqual(rows.map(row => [row.slug, row.seasonNumber, row.episodeNumber]), [
    ['first-show', 2, 5], ['second-show', 1, 1000],
  ]);
  assert.equal(rows[0].poster, 'https://cdn.example/original.jpg');
  assert.equal(rows[0].provider, 'jkanime');
  assert.equal(rows[0].year, undefined);
});

test('episode updates do not accept another hostname posing as the provider', () => {
  const html = '<div id="animes"><div class="row">' + card('show', 1).replace('jkanime.net/', 'wrong.example/') + '</div></div>';
  assert.deepEqual(service.parseLatestEpisodes(html), []);
});

test('series updates retain their own slug, verify the visible episode and match posters only to the same show', () => {
  const sf = require('../src/services/seriesflix.service');
  const poster = '<article class="TPost"><a href="https://seriesflixhd.digital/serie/own-suffix/"><h2 class="Title">Selected Show</h2>' +
    '<div class="Image"><img src="https://images.example/poster.webp"></div></a></article>';
  const entry = '<li class="TPostMv"><article class="TPost"><a href="https://seriesflixhd.digital/episodio/own-suffix-4x3/">' +
    '<h2 class="Title" data-subtitle="Episodio 4x3">Selected Show</h2></a></article></li>';
  const html = poster + '<main><section><div class="Top"><h2 class="Title">Últimos Episodios</h2></div>' +
    '<ul class="MovieList Episodes">' + entry + entry.replaceAll('4x3', '4x4').replace('Episodio 4x4', 'Episodio 4x8') +
    entry.replace('seriesflixhd.digital/episodio', 'wrong.example/episodio') + '</ul></section></main>';
  const rows = sf.parseLatestEpisodes(html);
  assert.equal(rows.length, 1);
  assert.equal(rows[0].slug, 'own-suffix');
  assert.equal(rows[0].seasonNumber, 4);
  assert.equal(rows[0].episodeNumber, 3);
  assert.equal(rows[0].poster, 'https://images.example/poster.webp');
});

test('the updates endpoint shares requests and retains a working feed when another provider fails', async context => {
  const router = require('../src/routes/content.routes');
  const sf = require('../src/services/seriesflix.service');
  context.mock.method(sf, 'getLatestEpisodes', async () => { throw Error('temporary outage'); });
  context.mock.method(service, 'getLatestEpisodes', async () => {
    await new Promise(resolve => setTimeout(resolve, 5));
    return { items: [{ title: 'Fixture Show', slug: 'fixture', provider: 'jkanime', type: 'anime', episodeNumber: 4, seasonNumber: 1 }] };
  });
  const handler = router.stack.find(layer => layer.route?.path === '/latest-episodes').route.stack[0].handle;
  async function request() {
    let payload, failure;
    const res = { status: () => res, json: data => { payload = data; } };
    await handler({ query: {} }, res, error => { failure = error; });
    assert.equal(failure, undefined);
    return payload;
  }
  const [a, b] = await Promise.all([request(), request()]);
  assert.deepEqual(a, b);
  assert.equal(a.data.items[0].episodeNumber, 4);
  assert.deepEqual(a.data.unavailableProviders, ['seriesflix']);
  await request();
  assert.equal(service.getLatestEpisodes.mock.callCount(), 1);
});
