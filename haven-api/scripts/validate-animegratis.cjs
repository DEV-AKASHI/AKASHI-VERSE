const fs = require('node:fs');
const path = require('node:path');
const anime = require('../src/services/animegratis.service');

(async () => {
  const info = await anime.getAnimeInfo('death-note-anime');
  const links = await anime.getEpisodeLinksFor('death-note-anime', 1);
  const search = await anime.searchAnime('Death Note');
  const catalog = await anime.getCatalog();
  const report = { checkedAt: new Date().toISOString(), provider: 'animegratis', title: info.data.title,
    episodeCount: info.data.episodes.length, hasEpisode25: info.data.episodes.some(ep => ep.number === 25),
    hasEpisode37: info.data.episodes.some(ep => ep.number === 37),
    sourceCount: links.data.links.length, sourceHosts: [...new Set(links.data.links.map(link => new URL(link.url).hostname))],
    searchTitles: search.data.map(item => item.title), catalogCount: catalog.data.results.length };
  fs.writeFileSync(path.resolve(__dirname, '../../.scrape/haven-anime-candidates/animegratis-adapter-validation.json'), JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
  if (report.title !== 'Death Note' || !report.hasEpisode25 || !report.hasEpisode37 || !report.sourceCount || !report.searchTitles.length) process.exitCode = 1;
})().catch(error => { console.error(JSON.stringify({ message: error.message, details: error.details })); process.exitCode = 1; });
