const test = require('node:test');
const assert = require('node:assert/strict');
const { TvService } = require('../src/services/tv.service');

test('TV discovery adds only sources that deliver media and concurrent requests share validation', async () => {
  let checks = 0;
  const service = new TvService({
    sourceChannels: [{ id: 'old', name: 'Existing', url: 'https://example.test/old.m3u8' }],
    discover: async () => [{ id: 'new', name: 'New channel', url: 'https://example.test/new.m3u8' },
      { id: 'dead', name: 'No signal', url: 'https://example.test/dead.m3u8' }],
    probe: async url => { checks++; return { playable: !url.includes('dead') }; },
  });
  const [first, concurrent] = await Promise.all([service.getLiveChannels(), service.getLiveChannels()]);
  assert.deepEqual(first.map(item => item.id).sort(), ['new', 'old']);
  assert.deepEqual(first, concurrent);
  assert.equal(checks, 3);
  await service.getLiveChannels();
  assert.equal(checks, 3);
});

test('a working alternate survives an unavailable high quality signal', async () => {
  const service = new TvService({ sourceChannels: [],
    discover: async () => [{ id: 'channel', name: 'Public TV', quality: '2160p', url: 'https://example.test/dead.m3u8',
      alternatives: [{ url: 'https://example.test/working.m3u8', quality: '1080p' }] }],
    probe: async url => ({ playable: url.includes('working') }),
  });
  const result = await service.getLiveChannels();
  assert.equal(result.length, 1);
  assert.equal(result[0].url, 'https://example.test/working.m3u8');
  assert.equal(result[0].quality, '1080p');
});
