const test = require('node:test');
const assert = require('node:assert/strict');
const { matchesTrailerIdentity, selectItunesPreview, selectAnimeTrailer } = require('../src/utils/trailer-preview');

test('a preview requires the whole title, correct media type and remake year', () => {
  assert.equal(matchesTrailerIdentity('Tensei shitara Slime Datta Ken', ['Tensei shitara Ken deshita']), false);
  assert.equal(matchesTrailerIdentity('Demo', ['Demo 2']), false);
  assert.equal(matchesTrailerIdentity('Slime 2nd Season', ['Slime']), false);
  const movie = { kind: 'feature-movie', trackName: 'Démó', releaseDate: '2023-01-01', previewUrl: 'https://cdn.example/demo.m4v' };
  assert.equal(selectItunesPreview([movie], 'Demo', 'movie', 2023), movie.previewUrl);
  assert.equal(selectItunesPreview([movie], 'Demo', 'movie', 1998), null);
  assert.equal(selectItunesPreview([movie], 'Demo', 'anime', 2023), null);
  assert.equal(selectItunesPreview([{ ...movie, trackName: 'Unrelated', artistName: 'Demo' }], 'Demo', 'movie', 2023), null);
  assert.equal(selectItunesPreview([{ ...movie, trackName: 'Demo 2' }], 'Demo', 'movie'), null);
});

test('anime lookup skips the first unrelated result and accepts an exact verified alias', () => {
  const wrong = { title: 'Tensei shitara Ken deshita', year: 2022, trailer: { youtube_id: 'wrong000001' } };
  const correct = { title: 'Tensei shitara Slime Datta Ken', titles: [{ title: 'That Time I Got Reincarnated as a Slime' }],
    year: 2018, trailer: { youtube_id: 'right000001' } };
  assert.equal(selectAnimeTrailer([wrong, correct], 'Tensei shitara Slime Datta Ken', 2018), 'https://www.youtube.com/watch?v=right000001');
  assert.equal(selectAnimeTrailer([correct], 'That Time I Got Reincarnated as a Slime', 2018), 'https://www.youtube.com/watch?v=right000001');
  assert.equal(selectAnimeTrailer([correct], 'Tensei shitara Slime Datta Ken 2nd Season'), null);
  assert.equal(selectAnimeTrailer([correct], correct.title, 2021), null);
});

test('TV episode previews match the series collection and its explicit season', () => {
  const row = { kind: 'tv-episode', trackName: 'Pilot', collectionName: 'Demo, Season 2', previewUrl: 'https://cdn.example/demo.m4v' };
  assert.equal(selectItunesPreview([row], 'Demo 2nd Season', 'series'), row.previewUrl);
  assert.equal(selectItunesPreview([row], 'Demo', 'movie'), null);
  assert.equal(selectItunesPreview([row], 'Demo 3rd Season', 'series'), null);
});

test('whole titles retain meaningful words, bracketed titles and every sequel or part', () => {
  for (const [title, other] of [
    ['Sword Art Online', 'Sword Art'], ['Demo Part 2', 'Demo'],
    ['One Two Three Four Five Six Seven Eight Nine Ten', 'One Two Three Four Five Six Seven Eight Nine'],
    ['Demo', 'Demo Returns'], ['Demo', 'Demo, Season 2'],
  ]) assert.equal(matchesTrailerIdentity(title, [other]), false);
  assert.equal(matchesTrailerIdentity('[REC]', ['REC']), true);
  assert.equal(matchesTrailerIdentity('Demo 2nd Season', ['Demo, Season 2 - Uncut']), true);
});

test('year evidence is mandatory when requested and ambiguous remakes never choose the first result', () => {
  const movie = { kind: 'feature-movie', trackName: 'Demo', previewUrl: 'https://cdn.example/demo.m4v' };
  for (const releaseDate of [undefined, 'invalid', '2022-01-01', '2024-01-01']) {
    assert.equal(selectItunesPreview([{ ...movie, releaseDate }], 'Demo', 'movie', 2023), null);
  }
  const remakes = [1998, 2023].map(year => ({ ...movie, releaseDate: `${year}-01-01` }));
  assert.equal(selectItunesPreview(remakes, 'Demo', 'movie'), null);
  assert.equal(selectItunesPreview(remakes, 'Demo', 'movie', 2023), movie.previewUrl);
  assert.equal(selectItunesPreview([{ ...movie, kind: 'tv-episode', collectionName: 'Other', trackName: 'Demo', artistName: 'Demo' }], 'Demo', 'series'), null);
});

test('anime aliases require the same year and a real YouTube video identity', () => {
  const anime = { title: 'Demo', year: 2023, trailer: { youtube_id: 'right000001' } };
  assert.equal(selectAnimeTrailer([{ ...anime, year: null }], 'Demo', 2023), null);
  assert.equal(selectAnimeTrailer([anime, { ...anime, year: 1998 }], 'Demo'), null);
  assert.equal(selectAnimeTrailer([{ ...anime, trailer: { url: 'https://youtube.com.evil.example/watch?v=right000001' } }], 'Demo', 2023), null);
  assert.equal(selectAnimeTrailer([{ ...anime, trailer: { url: 'https://youtu.be/right000001' } }], 'Demo', 2023), 'https://www.youtube.com/watch?v=right000001');
});

test('runtime trailer lookups use the strict JSON selectors rather than the first search result', async context => {
  const axios = require('axios');
  const { resolveTrailerPreview } = require('../src/utils/trailer-preview');
  let animeLookups = 0;
  context.mock.method(axios, 'get', async (url, options) => {
    if (url === 'https://itunes.apple.com/search') {
      if (options.params.term === 'Fixture Anime') return { data: { results: [] } };
      return { data: { results: [
        { kind: 'feature-movie', trackName: 'Fixture Movie Returns', releaseDate: '2023-01-01', previewUrl: 'https://cdn.example/wrong.m4v' },
        { kind: 'feature-movie', trackName: 'Fixture Movie', releaseDate: '1998-01-01', previewUrl: 'https://cdn.example/remake.m4v' },
        { kind: 'feature-movie', trackName: 'Fixture Movie', releaseDate: '2023-01-01', previewUrl: 'https://cdn.example/correct.m4v' },
      ] } };
    }
    assert.equal(url, 'https://api.jikan.moe/v4/anime');
    animeLookups++;
    return { data: { data: [{ title: 'Fixture Anime', year: 1998, trailer: { youtube_id: 'wrong000001' } }] } };
  });
  assert.equal(await resolveTrailerPreview('Fixture Movie', 'movie', 2023), 'https://cdn.example/correct.m4v');
  // No valid identity means no YouTube resolution or process spawn is needed.
  assert.equal(await resolveTrailerPreview('Fixture Anime', 'anime', 2023), null);
  assert.equal(animeLookups, 1);
});
