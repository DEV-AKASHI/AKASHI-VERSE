const fs = require('node:fs');
const path = require('node:path');
const { resolveEmbedUrl } = require('../src/utils/resolvers');
const { probeStream } = require('../src/utils/stream-probe');
const { withTimeout } = require('../src/utils/async-budget');
const { cleanup } = require('../src/utils/browser');

(async () => {
  const evidence = JSON.parse(fs.readFileSync(path.resolve(__dirname, '../../.scrape/haven-anime-candidates/animegratis-episode-analysis.json')));
  const inputs = evidence.resolver_test_inputs.filter(row => row.language === 'ja' && row.server !== 'MEGA').slice(0, 3);
  const results = [];
  try {
    for (const input of inputs) {
      const direct = await withTimeout(resolveEmbedUrl(input.url, input.referer_context), 17000, null);
      const probe = direct ? await probeStream(direct, { timeoutMs: 6000 }) : null;
      results.push({ title: input.title, episode: input.episode, embedHost: new URL(input.url).hostname,
        resolved: Boolean(direct), playable: probe?.playable === true, maxHeight: probe?.maxHeight || null });
      if (probe?.playable) break;
    }
  } finally { await cleanup(); }
  const report = { checkedAt: new Date().toISOString(), provider: 'animegratis', results };
  fs.writeFileSync(path.resolve(__dirname, '../../.scrape/haven-anime-candidates/animegratis-playback-validation.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
})().catch(error => { console.error(error.message); process.exitCode = 1; });
