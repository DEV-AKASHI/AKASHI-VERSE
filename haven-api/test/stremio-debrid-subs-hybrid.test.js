const test = require("node:test");
const assert = require("node:assert/strict");
const http = require("node:http");
const express = require("express");

const subs = require("../src/services/subtitles.service");
const rd = require("../src/services/realdebrid.service");
const openPlayer = require("../src/services/openplayer-live.service");
const uhd4k = require("../src/services/uhd4k.service");
const debridRoutes = require("../src/routes/debrid.routes");

test("subtitles language matchers separate Spanish, English, and Czech cleanly", () => {
  assert.equal(subs.isSpanishLang("spa"), true);
  assert.equal(subs.isSpanishLang("es-mx"), true);
  assert.equal(subs.isSpanishLang("ces"), false);
  assert.equal(subs.isSpanishLang("por"), false);
  assert.equal(subs.isEnglishLang("eng"), true);
  assert.equal(subs.isEnglishLang("en"), true);
  assert.equal(subs.isEnglishLang("fra"), false);
});

test("parseSubtitleCues and translateCues preserve exact WebVTT timestamps", async () => {
  const srt = [
    "1",
    "00:00:01,200 --> 00:00:03,500",
    "<i>Hello world.</i>",
    "",
    "2",
    "00:00:04,000 --> 00:00:06,250",
    "Run away now!",
  ].join("\n");

  const cues = subs.parseSubtitleCues(srt);
  assert.equal(cues.length, 2);
  assert.equal(cues[0].timing, "00:00:01.200 --> 00:00:03.500");
  assert.equal(cues[0].text, "Hello world.");

  const translated = await subs.translateCues(cues, {
    translateFn: async () => "[[0]] Hola mundo.\n[[1]] ¡Huye ahora!",
  });
  assert.equal(translated[0].timing, "00:00:01.200 --> 00:00:03.500");
  assert.equal(translated[0].text, "Hola mundo.");
  assert.equal(translated[1].text, "¡Huye ahora!");

  const vtt = subs.buildWebVtt(translated);
  assert.ok(vtt.startsWith("WEBVTT\n\n00:00:01.200 --> 00:00:03.500\nHola mundo."));
});

test("realdebrid parseTorrentioStream prioritizes 2160p HDR Latino over CAM/AV1", () => {
  const hashA = "a".repeat(40);
  const hashB = "b".repeat(40);
  const uhdLatino = rd.parseTorrentioStream({
    name: "Torrentio\n4k HDR",
    title: "Movie 2025 2160p WEB-DL HDR10 Latino\n👤 200 💾 9.5 GB\n🇲🇽 / 🇬🇧",
    infoHash: hashA,
    fileIdx: 0,
  });
  const camLow = rd.parseTorrentioStream({
    name: "Torrentio\n720p",
    title: "Movie 2025 HDCAM\n👤 10 💾 1.2 GB",
    infoHash: hashB,
    fileIdx: 0,
  });
  assert.equal(uhdLatino.heightPx, 2160);
  assert.equal(uhdLatino.language, "Español Latino");
  assert.ok(uhdLatino.score > camLow.score + 500);
});

test("POST /api/v1/debrid/verify rejects empty token with 401 and no-store", async () => {
  const app = express();
  app.use(express.json());
  app.use("/api/v1/debrid", debridRoutes);
  const server = http.createServer(app);
  await new Promise((r) => server.listen(0, "127.0.0.1", r));
  try {
    const { port } = server.address();
    const res = await fetch(`http://127.0.0.1:${port}/api/v1/debrid/verify`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ token: "short" }),
    });
    assert.equal(res.status, 401);
    assert.equal(res.headers.get("cache-control"), "no-store");
  } finally {
    await new Promise((r) => server.close(r));
  }
});

test("openplayer mapOpenPlayerChannel maps official embed URLs safely and rejects invalid hosts", () => {
  const ok = openPlayer.mapOpenPlayerChannel({
    name: "ESPN 1",
    img: "https://i.imgur.com/87dW6fs.png",
    category: "DEPORTES",
    embed: "https://openplayer.sbs/e/channel/ef7h43deti",
  });
  assert.equal(ok.type, "embed");
  assert.equal(ok.hybrid, true);
  assert.equal(ok.category, "Deportes");
  assert.equal(ok.headers["X-Haven-Playback"], "embed");

  const bad = openPlayer.mapOpenPlayerChannel({
    name: "Fake",
    embed: "https://evil.example/e/channel/abc",
  });
  assert.equal(bad, null);
});

test("uhd4k catalog has >= 20 verified >= 2160p titles and supports ?q= filtering", async () => {
  const contentRoutes = require("../src/routes/content.routes");
  assert.ok(uhd4k.getCatalog().length >= 20, `expected >= 20 4K titles, got ${uhd4k.getCatalog().length}`);
  const app = express();
  app.use("/api/v1/content", contentRoutes);
  const server = http.createServer(app);
  await new Promise((r) => server.listen(0, "127.0.0.1", r));
  try {
    const { port } = server.address();
    const res = await fetch(`http://127.0.0.1:${port}/api/v1/content/uhd-4k?q=nasa`);
    assert.equal(res.status, 200);
    const body = await res.json();
    assert.ok(body.data.items.length >= 3);
    assert.ok(body.data.items.every((i) => i.verifiedHeightPx >= 2160));
  } finally {
    await new Promise((r) => server.close(r));
  }
});
