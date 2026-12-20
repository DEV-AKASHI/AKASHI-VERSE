const test = require('node:test');
const assert = require('node:assert/strict');
const { rememberResolvedHeaders, getResolvedHeaders } = require('../src/utils/resolved-headers');

test('stream sessions retain only the headers needed for native playback', () => {
  rememberResolvedHeaders('https://cdn.example/signed.m3u8', {
    referer: 'https://actual-player.example/', 'user-agent': 'Original-Agent', origin: 'https://actual-player.example',
    cookie: 'do-not-forward', authorization: 'do-not-forward', 'x-inject': 'bad\r\nheader',
  });
  assert.deepEqual(getResolvedHeaders('https://cdn.example/signed.m3u8'), {
    Referer: 'https://actual-player.example/', 'User-Agent': 'Original-Agent', Origin: 'https://actual-player.example',
  });
});
