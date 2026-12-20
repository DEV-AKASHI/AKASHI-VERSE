const fs = require('node:fs');
const path = require('node:path');
const service = require('../src/services/pelisplus.service');
const { findVerifiedServers } = require('../src/services/verified-content');

(async () => {
  const request = { slug: 'fiel-al-amor', provider: 'pelisplus', title: 'Fiel al amor', type: 'series', year: '2023', season: 1, episode: 1 };
  const detail = await service.getContentInfo(request.slug, request.type);
  const selected = await findVerifiedServers(request, { pelisplus: service });
  let episodeEvidence;
  try {
    const episode = await service.getEpisodeServers(request.slug, 1, 1);
    episodeEvidence = { title: episode.title, serverCount: episode.servers?.length || 0 };
  } catch (error) { episodeEvidence = { error: error.message, details: error.details }; }
  const report = { checkedAt: new Date().toISOString(), title: detail.title, genres: detail.genres.map(g => g.name),
    seasons: detail.seasons.map(season => ({ number: season.number, episodeCount: season.episodes.length })),
    selectedSeason: 1, selectedEpisode: 1, verifiedServerCount: selected?.servers?.length || 0, episodeEvidence };
  const destination = path.resolve(__dirname, '../../.scrape/haven-general-validation/fiel-al-amor.json');
  fs.mkdirSync(path.dirname(destination), { recursive: true });
  fs.writeFileSync(destination, JSON.stringify(report, null, 2));
  console.log(JSON.stringify(report));
})().catch(error => { console.error(JSON.stringify({ message: error.message, details: error.details })); process.exitCode = 1; });
