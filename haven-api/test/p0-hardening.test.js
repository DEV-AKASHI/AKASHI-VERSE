const test = require("node:test");
const assert = require("node:assert/strict");

const { evaluateStreamtapeExpression } = require("../src/utils/resolvers/streamtape.resolver");
const { acquireSlot, releaseSlot, getBrowserMetrics } = require("../src/utils/browser");
const { getBrowser, cleanup } = require("../src/utils/browser");
const { EventEmitter } = require("node:events");
const puppeteer = require("puppeteer");

test("evaluateStreamtapeExpression resuelve concatenaciones y slices válidos sin eval", () => {
  const expr1 = "'//streamtape.com/get_video?id=' + ('xyzabc123').substring(3)";
  assert.equal(evaluateStreamtapeExpression(expr1), "//streamtape.com/get_video?id=abc123");

  const expr2 = '"//tape.com/" + \'foo\' + "bar".slice(1)';
  assert.equal(evaluateStreamtapeExpression(expr2), "//tape.com/fooar");

  const expr3 = "('/get_video?' + '' + 'token=ok').substring(0, 19)";
  assert.equal(evaluateStreamtapeExpression(expr3), "/get_video?token=ok");
});

test("evaluateStreamtapeExpression rechaza expresiones maliciosas y devuelve null", () => {
  assert.equal(evaluateStreamtapeExpression("process.exit(1)"), null);
  assert.equal(evaluateStreamtapeExpression("'a' + require('child_process').execSync('echo pwn')"), null);
  assert.equal(evaluateStreamtapeExpression("(() => 'x')()"), null);
  assert.equal(evaluateStreamtapeExpression("'a'.toUpperCase()"), null);
});

test("acquireSlot y releaseSlot encolan correctamente y nunca dejan activePages negativo", async () => {
  releaseSlot();
  releaseSlot();
  assert.equal(getBrowserMetrics().activePages, 0);

  const capacity = getBrowserMetrics().maxConcurrentPages;
  for (let i = 0; i < capacity; i++) await acquireSlot();
  assert.equal(getBrowserMetrics().activePages, capacity);

  let secondResolved = false;
  const secondPromise = acquireSlot().then(() => {
    secondResolved = true;
  });

  await new Promise((r) => setTimeout(r, 10));
  assert.equal(secondResolved, false);
  assert.equal(getBrowserMetrics().queuedRequests, 1);

  releaseSlot();
  await secondPromise;
  assert.equal(secondResolved, true);
  assert.equal(getBrowserMetrics().activePages, capacity);
  assert.equal(getBrowserMetrics().queuedRequests, 0);

  for (let i = 0; i < capacity; i++) releaseSlot();
  assert.equal(getBrowserMetrics().activePages, 0);
});

test('expired browser queue entries are removed without leaking capacity', async () => {
  const capacity = getBrowserMetrics().maxConcurrentPages;
  for (let i = 0; i < capacity; i++) await acquireSlot();
  await assert.rejects(acquireSlot({ timeoutMs: 5 }), /ocupado/);
  assert.equal(getBrowserMetrics().activePages, capacity);
  assert.equal(getBrowserMetrics().queuedRequests, 0);
  for (let i = 0; i < capacity; i++) releaseSlot();
  assert.equal(getBrowserMetrics().activePages, 0);
});

test('concurrent requests share one browser launch', async context => {
  const browser = new EventEmitter();
  browser.connected = true;
  browser.pages = async () => [];
  browser.process = () => null;
  browser.close = async () => { browser.connected = false; browser.emit('disconnected'); };
  const launch = context.mock.method(puppeteer, 'launch', async () => {
    await new Promise(resolve => setTimeout(resolve, 5));
    return browser;
  });
  try {
    const browsers = await Promise.all(Array.from({ length: 8 }, () => getBrowser()));
    assert.equal(launch.mock.callCount(), 1);
    assert.ok(browsers.every(value => value === browser));
  } finally { await cleanup(); }
});
