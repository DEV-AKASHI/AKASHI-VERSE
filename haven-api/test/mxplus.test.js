const test = require('node:test');
const assert = require('node:assert/strict');
const { parseListing, parseChannel } = require('../src/services/mxplus.service');

test('MXPlus keeps a channel detail URL separate from its native playback source', () => {
  const html = '<main><div class="page-channels"><h4>TV Pública Nacional</h4><div class="channel-card-page"><div class="channel-bg-page"><a><img alt="Canal 14" src="/logo.png"></a></div><div class="channels-btn vivo"><a href="/television/canal-14">En vivo</a></div></div></div></main>';
  const listing = parseListing(html);
  assert.equal(listing.length, 1);
  assert.equal(listing[0].url, undefined);
  assert.equal(listing[0].detailUrl, 'https://mxplus.tv/television/canal-14');
  const player = '<h1 id="canal-titulo">Canal 14</h1><script>var source = { hls: "https://cdn.example/master.m3u8" }; new bitmovin.player.Player();</script>';
  const channel = parseChannel(player, listing[0]);
  assert.equal(channel.url, 'https://cdn.example/master.m3u8');
  assert.equal(channel.id, 'mxplus-canal-14');
});

test('a missing player or a different broadcaster cannot become a fake playable channel', () => {
  assert.equal(parseChannel('<h1 id="canal-titulo">Canal 14</h1>', { name: 'Canal 14' }), null);
  const wrong = '<h1 id="canal-titulo">Otro canal</h1><script>var source = { hls: "https://cdn.example/live.m3u8" }; bitmovin.player.Player();</script>';
  assert.equal(parseChannel(wrong, { name: 'Canal 14' }), null);
});
