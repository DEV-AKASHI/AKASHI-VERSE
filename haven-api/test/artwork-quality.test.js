const test = require('node:test');
const assert = require('node:assert/strict');
const { upgradePosterUrl, normalizeArtworkTree } = require('../src/utils/image-hd');

test('PelisPlus poster thumbnails upgrade to the available original on the same host', () => {
  assert.equal(upgradePosterUrl('https://www.pelisplushd.la/poster/fiel-al-amor-thumb.jpg?x=a%2Fb'),
    'https://www.pelisplushd.la/poster/fiel-al-amor.jpg?x=a%2Fb');
});

test('all reduced TMDB variants request original artwork and preserve query encoding', () => {
  for (const size of ['w185', 'w500', 'w780', 'w1280', 'original']) {
    assert.equal(upgradePosterUrl(`https://image.tmdb.org/t/p/${size}/art.jpg?key=a%2Fb`),
      'https://image.tmdb.org/t/p/original/art.jpg?key=a%2Fb');
  }
});

test('known original artwork stays original and larger images are never downgraded', () => {
  assert.equal(upgradePosterUrl('https://static.tvmaze.com/uploads/images/medium_portrait/1/2.jpg'),
    'https://static.tvmaze.com/uploads/images/original_untouched/1/2.jpg');
  assert.equal(upgradePosterUrl('https://is1.mzstatic.com/art/100x100bb.jpg'),
    'https://is1.mzstatic.com/art/2000x2000bb.jpg');
  const large = 'https://is1.mzstatic.com/art/4000x4000bb.jpg';
  assert.equal(upgradePosterUrl(large), large);
});

test('unknown hosts and signed provider URLs keep their exact URL', () => {
  for (const url of ['https://cdn.example/art.jpg?token=abc%2Fdef&width=100',
    'https://image.tmdb.org.evil.example/t/p/w185/art.jpg']) assert.equal(upgradePosterUrl(url), url);
});

test('normalization reaches episodes and aliases without mutating cache or replacing separate artwork', () => {
  const poster = 'https://image.tmdb.org/t/p/w185/poster.jpg';
  const backdrop = 'https://image.tmdb.org/t/p/w500/backdrop.jpg';
  const input = { data: { poster, posterUrl: backdrop, seasons: [{ episodes: [{ thumbnailUrl: backdrop }] }] } };
  const result = normalizeArtworkTree(input);
  assert.equal(input.data.poster, poster);
  assert.equal(result.data.poster, poster.replace('w185', 'original'));
  assert.equal(result.data.posterUrl, backdrop.replace('w500', 'original'));
  assert.equal(result.data.seasons[0].episodes[0].thumbnailUrl, backdrop.replace('w500', 'original'));
});
