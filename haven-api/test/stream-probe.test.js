const test = require('node:test');
const assert = require('node:assert/strict');
const { probeStream } = require('../src/utils/stream-probe');

test('a successful HTML response and an empty video are not accepted as streams', async () => {
  assert.equal(await probeStream('https://example.test/video.mp4', { fetchImpl: async () => new Response('<html>Unavailable</html>') }), null);
  assert.equal(await probeStream('https://example.test/video.mp4', { fetchImpl: async () => new Response('') }), null);
});

test('HLS checks the highest variant and a real segment, preserving stream headers', async () => {
  const calls = [];
  const fixtures = {
    'https://example.test/master.m3u8': '#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=2000,RESOLUTION=1280x720\n720.m3u8\n#EXT-X-STREAM-INF:BANDWIDTH=8000,RESOLUTION=3840x2160\n2160.m3u8',
    'https://example.test/2160.m3u8': '#EXTM3U\n#EXTINF:6,\nsegment.ts',
    'https://example.test/segment.ts': Buffer.from([0x47, 1, 2, 3]),
  };
  const fetchImpl = async (url, options) => {
    calls.push(url); assert.equal(options.headers.Referer, 'https://player.test/');
    return new Response(fixtures[url] || '', { status: fixtures[url] ? 200 : 404 });
  };
  const result = await probeStream('https://example.test/master.m3u8', { fetchImpl, headers: { Referer: 'https://player.test/' } });
  assert.equal(result.maxHeight, 2160);
  assert.deepEqual(calls, ['https://example.test/master.m3u8', 'https://example.test/2160.m3u8', 'https://example.test/segment.ts']);
});

test('a playlist with dead segments is not advertised as a healthy source', async () => {
  const fetchImpl = async url => url.endsWith('.m3u8') ? new Response('#EXTM3U\n#EXTINF:6,\ndead.ts') : new Response('', { status: 404 });
  assert.equal(await probeStream('https://example.test/master.m3u8', { fetchImpl }), null);
});

test('clear DASH probes a media segment and rejects manifests requiring a DRM license', async () => {
  const bytes = Buffer.from([0, 0, 0, 12, ...Buffer.from('moof')]);
  const manifest = '<MPD><Representation id="video1" height="1080"/><SegmentTemplate media="$RepresentationID$-$Number$.m4s" startNumber="1"/></MPD>';
  const calls = [];
  const fetchImpl = async url => { calls.push(url); return new Response(url.endsWith('.mpd') ? manifest : bytes); };
  assert.equal((await probeStream('https://example.test/video.mpd', { fetchImpl }))?.maxHeight, 1080);
  assert.equal(calls[1], 'https://example.test/video1-1.m4s');
  assert.equal(await probeStream('https://example.test/video.mpd', { fetchImpl: async () => new Response('<MPD><ContentProtection/></MPD>') }), null);
});

test('live HLS probe rejects ended VOD playlists and unreachable AES-128 keys', async () => {
  const endedFetch = async url => url.endsWith('.m3u8')
    ? new Response('#EXTM3U\n#EXTINF:6,\nseg.ts\n#EXT-X-ENDLIST')
    : new Response(Buffer.from([0x47, 1, 2, 3]));
  assert.equal(await probeStream('https://example.test/live.m3u8', { fetchImpl: endedFetch, live: true }), null);
  assert.equal((await probeStream('https://example.test/vod.m3u8', { fetchImpl: endedFetch, live: false }))?.playable, true);

  const lockedKeyFetch = async url => {
    if (url.endsWith('.m3u8')) return new Response('#EXTM3U\n#EXT-X-KEY:METHOD=AES-128,URI="https://keys.example/k.key"\n#EXTINF:6,\nseg.ts');
    if (url.endsWith('.key')) return new Response('Forbidden', { status: 403 });
    return new Response(Buffer.from([0x47, 1, 2, 3]));
  };
  assert.equal(await probeStream('https://example.test/espn.m3u8', { fetchImpl: lockedKeyFetch, live: true }), null);
});
