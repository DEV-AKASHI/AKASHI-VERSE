const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const express = require("express");

const { decodeNuploadHtml } = require("../src/utils/resolvers/nupload.resolver");
const { probeStream } = require("../src/utils/stream-probe");
const pelisflix = require("../src/services/pelisflix.service");
const uhd4k = require("../src/services/uhd4k.service");
const { findAllVerifiedServers } = require("../src/services/verified-content");

test("decodeNuploadHtml decodes obfuscated base64 + charCode offset and appends sesz", () => {
  const target = "https://sj5.ibra.lat/";
  const offset = 7799695;
  const encodedArr = [...target].map((ch) =>
    Buffer.from(`abc${ch.charCodeAt(0) + offset}xyz`).toString("base64"),
  );
  const html = `<script>
    var cIQJgKdBlI = ${JSON.stringify(encodedArr)};
    var nwLUJbX = "";
    cIQJgKdBlI.forEach(function Oym(value) { nwLUJbX += String.fromCharCode(parseInt(atob(value).replace(/\\D/g,'')) - ${offset}); });
    var sesz="tok_12345_abc";
  </script>`;
  assert.equal(decodeNuploadHtml(html), "https://sj5.ibra.lat/?s=tok_12345_abc");
});

test("probeStream verifies extensionless #EXTM3U HLS URLs and preserves format='hls'", async () => {
  const tsBytes = Buffer.alloc(376, 0);
  tsBytes[0] = 0x47;
  tsBytes[188] = 0x47;
  const playlist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXTINF:5.0,\nhttps://sj5.ibra.lat/files/a/video0.ts\n";
  const makeResp = (body, type) => ({
    ok: true,
    status: 200,
    headers: { get: (k) => (k.toLowerCase() === "content-type" ? type : null) },
    body: {
      getReader: () => {
        let done = false;
        return {
          read: async () => (done ? { done: true } : ((done = true), { done: false, value: Buffer.from(body) })),
          cancel: async () => {},
        };
      },
    },
  });

  const fetchImpl = async (url) => {
    if (url.includes("video0.ts")) return { ...makeResp(tsBytes, "video/mp2t"), url };
    return { ...makeResp(playlist, "application/vnd.apple.mpegurl"), url };
  };

  const result = await probeStream("https://sj5.ibra.lat/?s=test123", { fetchImpl });
  assert.deepEqual(result, { playable: true, maxWidth: 0, maxHeight: 0, format: "hls" });
});

test("pelisflix parseSearchResults and parseServerButtons decode base64 embeds cleanly", () => {
  const cheerio = require("cheerio");
  const nuUrl = "https://nupload.my/watch/testtoken";
  const b64 = Buffer.from(nuUrl).toString("base64");
  const searchHtml = `
    <article class="TPost">
      <a href="/serie/tulsa-kxjw/"><img data-src="/img/tulsa.jpg" /><h2 class="Title">Tulsa King</h2><span class="Year">2022</span></a>
    </article>
  `;
  const results = pelisflix.parseSearchResults(searchHtml);
  assert.equal(results.length, 1);
  assert.equal(results[0].slug, "serie/tulsa-kxjw");
  assert.equal(results[0].type, "series");
  assert.equal(results[0].provider, "pelisflix");

  const detailHtml = `
    <div class="Button sgty" data-url="${b64}">01 LATINOHD • Principal</div>
  `;
  const servers = pelisflix.parseServerButtons(cheerio.load(detailHtml));
  assert.equal(servers.length, 1);
  assert.equal(servers[0].name, "nupload");
  assert.equal(servers[0].language, "Español Latino");
  assert.equal(servers[0].embedUrl, nuUrl);
});

test("findAllVerifiedServers aggregates candidates across ALL matching fallback providers", async () => {
  const services = {
    primary: {
      searchContent: async () => [],
    },
    deadFallback: {
      searchContent: async () => [{ title: "Tulsa King", slug: "tulsa-king", type: "series", year: 2022 }],
      getContentInfo: async () => ({
        title: "Tulsa King",
        type: "series",
        year: 2022,
        seasons: [{ number: 1, episodes: [{ number: 1 }] }],
      }),
      getEpisodeServers: async () => ({
        title: "Tulsa King 1x1",
        season: 1,
        episode: 1,
        servers: [{ name: "voe", embedUrl: "https://voe.sx/e/dead1" }],
      }),
    },
    liveFallback: {
      searchContent: async () => [{ title: "Tulsa King", slug: "serie/tulsa-kxjw", type: "series", year: 2022 }],
      getContentInfo: async () => ({
        title: "Tulsa King",
        type: "series",
        year: 2022,
        seasons: [{ number: 1, episodes: [{ number: 1 }] }],
      }),
      getEpisodeServers: async () => ({
        title: "Tulsa King 1x1",
        season: 1,
        episode: 1,
        servers: [{ name: "nupload", embedUrl: "https://nupload.my/watch/live1" }],
      }),
    },
  };

  const res = await findAllVerifiedServers(
    { slug: "serie/153312/tulsa-king", title: "Tulsa King", type: "series", year: 2022, season: 1, episode: 1, provider: "primary" },
    services,
    { skipPrimary: true },
  );
  assert.equal(res.servers.length, 2);
  assert.ok(res.servers.some((s) => s.embedUrl === "https://nupload.my/watch/live1"));
  assert.ok(res.sources.includes("liveFallback"));
});

