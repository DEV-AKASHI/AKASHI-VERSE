const test = require('node:test');
const assert = require('node:assert/strict');
const { isLikelyVideoUrl } = require('../src/utils/http');

test('an advertisement video cannot be captured as the requested movie', () => {
  assert.equal(isLikelyVideoUrl('https://ads.doubleclick.net/video.mp4?token=1'), false);
  assert.equal(isLikelyVideoUrl('https://cdn.example/ads/preroll.mp4'), false);
  assert.equal(isLikelyVideoUrl('https://cdn.example/content/roads.mp4?token=1'), true);
  assert.equal(isLikelyVideoUrl('https://cdn.example/hls/movie/master.m3u8?signature=1'), true);
});
