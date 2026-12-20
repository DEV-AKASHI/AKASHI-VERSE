const test = require('node:test');
const assert = require('node:assert/strict');
const sw = require('../src/utils/resolvers/streamwish.resolver');

test('a player hostname containing stream is still resolved; signed video paths are already direct', async context => {
  const resolved = 'https://cdn.example/real.m3u8?token=abc';
  const extractor = context.mock.method(sw, 'extractStreamwish', async () => resolved);
  const { resolveEmbedUrl } = require('../src/utils/resolvers');
  assert.equal(await resolveEmbedUrl('https://streamwish.example/e/fixture'), resolved);
  assert.equal(extractor.mock.callCount(), 1);
  assert.equal(await resolveEmbedUrl('https://cdn.example/video.mp4?signature=abc'), 'https://cdn.example/video.mp4?signature=abc');
  assert.equal(extractor.mock.callCount(), 1);
});
