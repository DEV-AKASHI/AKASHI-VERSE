const fs = require('node:fs');
const path = require('node:path');
const jk = require('../src/services/jkanime.service');
const sf = require('../src/services/seriesflix.service');
(async () => {
  const results = await Promise.allSettled([
    jk.getLatestEpisodes(),
    typeof sf.getLatestEpisodes === 'function' ? sf.getLatestEpisodes() : Promise.resolve({ items: [] }),
  ]);
  const report = { checkedAt: new Date().toISOString(), providers: results.map((result, index) => ({
    provider: index === 0 ? 'jkanime' : 'seriesflix',
    count: result.value?.items?.length || 0,
    samples: result.value?.items?.slice(0, 3) || [],
    error: result.status === 'rejected' ? result.reason.message : null,
  })) };
  fs.writeFileSync(path.resolve(__dirname, '../../.scrape/home-episode-updates/live-validation.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
})().catch(error => { console.error(error.message); process.exitCode = 1; });
