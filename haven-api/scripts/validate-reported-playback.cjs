const fs = require('node:fs');
const path = require('node:path');
const router = require('../src/routes/content.routes');
const { cleanup } = require('../src/utils/browser');

(async () => {
  const started = Date.now();
  let payload, failure;
  const request = { body: { slug: 'fiel-al-amor', provider: 'pelisplus', type: 'series', title: 'Fiel al amor', year: '2023', season: 1, episode: 1 } };
  const response = { status: () => response, json: value => { payload = value; } };
  try {
    const handler = router.stack.find(layer => layer.route?.path === '/preflight').route.stack[0].handle;
    await handler(request, response, error => { failure = error; });
    const report = { checkedAt: new Date().toISOString(), title: 'Fiel al amor', season: 1, episode: 1,
      elapsedMs: Date.now() - started, error: failure?.message || null,
      playableSources: payload?.data?.servers?.map(server => ({ name: server.name,
        host: new URL(server.directUrl).hostname, quality: server.quality })) || [] };
    fs.writeFileSync(path.resolve(__dirname, '../../.scrape/haven-general-validation/fiel-al-amor-playback.json'), JSON.stringify(report, null, 2));
    console.log(JSON.stringify(report));
  } finally { await cleanup(); }
})().catch(error => { console.error(error.message); process.exitCode = 1; });
