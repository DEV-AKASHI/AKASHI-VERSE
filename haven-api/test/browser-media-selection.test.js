const test = require('node:test');
const assert = require('node:assert/strict');
const { EventEmitter } = require('node:events');
const browser = require('../src/utils/browser');

async function scenario(context, configured) {
  const page = new EventEmitter();
  let closed = false;
  page.setUserAgent = page.setExtraHTTPHeaders = page.setRequestInterception = async () => {};
  page.$ = async () => null;
  page.frames = () => [{ url: () => 'https://player.example/e/selected', evaluate: async () => configured }];
  page.content = async () => '';
  page.close = async () => { closed = true; };
  page.goto = async () => {
    for (const url of ['https://unknown-cdn.example/promo.mp4', ...configured]) {
      page.emit('request', { url: () => url, resourceType: () => 'media',
        headers: () => ({ referer: 'https://player.example/' }), abort: async () => {}, continue: async () => {} });
    }
  };
  context.mock.method(browser, 'getBrowser', async () => ({ newPage: async () => page }));
  delete require.cache[require.resolve('../src/utils/resolvers')];
  const { resolveEmbedWithPuppeteer } = require('../src/utils/resolvers');
  const result = await resolveEmbedWithPuppeteer('https://player.example/e/selected', 'https://player.example/');
  assert.equal(closed, true);
  assert.equal(browser.getBrowserMetrics().activePages, 0);
  return result;
}

test('the browser resolver selects the configured episode instead of the first network video', async context => {
  assert.equal(await scenario(context, ['https://cdn.example/episode/master.m3u8']), 'https://cdn.example/episode/master.m3u8');
});

test('a network video without a main-player source is not returned as the content', async context => {
  assert.equal(await scenario(context, []), null);
});