test("GET /api/v1/content/uhd-4k returns non-empty verified >= 2160p catalog and /info serves details", async () => {
  const contentRoutes = require("../src/routes/content.routes");
  const app = express();
  app.use("/api/v1/content", contentRoutes);
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = server.address();
    const listRes = await fetch(`http://127.0.0.1:${port}/api/v1/content/uhd-4k`);
    assert.equal(listRes.status, 200);
    const listBody = await listRes.json();
    assert.equal(listBody.success, true);
    assert.ok(listBody.data.items.length >= 10, `expected >= 10 verified 4K titles, got ${listBody.data.items.length}`);
    for (const item of listBody.data.items) {
      assert.ok(item.verifiedHeightPx >= 2160, `${item.slug} height ${item.verifiedHeightPx} < 2160`);
      assert.equal(item.quality, "4K UHD");
    }

    const first = listBody.data.items[0];
    const infoRes = await fetch(`http://127.0.0.1:${port}/api/v1/content/info/${first.slug}?type=${first.type}&provider=uhd4k`);
    assert.equal(infoRes.status, 200);
    const infoBody = await infoRes.json();
    assert.equal(infoBody.success, true);
    assert.equal(infoBody.source, "uhd4k");
    assert.ok(infoBody.data.servers.length >= 1);
    assert.ok(infoBody.data.servers[0].directUrl.startsWith("https://"));
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("sortServersForPreflight prioritizes nupload at top reliability tier", () => {
  const contentRoutes = require("../src/routes/content.routes");
  const sorted = contentRoutes.sortServersForPreflight([
    { name: "voe", quality: "HD", embedUrl: "https://voe.sx/e/abc" },
    { name: "nupload", quality: "HD", embedUrl: "https://nupload.my/watch/xyz" },
  ]);
  assert.equal(sorted[0].name, "nupload");
});

test("preflight wraps verified extensionless nupload HLS URLs into /hls-manifest/.../master.m3u8", async (context) => {
  const contentRoutes = require("../src/routes/content.routes");
  const nupload = require("../src/utils/resolvers/nupload.resolver");
  const { rememberResolvedHeaders } = require("../src/utils/resolved-headers");
  const tsBytes = Buffer.alloc(376, 0);
  tsBytes[0] = 0x47;
  tsBytes[188] = 0x47;
  const playlist = "#EXTM3U\n#EXT-X-VERSION:3\n#EXTINF:5.0,\nhttps://sj4.ibra.lat/files/a/video0.ts\n";

  // Mock nupload axiosGet + global fetch for probeStream
  const helpers = require("../src/utils/resolver-helpers");
  const target = "https://sj4.ibra.lat/";
  const offset = 7799695;
  const encodedArr = [...target].map((ch) =>
    Buffer.from(`z${ch.charCodeAt(0) + offset}q`).toString("base64"),
  );
  const nuploadHtml = `<script>var a=${JSON.stringify(encodedArr)};a.forEach(function f(v){x+=String.fromCharCode(parseInt(atob(v).replace(/\\D/g,''))-${offset});});var sesz="abc999";</script>`;
  context.mock.method(helpers, "axiosGet", async () => ({ data: nuploadHtml }));
  context.mock.method(globalThis, "fetch", async (url) => {
    if (String(url).includes("video0.ts")) {
      return new Response(tsBytes, { status: 200, headers: { "content-type": "video/mp2t" } });
    }
    return new Response(playlist, { status: 200, headers: { "content-type": "application/vnd.apple.mpegurl" } });
  });

  const app = express();
  app.use(express.json());
  app.use("/api/v1/content", contentRoutes);
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = server.address();
    // Use http.request so our mocked globalThis.fetch only intercepts probeStream
    const body = JSON.stringify({
      type: "series",
      servers: [{ name: "nupload", language: "Español Latino", quality: "HD", embedUrl: "https://nupload.my/watch/demo123" }],
    });
    const result = await new Promise((resolve, reject) => {
      const req = http.request(
        {
          hostname: "127.0.0.1",
          port,
          path: "/api/v1/content/preflight",
          method: "POST",
          headers: { "Content-Type": "application/json", "Content-Length": Buffer.byteLength(body) },
        },
        (res) => {
          let raw = "";
          res.on("data", (c) => { raw += c; });
          res.on("end", () => resolve({ status: res.statusCode, json: JSON.parse(raw) }));
        },
      );
      req.on("error", reject);
      req.write(body);
      req.end();
    });
    assert.equal(result.status, 200);
    assert.equal(result.json.data.working, 1);
    assert.match(result.json.data.servers[0].directUrl, /\/api\/v1\/content\/hls-manifest\/[a-f0-9]+\/master\.m3u8$/);
    assert.equal(result.json.data.servers[0].headers.Origin, "https://nupload.my");
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
