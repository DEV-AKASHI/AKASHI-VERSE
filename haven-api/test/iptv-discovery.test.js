const test = require('node:test');
const assert = require('node:assert/strict');
const { parsePlaylist, discoverPlaylists } = require('../src/services/iptv-discovery');

test('playlist imports preserve channel identity, category and best variant', () => {
  const m3u = '#EXTM3U\n#EXTINF:-1 tvg-id="once.mx" tvg-logo="https://img.example/once.png" group-title="Education",Canal Once (720p)\nhttps://cdn.example/once-720.m3u8\n#EXTINF:-1 tvg-id="once.mx" group-title="Education",Canal Once (1080p)\nhttps://cdn.example/once-1080.m3u8\n#EXTINF:-1 tvg-id="bad" group-title="News",Invalid\njavascript:bad\n';
  const channels = parsePlaylist(m3u);
  assert.equal(channels.length, 1);
  assert.equal(channels[0].name, 'Canal Once');
  assert.equal(channels[0].category, 'Educación');
  assert.equal(channels[0].quality, '1080p');
  assert.equal(channels[0].url, 'https://cdn.example/once-1080.m3u8');
  assert.equal(channels[0].logo, 'https://img.example/once.png');
});

test('one unavailable playlist cannot remove channels from the other', async () => {
  const result = await discoverPlaylists(['https://a.example/list.m3u', 'https://b.example/list.m3u'], {
    fetchText: async url => { if (url.includes('a.example')) throw new Error('offline');
      return '#EXTM3U\n#EXTINF:-1 tvg-id="news.mx" group-title="News",Public news\nhttps://cdn.example/news.m3u8\n'; },
  });
  assert.equal(result.length, 1);
  assert.equal(result[0].category, 'Noticias');
});

test('playlist imports skip geo-blocked/not-24-7 labels and prefer HTTPS domain CDN over raw IP relay', () => {
  const m3u = [
    '#EXTM3U',
    '#EXTINF:-1 tvg-id="espn.mx" group-title="Sports",ESPN [Geo-blocked]',
    'https://blocked.example/espn.m3u8',
    '#EXTINF:-1 tvg-id="sports.mx" group-title="Sports",Deportes (1080p)',
    'http://190.83.2.182:8090/play/a01/index.m3u8',
    '#EXTINF:-1 tvg-id="sports.mx" group-title="Sports",Deportes (720p)',
    'https://cdn.example/deportes-720.m3u8',
  ].join('\n');
  const channels = parsePlaylist(m3u);
  assert.equal(channels.length, 1);
  assert.equal(channels[0].url, 'https://cdn.example/deportes-720.m3u8');
  assert.equal(channels[0].alternatives.length, 1);
});
