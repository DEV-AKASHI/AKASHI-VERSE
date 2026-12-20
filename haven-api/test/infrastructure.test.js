const test = require('node:test');
const assert = require('node:assert/strict');
const http = require('node:http');
const express = require('express');
const { requestLifecycle } = require('../src/middlewares/request-lifecycle');
const { errorHandler } = require('../src/middlewares/error-handler');
const { singleFlight } = require('../src/utils/single-flight');
const { collectReady } = require('../src/utils/async-budget');
const { setCached } = require('../src/utils/cache');
const { ApiError } = require('../src/utils/api-error');
const { spawnSync } = require('node:child_process');

async function serve(t, configure) {
  const app = express();
  app.use(requestLifecycle({ timeoutMs: 50 }));
  app.use(express.json({ limit: 100 }));
  configure(app);
  app.use(errorHandler);
  const server = http.createServer(app);
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  t.after(() => { server.closeAllConnections(); return new Promise(resolve => server.close(resolve)); });
  return `http://127.0.0.1:${server.address().port}`;
}

test('malformed and oversized JSON return compatible JSON errors without echoing input', async t => {
  const base = await serve(t, app => app.post('/', (_req, res) => res.json({ success: true })));
  for (const [body, status] of [['{"secret":', 400], [JSON.stringify({ secret: 'x'.repeat(200) }), 413]]) {
    const response = await fetch(base, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body });
    assert.equal(response.status, status);
    const payload = await response.json();
    assert.equal(payload.success, false);
    assert.equal(typeof payload.message, 'string');
    assert.ok(!JSON.stringify(payload).includes('secret'));
  }
});

test('stalled requests return bounded JSON, abort work, and ignore late JSON writes', async t => {
  let request, response;
  const base = await serve(t, app => app.get('/', (req, res) => { request = req; response = res; }));
  const result = await fetch(base);
  assert.equal(result.status, 504);
  assert.deepEqual(await result.json(), { success: false, message: 'Tiempo de espera de la solicitud agotado' });
  assert.equal(request.signal.aborted, true);
  assert.doesNotThrow(() => response.status(200).json({ success: true }));
});

test('disconnect aborts request work, while normal completion removes lifecycle listeners', async t => {
  let started;
  const ready = new Promise(resolve => { started = resolve; });
  let aborted;
  const cancelled = new Promise(resolve => { aborted = resolve; });
  const base = await serve(t, app => {
    app.get('/wait', (req) => { req.signal.addEventListener('abort', aborted, { once: true }); started(); });
    app.get('/ok', (req, res) => {
      res.once('finish', () => {
        assert.equal(req.listenerCount('aborted'), 0);
        assert.equal(req.signal.aborted, false);
      });
      res.json({ success: true, data: [] });
    });
  });
  const client = http.get(`${base}/wait`);
  client.on('error', () => {});
  await ready;
  client.destroy();
  await cancelled;
  assert.deepEqual(await (await fetch(`${base}/ok`)).json(), { success: true, data: [] });
});

test('shared hung work expires, retries recover, and old completion cannot evict the retry', async () => {
  const run = singleFlight({ timeoutMs: 20 });
  let finishOld;
  const old = run('same', () => new Promise(resolve => { finishOld = resolve; }));
  assert.equal(run('same', () => assert.fail('duplicate work')), old);
  await assert.rejects(old, { statusCode: 504 });
  let finishNew;
  const retry = run('same', () => new Promise(resolve => { finishNew = resolve; }));
  await Promise.resolve();
  finishOld('stale');
  await new Promise(resolve => setImmediate(resolve));
  assert.equal(run('same', () => assert.fail('retry was evicted')), retry);
  finishNew('fresh');
  assert.equal(await retry, 'fresh');
  assert.equal(await run('same', () => 'next'), 'next');
});

test('aborted fanout never starts queued factories and observes rejected eager promises', async () => {
  const controller = new AbortController();
  let started = 0;
  const result = collectReady([() => { started++; controller.abort(); return 'late'; }, () => { started++; }],
    { signal: controller.signal, concurrency: 1 });
  assert.deepEqual(await result, []);
  assert.equal(started, 1);
  assert.deepEqual(await collectReady([Promise.reject(Error('late failure'))], { signal: controller.signal }), []);
});

test('updating a full cache does not evict another entry', () => {
  const cache = new Map();
  setCached(cache, 'first', 1, 2);
  setCached(cache, 'second', 2, 2);
  setCached(cache, 'second', 3, 2);
  assert.equal(cache.size, 2);
  assert.equal(cache.get('first').payload, 1);
  assert.equal(cache.get('second').payload, 3);
});

