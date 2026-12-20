const test = require('node:test');
const assert = require('node:assert/strict');
const { collectReady } = require('../src/utils/async-budget');
const { createBrowserSlots } = require('../src/utils/browser-slots');
const { chooseMediaCandidate, uniqueServerCandidates } = require('../src/utils/media-candidates');

test('mirror work is bounded, prefers 4K and cancels unfinished jobs', async () => {
  let running = 0, peak = 0, cancelled = 0;
  const work = [15, 20, 1000, 1000].map((ms, index) => signal => new Promise(resolve => {
    running++; peak = Math.max(peak, running);
    let settled = false;
    const finish = value => { if (settled) return; settled = true; running--; clearTimeout(timer); resolve(value); };
    const timer = setTimeout(() => finish({ quality: index === 1 ? '2160p' : '720p' }), ms);
    signal.addEventListener('abort', () => { cancelled++; finish(null); }, { once: true });
  }));
  const result = await collectReady(work, { concurrency: 2, timeoutMs: 200, graceMs: 5, qualityGraceMs: 80,
    isPreferred: value => value.quality === '2160p' });
  assert.ok(result.some(value => value.quality === '2160p'));
  assert.ok(peak <= 2);
  assert.equal(running, 0);
  assert.ok(cancelled > 0);
});

test('a cancelled browser waiter never takes a slot or blocks later work', async () => {
  const slots = createBrowserSlots(1);
  await slots.acquire();
  const controller = new AbortController();
  const waiting = slots.acquire({ signal: controller.signal });
  controller.abort();
  await assert.rejects(waiting, { name: 'AbortError' });
  assert.equal(slots.queued, 0);
  slots.release();
  await slots.acquire();
  assert.equal(slots.active, 1);
  slots.release();
  assert.equal(slots.active, 0);
});

test('main player configuration beats an advertisement arriving first', () => {
  const ad = 'https://unknown-cdn.example/promo.mp4';
  const movie = 'https://cdn.example/show/master.m3u8';
  assert.equal(chooseMediaCandidate({ configured: [movie], network: [ad, movie] }), movie);
  assert.equal(chooseMediaCandidate({ configured: [], network: [ad] }), null);
  assert.equal(chooseMediaCandidate({ configured: ['https://cdn.example/preroll/creative.mp4'], network: [] }), null);
  assert.equal(chooseMediaCandidate({ configured: ['https://cdn.example/a.mp4', 'https://cdn.example/b.mp4'] }), null);
});

test('duplicate embeds are checked once and conflicting language labels are not invented', () => {
  const embedUrl = 'https://player.example/e/episode';
  const result = uniqueServerCandidates([{ embedUrl, language: 'Latino', quality: '2160p' },
    { embedUrl, language: 'Subtitulado', quality: '720p' },
    { embedUrl: 'https://cdn.example/preroll/ad.mp4' }]);
  assert.equal(result.length, 1);
  assert.equal(result[0].language, 'Automático');
  assert.equal(result[0].quality, '2160p');
});
