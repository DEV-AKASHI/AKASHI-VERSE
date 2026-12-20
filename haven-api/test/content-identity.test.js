const test = require('node:test');
const assert = require('node:assert/strict');
const { sameContent, hasEpisode, findVerifiedContent, findVerifiedServers } = require('../src/services/verified-content');
const { matchesEpisodeIdentity } = require('../src/services/verified-content');

test('an episode page cannot substitute another show or another episode', () => {
  const info = { title: 'Fiel al amor', type: 'series' };
  const request = { season: 1, episode: 1 };
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Fiel al amor 1x1' }), true);
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Otro contenido 1x1' }), false);
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Fiel al amor 2x1' }), false);
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Fiel al amor: Temporada 1, Capitulo 1 - Episode 1' }), true);
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Fiel al amor: Temporada 2, Capitulo 1 - Episode 1' }), false);
  assert.equal(matchesEpisodeIdentity(info, request, { title: 'Otra serie: Temporada 1, Capitulo 1 - Episode 1' }), false);
});

test('identity rejects remakes, sequels, wrong types and different seasons', () => {
  const expected = { title: 'Demo', type: 'movie', year: 2023 };
  assert.equal(sameContent(expected, { ...expected, year: 1998 }), false);
  assert.equal(sameContent(expected, { ...expected, title: 'Demo 2' }), false);
  assert.equal(sameContent(expected, { ...expected, type: 'series' }), false);
  assert.equal(sameContent({ title: 'Slime 2nd Season', type: 'anime' }, { title: 'Slime', type: 'anime' }), false);
  assert.equal(sameContent({ title: 'Amor', type: 'series' }, { title: 'Amór', type: 'serie' }), true);
});

test('provider-local numeric IDs are never sent to another provider', async () => {
  const calls = [];
  const services = {
    first: { getContentInfo: async () => { throw Error('offline'); } },
    second: { searchContent: async () => [{ slug: 'own-531', title: 'Correct Movie', type: 'movie', year: 2023 }],
      getContentInfo: async slug => { calls.push(slug); return { title: 'Correct Movie', type: 'movie', year: 2023 }; } },
  };
  const found = await findVerifiedContent({ slug: '123', provider: 'first', title: 'Correct Movie', type: 'movie', year: 2023 }, services);
  assert.equal(found.slug, 'own-531');
  assert.deepEqual(calls, ['own-531']);
  assert.equal(await findVerifiedContent({ slug: '123', provider: 'first', type: 'movie' }, services), null);
});

test('episode fallback refuses a missing season even if episode numbers overlap', async () => {
  const detail = { title: 'Correct Show', type: 'series', seasons: [{ number: 1, episodes: [{ number: 1, season: 1 }] }] };
  assert.equal(hasEpisode(detail, 2, 1), false);
  let episodeCalls = 0;
  const services = { first: { getContentInfo: async () => detail,
    getEpisodeServers: async () => { episodeCalls++; return { servers: [{ directUrl: 'https://example.test/wrong.mp4' }] }; } } };
  assert.equal(await findVerifiedServers({ slug: 'correct', provider: 'first', type: 'series', season: 2, episode: 1 }, services), null);
  assert.equal(episodeCalls, 0);
});
