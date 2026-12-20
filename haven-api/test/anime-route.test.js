const test = require('node:test');
const assert = require('node:assert/strict');
const router = require('../src/routes/content.routes');
const jk = require('../src/services/jkanime.service');
const tio = require('../src/services/tioanime.service');
const pp = require('../src/services/pelisplus.service');

test('an anime requested via pelisplus uses an anime provider and keeps its real seasons', async context => {
  context.mock.method(require('../src/services/animegratis.service'), 'searchAnime', async () => ({ data: [] }));
  context.mock.method(pp, 'getContentInfo', async () => { throw new Error('Movie service must not be called'); });
  context.mock.method(jk, 'searchAnime', async () => ({ data: { results: [{ title: 'Fixture Anime', slug: 'correct-slug' }] } }));
  context.mock.method(tio, 'searchAnime', async () => ({ data: { results: [] } }));
  context.mock.method(jk, 'getAnimeInfo', async () => ({ data: {
    title: 'Fixture Anime', seasons: [{ number: 1, episodes: [{ number: 1 }] }, { number: 2, episodes: [{ number: 1 }] }],
  } }));
  const handler = router.stack.find(layer => layer.route?.path === '/info/*').route.stack[0].handle;
  let response;
  let error;
  const res = { status: () => res, json: data => { response = data; return res; } };
  await handler({ params: { 0: 'fixture-anime' }, query: { type: 'anime', provider: 'pelisplus' } }, res, e => { error = e; });
  assert.equal(error, undefined);
  assert.equal(response.source, 'jkanime');
  assert.equal(response.data.provider, 'jkanime');
  assert.equal(response.data.slug, 'correct-slug');
  assert.equal(response.data.year, null);
  assert.deepEqual(response.data.seasons.map(s => s.number), [1, 2]);
  assert.equal(pp.getContentInfo.mock.callCount(), 0);
});

test('preflight accepts a direct source without sending it through a browser', async context => {
  context.mock.method(globalThis, 'fetch', async () => new Response(Buffer.from([0, 0, 0, 24, ...Buffer.from('ftypisom')]), { headers: { 'content-type': 'video/mp4' } }));
  const handler = router.stack.find(layer => layer.route?.path === '/preflight').route.stack[0].handle;
  let response;
  let error;
  const res = { status: () => res, json: data => { response = data; return res; } };
  await handler({ body: { type: 'movie', servers: [
    { name: 'fixture', directUrl: 'https://cdn.example/fixture.mp4?signature=valid' },
  ] } }, res, e => { error = e; });
  assert.equal(error, undefined);
  assert.equal(response.data.working, 1);
  assert.equal(response.data.servers[0].directUrl, 'https://cdn.example/fixture.mp4?signature=valid');
});
