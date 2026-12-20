const test = require('node:test');
const assert = require('node:assert/strict');
const { singleFlight } = require('../src/utils/single-flight');
const { collectReady } = require('../src/utils/async-budget');
const { normalizeLanguageLabel } = require('../src/utils/cache');

test('missing language stays unknown and Spanish subtitles never become dubbed Spanish', () => {
  assert.equal(normalizeLanguageLabel(null), null);
  assert.equal(normalizeLanguageLabel('Sub Español'), 'Subtitulado');
  assert.equal(normalizeLanguageLabel('Español'), 'Español');
  assert.equal(normalizeLanguageLabel('Español Latino'), 'Español Latino');
  assert.equal(normalizeLanguageLabel('es-ES'), 'Castellano');
});

test('concurrent playback/preload requests share work, but later requests get fresh URLs', async () => {
  const run = singleFlight();
  let count = 0;
  let release;
  const operation = () => { count++; return new Promise(resolve => { release = resolve; }); };
  const first = run('same-episode', operation);
  const second = run('same-episode', operation);
  await Promise.resolve();
  assert.equal(count, 1);
  release('signed-url');
  assert.deepEqual(await Promise.all([first, second]), ['signed-url', 'signed-url']);
  await run('same-episode', async () => { count++; return 'fresh-url'; });
  assert.equal(count, 2);
});

test('failed shared work is removed so retry can recover', async () => {
  const run = singleFlight();
  await assert.rejects(run('failed', async () => { throw Error('temporary'); }));
  assert.equal(await run('failed', async () => 'recovered'), 'recovered');
});

test('a known higher resolution can beat a fast low-quality mirror', async () => {
  const high = new Promise(resolve => setTimeout(() => resolve({ quality: 2160 }), 25));
  const results = await collectReady([Promise.resolve({ quality: 480 }), high, new Promise(() => {})], {
    timeoutMs: 300, graceMs: 3, qualityGraceMs: 100, isPreferred: v => v.quality >= 2160,
  });
  assert.deepEqual(results.map(v => v.quality), [480, 2160]);
});

test('an unavailable higher resolution does not prevent playback of a working mirror', async () => {
  const results = await collectReady([Promise.resolve({ quality: 720 }), new Promise(() => {})], {
    timeoutMs: 150, graceMs: 2, qualityGraceMs: 5, isPreferred: () => false,
  });
  assert.equal(results[0].quality, 720);
});

test('preflight shares identical requests but keeps different episodes independent', async context => {
  const router = require('../src/routes/content.routes');
  context.mock.method(globalThis, 'fetch', async () => {
    await new Promise(resolve => setTimeout(resolve, 10));
    return new Response(Buffer.from([0, 0, 0, 24, ...Buffer.from('ftypisom')]), { headers: { 'content-type': 'video/mp4' } });
  });
  const handler = router.stack.find(layer => layer.route?.path === '/preflight').route.stack[0].handle;
  async function request(episode) {
    let payload;
    let failure;
    const res = { status: () => res, json: value => { payload = value; } };
    await handler({ body: { type: 'series', episode, servers: [
      { directUrl: `https://cdn.example/ep${episode}.mp4`, quality: '1080p' },
    ] } }, res, error => { failure = error; });
    assert.equal(failure, undefined);
    return payload;
  }
  const [a, b, c] = await Promise.all([request(1), request(1), request(2)]);
  assert.deepEqual(a, b);
  assert.notEqual(a.data.servers[0].directUrl, c.data.servers[0].directUrl);
  assert.equal(globalThis.fetch.mock.callCount(), 2);
});

test('preflight preserves stream headers used by the availability check and native player', async context => {
  const router = require('../src/routes/content.routes');
  context.mock.method(globalThis, 'fetch', async (_, options) => {
    assert.equal(options.headers.Referer, 'https://player.example/');
    return new Response(Buffer.from([0, 0, 0, 24, ...Buffer.from('ftypisom')]), { headers: { 'content-type': 'video/mp4' } });
  });
  const handler = router.stack.find(layer => layer.route?.path === '/preflight').route.stack[0].handle;
  let payload;
  let failure;
  const res = { status: () => res, json: value => { payload = value; } };
  await handler({ body: { type: 'movie', servers: [{ directUrl: 'https://cdn.example/signed.mp4', headers: {
    Referer: 'https://player.example/', Cookie: 'should-not-forward',
  } }] } }, res, error => { failure = error; });
  assert.equal(failure, undefined);
  assert.deepEqual(payload.data.servers[0].headers, { Referer: 'https://player.example/' });
});

test('a stalled provider does not discard the servers already returned by another provider', async context => {
  const router = require('../src/routes/content.routes');
  const poseidon = require('../src/services/poseidon.service');
  const pelisplus = require('../src/services/pelisplus.service');
  const cuevana = require('../src/services/cuevana.service');
  context.mock.method(cuevana, 'searchContent', async () => []);
  context.after(() => require('../src/utils/browser').cleanup());
  context.mock.method(poseidon, 'getContentInfo', async () => ({ title: 'Fixture', type: 'movie', servers: [
    { directUrl: 'https://cdn.example/available.mp4', quality: '1080p' },
  ] }));
  context.mock.method(pelisplus, 'getContentInfo', () => new Promise(() => {}));
  context.mock.method(globalThis, 'fetch', async () => new Response(Buffer.from([0, 0, 0, 24, ...Buffer.from('ftypisom')]), { headers: { 'content-type': 'video/mp4' } }));
  const handler = router.stack.find(layer => layer.route?.path === '/preflight').route.stack[0].handle;
  let payload;
  let failure;
  const res = { status: () => res, json: value => { payload = value; } };
  await handler({ body: { slug: 'fixture-with-slow-provider', type: 'movie', provider: 'poseidon' } }, res, e => { failure = e; });
  assert.equal(failure, undefined);
  assert.equal(payload.data.servers[0].directUrl, 'https://cdn.example/available.mp4');
});
