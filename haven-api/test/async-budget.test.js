const test = require('node:test');
const assert = require('node:assert/strict');
const { withTimeout, collectReady } = require('../src/utils/async-budget');
const { findAnimeDetail, normalizeAnimeDetail } = require('../src/services/anime-detail');

test('returns working mirrors even if another never settles', async () => {
  const value = { directUrl: 'https://cdn.example/video.mp4' };
  const result = await collectReady([Promise.resolve(value), new Promise(() => {})], { timeoutMs: 100, graceMs: 5 });
  assert.deepEqual(result, [value]);
});

test('finishes when all mirrors fail or deadline expires', async () => {
  assert.deepEqual(await collectReady([Promise.reject(new Error('dead')), Promise.resolve(null)]), []);
  assert.deepEqual(await collectReady([new Promise(() => {})], { timeoutMs: 5 }), []);
  assert.equal(await withTimeout(new Promise(() => {}), 5, 'fallback'), 'fallback');
  assert.equal(await withTimeout(Promise.resolve('ok'), 10000, null), 'ok');
});

test('anime metadata preserves real seasons and never invents a year', () => {
  const detail = normalizeAnimeDetail({ data: { title: 'Demo', seasons: [
    { number: 1, episodes: [{ number: 1 }] }, { number: 2, episodes: [{ number: 1 }] },
  ] } }, 'demo');
  assert.equal(detail.year, null);
  assert.deepEqual(detail.seasons.map(s => s.number), [1, 2]);
  assert.equal(detail.seasons[1].episodes[0].season, 2);
});

test('anime fallback uses the matching provider slug, not a similar sequel', async () => {
  const calls = [];
  const service = {
    searchAnime: async () => ({ data: { results: [
      { title: 'Demo Second Season', slug: 'wrong' }, { title: 'Demo', slug: 'provider-specific-slug' },
    ] } }),
    getAnimeInfo: async slug => { calls.push(slug); return { data: { title: 'Demo', episodes: [{ number: 1 }] } }; },
  };
  const result = await findAnimeDetail('demo', [{ name: 'jkanime', service }]);
  assert.equal(result.source, 'jkanime');
  assert.equal(result.data.slug, 'provider-specific-slug');
  assert.deepEqual(calls, ['provider-specific-slug']);
  assert.equal(await findAnimeDetail('unknown', [{ name: 'jkanime', service }]), null);
});
