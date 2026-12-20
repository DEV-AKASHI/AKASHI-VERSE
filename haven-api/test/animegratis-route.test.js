const test = require('node:test');
const assert = require('node:assert/strict');
const router = require('../src/routes/content.routes');
const service = require('../src/services/animegratis.service');

test('AnimeGratis detail and episode sources use its own adapter', async context => {
  context.mock.method(service, 'getAnimeInfo', async slug => ({ data: { title: 'Fixture Anime', slug,
    episodes: [{ number: 1 }], genres: ['Drama'] } }));
  context.mock.method(service, 'getEpisodeLinksFor', async (slug, episode) => {
    assert.equal(slug, 'fixture-anime'); assert.equal(episode, 1);
    return { data: { links: [{ server: 'HLS', url: 'https://cdn.example/episode.mp4' }] } };
  });
  context.mock.method(globalThis, 'fetch', async () => new Response(Buffer.from([0, 0, 0, 24, ...Buffer.from('ftypisom')])));
  async function call(path, request) {
    let payload, failure;
    const res = { status: () => res, json: data => { payload = data; return res; } };
    const handler = router.stack.find(layer => layer.route?.path === path).route.stack[0].handle;
    await handler(request, res, error => { failure = error; });
    assert.equal(failure, undefined);
    return payload;
  }
  const detail = await call('/info/*', { params: { 0: 'fixture-anime' }, query: { type: 'anime', provider: 'animegratis' } });
  assert.equal(detail.source, 'animegratis');
  assert.equal(detail.data.seasons[0].episodes.length, 1);
  const playable = await call('/preflight', { body: { slug: 'fixture-anime', type: 'anime', provider: 'animegratis', season: 1, episode: 1 } });
  assert.equal(playable.data.servers[0].directUrl, 'https://cdn.example/episode.mp4');
});
