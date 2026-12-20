const test = require("node:test");
const assert = require("node:assert/strict");

const plutoTvService = require("../src/services/plutotv.service");
const uhd4kService = require("../src/services/uhd4k.service");
const iptvDiscovery = require("../src/services/iptv-discovery");

test("plutoTvService normalizes categories and extracts Pluto slugs cleanly", () => {
  assert.equal(plutoTvService.mapPlutoCategory("Movies", "Pluto TV Cine Estelar"), "Películas");
  assert.equal(plutoTvService.mapPlutoCategory("General", "Naruto en Español"), "Anime");
  assert.equal(plutoTvService.mapPlutoCategory("Sports", "Lucha Libre AAA"), "Deportes");
  assert.equal(plutoTvService.mapPlutoCategory("News", "Euronews Español"), "Noticias");
  assert.equal(plutoTvService.extractPlutoId("pluto/movie/6502a1b2c3d4e5f6"), "6502a1b2c3d4e5f6");
  assert.equal(plutoTvService.extractPlutoId("pluto/series/5dcde17bf6591d0009839e02"), "5dcde17bf6591d0009839e02");
  assert.equal(plutoTvService.extractPlutoId("invalid/slug"), null);
});

test("uhd4kService exposes at least 35 verified >=2160p HTTPS titles", () => {
  const catalog = uhd4kService.getCatalog();
  assert.ok(catalog.length >= 35, `Expected >= 35 curated 4K titles, got ${catalog.length}`);
  for (const item of catalog) {
    assert.ok(item.verifiedHeightPx >= 2160, `${item.slug} height ${item.verifiedHeightPx} < 2160`);
    const servers = uhd4kService.getDirectServers(item.slug);
    assert.ok(servers.length >= 1, `${item.slug} missing direct server`);
    assert.ok(servers[0].directUrl.startsWith("https://"), `${item.slug} must use https://`);
  }
});

test("iptvDiscovery parses standard TDTChannels M3U entries cleanly", () => {
  const sample = [
    "#EXTM3U",
    '#EXTINF:-1 tvg-id="La1.es" tvg-logo="https://example.org/la1.png" group-title="General",La 1 (1080p)',
    "https://ztnr.rtve.es/ztnr/1688877.m3u8",
  ].join("\n");
  const channels = iptvDiscovery.parsePlaylist(sample);
  assert.equal(channels.length, 1);
  assert.equal(channels[0].name, "La 1");
  assert.equal(channels[0].type, "m3u8");
  assert.equal(channels[0].quality, "1080p");
});