test('incomplete JSON uploads receive a deadline instead of holding the parser indefinitely', async t => {
  let routed = false;
  const base = await serve(t, app => app.post('/', (_req, res) => { routed = true; res.json({ success: true }); }));
  const result = await new Promise((resolve, reject) => {
    const request = http.request(base, { method: 'POST', headers: { 'Content-Type': 'application/json', 'Content-Length': 20 } }, response => {
      let body = '';
      response.setEncoding('utf8');
      response.on('data', chunk => { body += chunk; });
      response.on('end', () => { request.destroy(); resolve({ status: response.statusCode, body }); });
    });
    request.on('error', reject);
    request.write('{');
  });
  assert.equal(result.status, 504);
  assert.equal(JSON.parse(result.body).success, false);
  assert.equal(routed, false);
});

test('a timed out partial response closes rather than appending an invalid JSON error', async t => {
  const base = await serve(t, app => app.get('/', (_req, res) => {
    res.setHeader('Content-Type', 'application/json');
    res.write('{"success":');
  }));
  const response = await fetch(base);
  await assert.rejects(response.text());
});

test('error middleware preserves API contracts and masks unexpected server details', async t => {
  const base = await serve(t, app => {
    app.get('/known', () => { throw new ApiError(404, 'Endpoint no encontrado'); });
    app.get('/unexpected', () => { throw Object.assign(Error('private credential'), { statusCode: 9999 }); });
  });
  const known = await fetch(`${base}/known`);
  assert.equal(known.status, 404);
  assert.deepEqual(await known.json(), { success: false, message: 'Endpoint no encontrado' });
  const unexpected = await fetch(`${base}/unexpected`);
  assert.equal(unexpected.status, 500);
  assert.deepEqual(await unexpected.json(), { success: false, message: 'Error interno del servidor' });
});

test('importing the API app does not listen, spawn tools or register process handlers', () => {
  const child = spawnSync(process.execPath, ['-e', `
    const assert = require('node:assert/strict');
    const net = require('node:net');
    const cp = require('node:child_process');
    net.Server.prototype.listen = () => { throw Error('Unexpected listen'); };
    for (const method of ['spawn', 'spawnSync', 'exec', 'execFile', 'execSync', 'execFileSync'])
      cp[method] = () => { throw Error('Unexpected process spawn'); };
    const events = ['SIGINT', 'SIGTERM', 'unhandledRejection'];
    const before = events.map(event => process.listenerCount(event));
    const { app, startServer } = require('./src/server');
    assert.equal(typeof app, 'function');
    assert.equal(typeof startServer, 'function');
    assert.deepEqual(events.map(event => process.listenerCount(event)), before);
  `], { cwd: require('node:path').join(__dirname, '..'), encoding: 'utf8', timeout: 5000 });
  assert.equal(child.status, 0, child.stderr || child.error?.message);
});

test('fanout handles a throwing preference callback without an unhandled rejection', async () => {
  assert.deepEqual(await collectReady([() => 'ready'], { isPreferred: () => { throw Error('bad preference'); } }), ['ready']);
});

test('shared work timeout signals cancellation without coupling different keys', async () => {
  const run = singleFlight({ timeoutMs: 10 });
  let signal;
  const stuck = run('stuck', value => { signal = value; return new Promise(() => {}); });
  assert.equal(await run('healthy', () => 'ok'), 'ok');
  await assert.rejects(stuck, { statusCode: 504 });
  assert.equal(signal.aborted, true);
  assert.equal(signal.reason.statusCode, 504);
});

test('real app bootstrap serves health and compatible errors on an ephemeral local port', async t => {
  const { app } = require('../src/server');
  const server = http.createServer(app);
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  t.after(() => { server.closeAllConnections(); return new Promise(resolve => server.close(resolve)); });
  const base = `http://127.0.0.1:${server.address().port}`;
  const health = await (await fetch(`${base}/health`)).json();
  assert.equal(health.success, true);
  assert.equal(health.status, 'ok');
  const root = await (await fetch(`${base}/api`)).json();
  assert.equal(root.success, true);
  assert.ok(root.endpoints.modern.includes('/api/v1/content/catalog'));
  const missing = await fetch(`${base}/api/not-a-route`);
  assert.equal(missing.status, 404);
  assert.deepEqual(await missing.json(), { success: false, message: 'Endpoint no encontrado' });
  const malformed = await fetch(`${base}/api/v1/content/preflight`, {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{"secret":',
  });
  assert.equal(malformed.status, 400);
  assert.deepEqual(await malformed.json(), { success: false, message: 'JSON de solicitud no valido' });
});
