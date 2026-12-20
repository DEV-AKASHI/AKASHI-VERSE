const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');

test('buildCandidateUrls normalizes /f/<id> file paths to /e/<id> embed mirrors for hgcloud/streamwish', () => {
  const { buildCandidateUrls } = require('../src/utils/resolvers/streamwish.resolver');
  const urls = buildCandidateUrls('https://hgcloud.to/f/7hxswuoxdkk9');
  assert.equal(urls[0], 'https://asnwish.com/e/7hxswuoxdkk9');
  assert.equal(urls[1], 'https://cdnwish.com/e/7hxswuoxdkk9');
});

test('extractVoe returns fast-fail sentinel on network timeout so callers skip yt-dlp/Puppeteer', async () => {
  const { extractVoe, CAPTCHA_BLOCKED } = require('../src/utils/resolvers/voe.resolver');
  const server = http.createServer((_req, _res) => {
    // intentionally stall to trigger timeout
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  const { port } = server.address();
  try {
    const result = await extractVoe(`http://127.0.0.1:${port}/e/stalled`, { timeoutMs: 250 });
    assert.equal(result, CAPTCHA_BLOCKED);
  } finally {
    server.closeAllConnections?.();
    await new Promise(resolve => server.close(resolve));
  }
});

test('tioanime parseLatestEpisodes extracts slug, episodeNumber, seasonNumber and poster cleanly', () => {
  const tioanime = require('../src/services/tioanime.service');
  assert.equal(typeof tioanime.parseLatestEpisodes, 'function');
  assert.equal(typeof tioanime.getLatestEpisodes, 'function');
  const html = `
    <ul class="episodes">
      <li><article>
        <a href="/ver/tokyo-revengers-santen-sensouhen-12">
          <img src="/uploads/thumbs/4504.jpg" />
          <h3 class="title">Tokyo Revengers: Santen Sensou-hen 12</h3>
        </a>
      </article></li>
      <li><article>
        <a href="/ver/hotaru-no-yomeiri-11">
          <img data-src="/uploads/thumbs/4545.jpg" />
          <h3 class="title">Hotaru no Yomeiri 11</h3>
        </a>
      </article></li>
    </ul>`;
  const rows = tioanime.parseLatestEpisodes(html);
  assert.equal(rows.length, 2);
  assert.equal(rows[0].slug, 'tokyo-revengers-santen-sensouhen');
  assert.equal(rows[0].title, 'Tokyo Revengers: Santen Sensou-hen');
  assert.equal(rows[0].episodeNumber, 12);
  assert.equal(rows[0].seasonNumber, 1);
  assert.equal(rows[0].provider, 'tioanime');
  assert.equal(rows[0].type, 'anime');
  assert.equal(rows[0].poster, 'https://tioanime.com/uploads/thumbs/4504.jpg');
  assert.equal(rows[1].poster, 'https://tioanime.com/uploads/thumbs/4545.jpg');
});

test('sortServersForPreflight ranks real embed hostnames over misleading display names', () => {
  const router = require('../src/routes/content.routes');
  assert.equal(typeof router.sortServersForPreflight, 'function');
  const input = [
    { name: 'VOE', embedUrl: 'https://voe.sx/e/abc', quality: 'HD' },
    { name: 'Streamwish', embedUrl: 'https://c1.jkplayers.com/d/rEtl6698nG3Ci/', quality: 'HD' },
    { name: 'Mp4upload', embedUrl: 'https://www.mp4upload.com/embed-bf0k1w8ilg37.html', quality: 'HD' },
    { name: 'Streamtape', embedUrl: 'https://streamtape.com/e/BPooX8Mq70uyaRD/01.mp4', quality: 'HD' },
    { name: 'Streamwish', embedUrl: 'https://hgcloud.to/e/7hxswuoxdkk9', quality: 'HD' },
    { name: 'JKPlayer', embedUrl: 'https://jkanime.net/jkplayer/um?e=abc', quality: null },
  ];
  const sorted = router.sortServersForPreflight(input);
  const topHosts = sorted.slice(0, 2).map(s => new URL(s.embedUrl).hostname);
  assert.ok(topHosts.includes('hgcloud.to'), `expected hgcloud.to in top 2, got ${topHosts}`);
  assert.ok(topHosts.includes('streamtape.com'), `expected streamtape.com in top 2, got ${topHosts}`);
  const voeIndex = sorted.findIndex(s => s.embedUrl.includes('voe.sx'));
  const jkRedirectIndex = sorted.findIndex(s => s.embedUrl.includes('c1.jkplayers.com'));
  assert.ok(jkRedirectIndex > 1, 'redirect wrapper c1.jkplayers.com must not outrank direct fast embeds');
  assert.ok(voeIndex === sorted.length - 1 || voeIndex > jkRedirectIndex, 'VOE must be ranked below fast embeds');
});

test('resolveJkPlayerHtml extracts direct m3u8/mp4 media URL and ignores ad scripts', () => {
  const { extractJkPlayerMedia } = require('../src/utils/resolvers');
  assert.equal(typeof extractJkPlayerMedia, 'function');
  const html = `
    <script>var ad = "https://doubleclick.net/video.mp4";</script>
    <script>var video = { file: "https://nika.playmudos.com/cyberpunk-edgerunners-2/abc123.m3u8?st=xyz&e=1797643005" };</script>
  `;
  const url = extractJkPlayerMedia(html);
  assert.equal(url, 'https://nika.playmudos.com/cyberpunk-edgerunners-2/abc123.m3u8?st=xyz&e=1797643005');
});
