const fs = require('node:fs');
const path = require('node:path');
const axios = require('axios');
const { extractStreamwish } = require('../src/utils/resolvers/streamwish.resolver');
const { getResolvedHeaders } = require('../src/utils/resolved-headers');

(async () => {
  const direct = await extractStreamwish('https://streamwish.to/e/jbxiajqoaq27');
  if (!direct) throw Error('No direct source');
  const headers = getResolvedHeaders(direct);
  const results = await Promise.all(['axios', 'fetch'].map(async client => {
    const start = Date.now();
    try {
      if (client === 'axios') {
        const response = await axios.get(direct, { headers, timeout: 15000, responseType: 'stream' });
        response.data.destroy();
        return { client, status: response.status, elapsedMs: Date.now() - start };
      }
      const response = await fetch(direct, { headers, signal: AbortSignal.timeout(15000) });
      await response.body?.cancel();
      return { client, status: response.status, elapsedMs: Date.now() - start };
    } catch (error) { return { client, error: error.cause?.code || error.code || error.name, message: error.message, elapsedMs: Date.now() - start }; }
  }));
  const report = { checkedAt: new Date().toISOString(), host: new URL(direct).hostname,
    hasEnvironmentProxy: Boolean(process.env.HTTPS_PROXY || process.env.HTTP_PROXY), results };
  fs.writeFileSync(path.resolve(__dirname, '../../.scrape/haven-general-validation/stream-connectivity.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
})().catch(error => { console.error(error.message); process.exitCode = 1; });
