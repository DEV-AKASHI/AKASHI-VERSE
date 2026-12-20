const test = require('node:test');
const assert = require('node:assert/strict');
const { seasonNumber, normalizeAnimeDetail, enrichAnimeSeasons } = require('../src/services/anime-detail');

test('normalization recovers the release year from provider dates and keeps actual season parts', () => {
  const data = normalizeAnimeDetail({ title: 'Slime 2nd Season Part 2', startDate: 'Jul 6, 2021 to Sep 21, 2021',
    episodes: [{ number: 1 }, { number: 2 }] }, 'slime-2-part-2');
  assert.equal(data.year, '2021');
  assert.equal(data.seasons[0].number, 2);
  assert.equal(data.seasons[0].part, 2);
});

test('season discovery keeps all confirmed parts and waits for slower season results', async () => {
  const rows = [
    { title: 'Slime 2nd Season', slug: 'slime-2' },
    { title: 'Slime 2nd Season Part 2', slug: 'slime-2-part-2' },
    { title: 'Slime 3rd Season', slug: 'slime-3' },
    { title: 'Slime Movie', slug: 'slime-movie' },
    { title: 'Other Slime', slug: 'other-slime' },
  ];
  const service = { searchAnime: async () => ({ data: { results: rows } }),
    getAnimeInfo: async slug => {
      if (slug === 'slime-3') await new Promise(resolve => setTimeout(resolve, 1000));
      return { title: rows.find(row => row.slug === slug).title, episodes: [{ number: 1 }] };
    } };
  const result = await enrichAnimeSeasons({ title: 'Slime', episodes: [{ number: 1 }] }, 'slime', service, 'jkanime');
  assert.deepEqual(result.seasons.map(season => [season.number, season.part || 1, season.slug]),
    [[1, 1, 'slime'], [2, 1, 'slime-2'], [2, 2, 'slime-2-part-2'], [3, 1, 'slime-3']]);
});

test('an explicitly named second season is not relabeled season one', () => {
  assert.equal(seasonNumber('Slime 2nd Season'), 2);
  assert.equal(seasonNumber('Temporada 3'), 3);
  const detail = normalizeAnimeDetail({ title: 'Slime 2nd Season', episodes: [{ number: 1 }] }, 'slime-2');
  assert.equal(detail.seasons[0].number, 2);
  assert.equal(detail.seasons[0].episodes[0].season, 2);
});

test('related seasons keep their own playback slug and specials are not merged', async () => {
  const info = { title: 'Slime 2nd Season', episodes: [{ number: 1 }], seasons: [
    { title: 'Slime', slug: 'slime' }, { title: 'Slime OVA', slug: 'slime-ova' },
    { title: 'Other Anime', slug: 'other' },
  ] };
  const calls = [];
  const service = { getAnimeInfo: async slug => { calls.push(slug); return { title: 'Slime', episodes: [{ number: 1 }, { number: 2 }] }; } };
  const detail = await enrichAnimeSeasons(info, 'slime-2', service, 'jkanime');
  assert.deepEqual(detail.seasons.map(s => s.number), [1, 2]);
  assert.equal(detail.seasons[0].slug, 'slime');
  assert.equal(detail.seasons[1].slug, 'slime-2');
  assert.deepEqual(calls, ['slime']);
});
