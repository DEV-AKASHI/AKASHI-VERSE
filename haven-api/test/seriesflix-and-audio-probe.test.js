const test = require("node:test");
const assert = require("node:assert/strict");

const { matchesEpisodeIdentity } = require("../src/services/verified-content");
const { probeStream } = require("../src/utils/stream-probe");
const { parsePlaylist } = require("../src/services/iptv-discovery");

test("matchesEpisodeIdentity accepts SeriesFlix SEO wrapper around verified title and episode", () => {
  const info = { title: "A Returner's Magic Should Be Special" };
  assert.equal(
    matchesEpisodeIdentity(
      info,
      { season: 1, episode: 2 },
      {
        season: 1,
        episode: 2,
        title: "Seriesflix | Ver A Returner's Magic Should Be Special Temporada 1 Episodio 2 Online",
      },
    ),
    true,
  );
  assert.equal(
    matchesEpisodeIdentity(
      info,
      { season: 1, episode: 2 },
      {
        season: 1,
        episode: 2,
        title: "Seriesflix | Ver A Returner's Magic Should Be Special Temporada 1 Episodio 3 Online",
      },
    ),
    false,
  );
  assert.equal(
    matchesEpisodeIdentity(
      info,
      { season: 1, episode: 2 },
      {
        season: 1,
        episode: 2,
        title: "Seriesflix | Ver Otra Serie Distinta Temporada 1 Episodio 2 Online",
      },
    ),
    false,
  );
});

test("probeStream in live mode rejects HLS master when external audio rendition fails and passes when audio is valid", async () => {
  const master = [
    "#EXTM3U",
    '#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="audio",NAME="Spanish",LANGUAGE="es",DEFAULT=YES,URI="audio.m3u8"',
    '#EXT-X-STREAM-INF:BANDWIDTH=1200000,RESOLUTION=1280x720,AUDIO="audio"',
    "video.m3u8",
  ].join("\n");
  const mediaList = "#EXTM3U\n#EXTINF:4.0,\nseg0.ts\n";
  const tsBytes = Buffer.alloc(188, 0);
  tsBytes[0] = 0x47;

  const makeResponse = (body, contentType = "application/vnd.apple.mpegurl", status = 200) => {
    const buf = Buffer.isBuffer(body) ? body : Buffer.from(body, "utf8");
    let sent = false;
    return {
      ok: status >= 200 && status < 300,
      status,
      url: "",
      headers: { get: (k) => (k.toLowerCase() === "content-type" ? contentType : null) },
      body: {
        getReader: () => ({
          read: async () => (sent ? { done: true, value: undefined } : ((sent = true), { done: false, value: buf })),
          cancel: async () => {},
        }),
        cancel: async () => {},
      },
    };
  };

  const brokenAudioFetch = async (url) => {
    if (url.endsWith("master.m3u8")) return { ...makeResponse(master), url };
    if (url.endsWith("audio.m3u8")) return { ...makeResponse("not found", "text/plain", 404), url };
    if (url.endsWith("video.m3u8")) return { ...makeResponse(mediaList), url };
    return { ...makeResponse(tsBytes, "video/mp2t"), url };
  };

  const workingAudioFetch = async (url) => {
    if (url.endsWith("master.m3u8")) return { ...makeResponse(master), url };
    if (url.endsWith("audio.m3u8")) return { ...makeResponse(mediaList), url };
    if (url.endsWith("video.m3u8")) return { ...makeResponse(mediaList), url };
    return { ...makeResponse(tsBytes, "video/mp2t"), url };
  };

  assert.equal(await probeStream("https://cdn.example.com/master.m3u8", { fetchImpl: brokenAudioFetch, live: true }), null);
  const ok = await probeStream("https://cdn.example.com/master.m3u8", { fetchImpl: workingAudioFetch, live: true });
  assert.equal(ok?.playable, true);
});

test("probeStream rejects corrupted MPEG-TS segments missing 188-byte packet alignment", async () => {
  const mediaList = "#EXTM3U\n#EXTINF:4.0,\nseg0.ts\n";
  const corruptTs = Buffer.alloc(564, 0xaa);
  corruptTs[0] = 0x47; // Only first byte matches, byte 188 is NOT 0x47

  const makeResponse = (body, contentType = "application/vnd.apple.mpegurl") => {
    const buf = Buffer.isBuffer(body) ? body : Buffer.from(body, "utf8");
    let sent = false;
    return {
      ok: true,
      status: 200,
      url: "",
      headers: { get: (k) => (k.toLowerCase() === "content-type" ? contentType : null) },
      body: {
        getReader: () => ({
          read: async () => (sent ? { done: true, value: undefined } : ((sent = true), { done: false, value: buf })),
          cancel: async () => {},
        }),
        cancel: async () => {},
      },
    };
  };

  const fetchImpl = async (url) => {
    if (url.endsWith("index.m3u8")) return { ...makeResponse(mediaList), url };
    return { ...makeResponse(corruptTs, "video/mp2t"), url };
  };

  assert.equal(await probeStream("https://cdn.example.com/index.m3u8", { fetchImpl, live: true }), null);
});

test("GET /api/v1/content/uhd-4k advertises only verified >= 2160p streams", async () => {
  const express = require("express");
  const http = require("node:http");
  const contentRoutes = require("../src/routes/content.routes");
  const app = express();
  app.use("/api/v1/content", contentRoutes);
  const server = http.createServer(app);
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = server.address();
    const res = await fetch(`http://127.0.0.1:${port}/api/v1/content/uhd-4k`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.equal(body.success, true);
    assert.equal(body.data.verifiedMinHeightPx, 2160);
    assert.ok(Array.isArray(body.data.items));
    for (const item of body.data.items) {
      assert.ok(item.verifiedHeightPx >= 2160);
    }
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});

test("streamwish ACTIVE_PACKER_MIRRORS keeps only active mirrors", () => {
  const { ACTIVE_PACKER_MIRRORS } = require("../src/utils/resolvers/streamwish.resolver");
  assert.ok(ACTIVE_PACKER_MIRRORS.includes("asnwish.com"));
  assert.ok(ACTIVE_PACKER_MIRRORS.includes("cdnwish.com"));
  assert.equal(ACTIVE_PACKER_MIRRORS.includes("callistanise.com"), false);
  assert.equal(ACTIVE_PACKER_MIRRORS.includes("smoothpre.com"), false);
});

test("extractVoe returns CAPTCHA_BLOCKED sentinel on altcha/gate pages so callers fail fast", async () => {
  const http = require("node:http");
  const { extractVoe, CAPTCHA_BLOCKED } = require("../src/utils/resolvers/voe.resolver");
  const server = http.createServer((_req, res) => {
    res.writeHead(200, { "Content-Type": "text/html" });
    res.end("<html><title>Confirm you're human</title><div class='gate-panel'><altcha-widget></altcha-widget></div></html>");
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  try {
    const { port } = server.address();
    const result = await extractVoe(`http://127.0.0.1:${port}/e/demo`);
    assert.equal(result, CAPTCHA_BLOCKED);
  } finally {
    await new Promise((resolve) => server.close(resolve));
  }
});
