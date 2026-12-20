const fs = require('node:fs');
const path = require('node:path');
const mxplus = require('../src/services/mxplus.service');
const { probeStream } = require('../src/utils/stream-probe');

(async () => {
  const channels = await mxplus.getLiveChannels();
  const results = [];
  let index = 0;
  await Promise.all(Array.from({ length: 4 }, async () => {
    while (index < channels.length) {
      const channel = channels[index++];
      const checked = await probeStream(channel.url, { headers: channel.headers, timeoutMs: 6000 });
      results.push({ id: channel.id, name: channel.name, streamUrl: channel.url,
        playable: checked?.playable === true, maxHeight: checked?.maxHeight || null });
    }
  }));
  const report = { checkedAt: new Date().toISOString(), provider: 'mxplus', discovered: channels.length,
    playable: results.filter(row => row.playable).length, results };
  const destination = path.resolve(__dirname, '../../.scrape/haven-public-tv/mxplus-live-validation.json');
  fs.mkdirSync(path.dirname(destination), { recursive: true });
  fs.writeFileSync(destination, JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
})().catch(error => { console.error(error.message); process.exitCode = 1; });
