const cheerio = require("cheerio");
const { URL } = require("node:url");
const { ApiError } = require("./api-error");
const { rememberResolvedHeaders } = require("./resolved-headers");
const { chooseMediaCandidate, isAdResource } = require('./media-candidates');
const {
  fetchHtmlWithHeaders,
  findFirstUrl,
  isLikelyVideoUrl,
  normalizeExtractedUrl,
} = require("./http");

// Shared browser instance
const { getBrowser, acquireSlot, releaseSlot } = require("./browser");

// yt-dlp high-speed resolver
const ytdlpResolver = require("./resolvers/ytdlp.resolver");

const { axiosGet } = require("./resolver-helpers");
// Modular high-performance resolvers
const { extractVoe, CAPTCHA_BLOCKED } = require("./resolvers/voe.resolver");
const { extractStreamwish } = require("./resolvers/streamwish.resolver");
const { extractStreamtape } = require("./resolvers/streamtape.resolver");
const { extractNupload } = require("./resolvers/nupload.resolver");

const DEBUG_MODE =
  process.env.DEBUG_RESOLVER === "true" ||
  process.env.DEBUG_DOWNLOAD === "true";

function debugLog(server, message, data) {
  if (!DEBUG_MODE) {
    return;
  }
  const timestamp = new Date().toISOString();
  const header = `[${timestamp}] [${server}] ${message}`;
  if (data) {
    console.log(header, typeof data === "string" ? data.slice(0, 500) : data);
  } else {
    console.log(header);
  }
}

function getRefererForUrl(url) {
  try {
    const parsed = new URL(url);
    return `${parsed.origin}/`;
  } catch (_error) {
    return "https://www.pelisplushd.la/";
  }
}

async function resolveEmbedWithPuppeteer(url, referer, { signal } = {}) {
  debugLog("Puppeteer", "Resolving URL", url);
  await acquireSlot({ signal });
  let page = null;
  const abortPage = () => { if (page) void page.close({ runBeforeUnload: false }).catch(() => {}); };
  signal?.addEventListener('abort', abortPage, { once: true });
  try {
    const browser = await getBrowser();
    signal?.throwIfAborted();
    page = await browser.newPage();
    signal?.throwIfAborted();
    page.on('popup', popup => { void popup.close().catch(() => {}); });

    await page.setUserAgent(
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
    );

    if (referer) {
      await page.setExtraHTTPHeaders({ Referer: referer });
    }

    // 1. Activar interceptación de peticiones de red
    await page.setRequestInterception(true);

    const networkUrls = new Set();
    const interceptedSubtitles = [];
    page.on("request", (req) => {
      const rUrl = req.url();
      const type = req.resourceType();
      if (isAdResource(rUrl)) { void req.abort().catch(() => {}); return; }

      // Capturar pistas de subtítulos (.vtt / .srt) reales
      if (/\.(?:vtt|srt)(?:\?|#|$)/i.test(rUrl) && !rUrl.startsWith("blob:")) {
        if (!interceptedSubtitles.some((s) => s.url === rUrl)) {
          interceptedSubtitles.push({
            url: rUrl,
            language: /en|eng/i.test(rUrl) ? "en" : "es",
            label: /en|eng/i.test(rUrl) ? "Inglés" : "Español",
          });
        }
      }

      // Capturar la URL del stream de video objetivo
      const isMedia = /\.(?:m3u8|mp4)(?:\?|#|$)/i.test(rUrl);
      if (
        type !== "document" &&
        isMedia &&
        isLikelyVideoUrl(rUrl) &&
        !rUrl.startsWith("blob:") &&
        !rUrl.includes("blank")
      ) {
        networkUrls.add(rUrl);
        rememberResolvedHeaders(rUrl, req.headers());
      }

      // 2. Bloquear elementos pesados que no aportan a la extracción
      const blockTypes = ["image", "stylesheet", "font"];
      if (blockTypes.includes(type)) {
        req.abort();
        return;
      }

      // 3. Bloquear únicamente dominios de publicidad invasiva (NO bloquear scripts del reproductor como main.js)
      const isAd =
        /(google-analytics|doubleclick|adsterra|exoclick|popads|propellerads|clickadu|popcash|adnxs|mgid|outbrain|taboola|histats|amung|jads|ero-advertising|realsrv|admaven|coinhive|monetize|adshost|adsrv|a\.bestcontent|a\.shorte)/i.test(
          rUrl,
        );
      if (isAd) {
        req.abort();
        return;
      }

      req.continue();
    });

    // Wait for page to load
    await page.goto(url, { waitUntil: "networkidle2", timeout: 7000 });

    // Attempt to click play buttons to trigger video load
    try {
      const playBtnSelectors =
        ".play-button, button, .vjs-big-play-button, [role='button'], .jw-icon-display, .plyr__control--overlaid";
      const playBtn = await page.$(playBtnSelectors);
      if (playBtn) await playBtn.click();
    } catch (e) {}

    // Wait for potential JS to execute and requests to fire
    await new Promise((r) => setTimeout(r, 2000));

    // Try clicking inside iframes (common in SPAs like new Filemoon)
    if (networkUrls.size === 0) {
      for (const frame of page.frames()) {
        try {
          const playBtn = await frame.$(
            ".play-button, button, .vjs-big-play-button, [role='button'], .jw-icon-display, .plyr__control--overlaid",
          );
          if (playBtn) await playBtn.click();
        } catch (e) {}
      }
      await new Promise((r) => setTimeout(r, 2000));
    }

    signal?.throwIfAborted();
    const configured = [];
    for (const frame of page.frames()) {
      try {
        if (isAdResource(frame.url())) continue;
        const allowNativeVideo = new URL(frame.url()).origin === new URL(url).origin;
        const sources = await frame.evaluate(allowNative => {
          const urls = [];
          const add = value => { if (typeof value === 'string' && value) urls.push(value); };
          try { if (typeof window.jwplayer === 'function') {
            const item = window.jwplayer().getPlaylistItem?.();
            add(item?.file);
            for (const source of item?.sources || []) add(source.file || source.src);
          } } catch { /* A player still initializing must not hide native sources. */ }
          try { if (typeof window.videojs?.getPlayers === 'function') {
            for (const player of Object.values(window.videojs.getPlayers())) {
              if (player.ads?.isInAdMode?.()) continue;
              for (const source of player.currentSources?.() || []) add(source.src);
            }
          } } catch { /* Inspect native video sources below. */ }
          for (const video of allowNative ? document.querySelectorAll('video') : []) {
            if (video.closest('.ima-ad-container, .vjs-ad-playing, .jw-flag-ads, [data-ad-container]')) continue;
            add(video.getAttribute('src'));
            for (const source of video.querySelectorAll('source')) add(source.getAttribute('src'));
          }
          return urls.map(value => { try { return new URL(value, location.href).href; } catch { return ''; } });
        }, allowNativeVideo);
        configured.push(...sources);
      } catch { /* Inspect the other player frames independently. */ }
    }
    const mainSource = chooseMediaCandidate({ configured });
    if (mainSource) return mainSource;
    if (configured.filter(value => isLikelyVideoUrl(value) && !isAdResource(value)).length > 1) return null;

    const html = await page.content();

    debugLog("Puppeteer", "Fetched HTML length", html.length);

    const $ = cheerio.load(html);

    // Try many patterns
    const patterns = [
      /sources?\s*:\s*\[\s*\{[^}]*(?:file|src)\s*:\s*['"]([^'"]+)['"]/i,
      /video\s*src\s*=\s*["']([^"']+)["']/i,
      /source\s+src\s*=\s*["']([^"']+)["']/i,
    ];

    for (const pattern of patterns) {
      const match = html.match(pattern);
      if (match && match[1] && chooseMediaCandidate({ configured: [match[1]] })) {
        debugLog("Puppeteer", "Found URL", match[1]);
        return match[1];
      }
    }

    // Try video element
    const videoSrc = $("video").attr("src");
    if (videoSrc && chooseMediaCandidate({ configured: [videoSrc] })) {
      return videoSrc;
    }

    return null;
  } catch (err) {
    debugLog("Puppeteer", "Error", err.message);
    return null;
  } finally {
    signal?.removeEventListener('abort', abortPage);
    if (page) {
      await page.close({ runBeforeUnload: false }).catch(() => {});
    }
    releaseSlot();
  }
}

async function resolveVidhideUrl(url, referer) {
  debugLog("Vidhide", "Resolving URL", url);
  try {
    const { html, headers } = await fetchHtmlWithHeaders(url, referer);
    debugLog("Vidhide", "Fetched HTML length", html.length);

    const extracted = findFirstUrl(html, [
      /sources?\s*:\s*\[\s*\{[^}]*(?:file|src)\s*:\s*["'](https?:\/\/[^"']+)["']/i,
      /"file"\s*:\s*"([^"]+)"/i,
      /"source"\s*:\s*"([^"]+)"/i,
      /file\s*:\s*'([^']+)'/i,
      /setup\([^)]*file[^)]*\)/i,
    ]);

    if (extracted) {
      debugLog("Vidhide", "Found URL", extracted);
      return extracted;
    }

    debugLog("Vidhide", "No URL found");
    return null;
  } catch (err) {
    debugLog("Vidhide", "Error", err.message);
    return null;
  }
}

async function resolveMp4UploadUrl(url, referer) {
  debugLog("Mp4Upload", "Resolving URL", url);
  try {
    let embedUrl = url;
    const parsed = new URL(url);
    const pathname = parsed.pathname.toLowerCase();
    if (!pathname.includes("embed") && !pathname.endsWith(".html")) {
      const slug = pathname.split("/").filter(Boolean).pop();
      if (slug) embedUrl = `https://www.mp4upload.com/embed-${slug}.html`;
    }

    const { html } = await fetchHtmlWithHeaders(embedUrl, referer);
    debugLog("Mp4Upload", "Fetched HTML length", html.length);

    // El stream va inline en el HTML: player.src({ type: "video/mp4", src: "..." })
    const extracted = findFirstUrl(html, [
      /player\.src\s*\(\s*\{[\s\S]*?src\s*:\s*["']([^"']+)["']/i,
      /player\.src\s*\(\s*["']([^"']+)["']/i,
      /data-file\s*=\s*["']([^"']+)["']/i,
      /data-video\s*=\s*["']([^"']+)["']/i,
      /video(?:\d+)?\s*=\s*["']([^"']+\.mp4[^"']+)["']/i,
    ]);

    if (extracted) {
      debugLog("Mp4Upload", "Found URL", extracted);
      return extracted;
    }

    debugLog("Mp4Upload", "No URL found");
    return null;
  } catch (err) {
    debugLog("Mp4Upload", "Error", err.message);
    return null;
  }
}

async function resolveHqqUrl(url, referer) {
  debugLog("Hqq/Netu", "Resolving URL", url);
  try {
    const { html } = await fetchHtmlWithHeaders(url, referer);
    debugLog("Hqq/Netu", "Fetched HTML length", html.length);

    const extracted = findFirstUrl(html, [
      /sources?\s*:\s*\[\s*\{[^}]*file\s*:\s*["'](https?:\/\/[^"']+)["']/i,
      /file\s*:\s*"([^"]+\.mp4[^"]*)"/i,
      /video(?:\d+)?\s*=\s*["']([^"']+\.mp4[^"']+)["']/i,
    ]);

    if (extracted) {
      debugLog("Hqq/Netu", "Found URL", extracted);
      return extracted;
    }

    debugLog("Hqq/Netu", "No URL found");
    return null;
  } catch (err) {
    debugLog("Hqq/Netu", "Error", err.message);
    return null;
  }
}

async function resolveMixdropUrl(url, referer) {
  debugLog("Mixdrop", "Resolving URL", url);
  try {
    const { html } = await fetchHtmlWithHeaders(url, referer);
    debugLog("Mixdrop", "Fetched HTML length", html.length);

    const patterns = [
      /MDCore\.wurl\s*=\s*"([^"]+)"/i,
      /MDCore\.vsrc\s*=\s*"([^"]+)"/i,
      /MDCore\.source\s*=\s*"([^"]+)"/i,
      /\|MDCore\|[^|]*\|wurl\|[^|]*\|(https?[^|]+)/i,
      /(https?:\/\/[a-z0-9]+\.mixdrop\.[a-z]+\/[^\s"'<>]+\.mp4[^\s"'<>]*)/i,
      /(https?:\/\/[a-z0-9]+\.mxdcontent\.[a-z]+\/[^\s"'<>]+\.mp4[^\s"'<>]*)/i,
      /"(https?:\/\/[^"]+\.mp4[^"]*)"/i,
      /\/\/(s-delivery\d+[^\s"']+\.mp4[^\s"']*)/i,
    ];

    for (const pattern of patterns) {
      const match = html.match(pattern);
      if (match && match[1]) {
        let candidate = match[1];
        if (candidate.startsWith("//")) {
          candidate = `https:${candidate}`;
        }
        if (isLikelyVideoUrl(candidate)) {
          debugLog("Mixdrop", "Found URL", candidate);
          return normalizeExtractedUrl(candidate);
        }
      }
    }

    debugLog("Mixdrop", "No URL found in HTML");
    return null;
  } catch (err) {
    debugLog("Mixdrop", "Error", err.message);
    return null;
  }
}

async function resolveDoodstreamUrl(url, referer) {
  debugLog("Doodstream", "Resolving URL", url);
  try {
    let embedUrl = url.replace(/\/d\//, "/e/");
    const { html } = await fetchHtmlWithHeaders(embedUrl, referer, {}, 5500);
    debugLog("Doodstream", "Fetched HTML length", html.length);

    if (/Just a moment|cf-challenge|turnstile|Attention Required|altcha-widget/i.test(html)) {
      debugLog("Doodstream", "Anti-bot/CAPTCHA challenge detected - failing fast", null);
      return CAPTCHA_BLOCKED;
    }

    const passMatch = html.match(/\/pass_md5\/[^'"\s]+/i);
    if (passMatch) {
      const passUrl = `https://${new URL(embedUrl).hostname}${passMatch[0]}`;
      debugLog("Doodstream", "Fetching pass_md5 token", passUrl);

      const tokenResponse = await fetchHtmlWithHeaders(passUrl, embedUrl);
      const tokenUrl = tokenResponse.html.trim();

      if (
        tokenUrl &&
        (tokenUrl.startsWith("http") || tokenUrl.startsWith("//"))
      ) {
        const chars =
          "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        let randomStr = "";
        for (let i = 0; i < 10; i++) {
          randomStr += chars.charAt(Math.floor(Math.random() * chars.length));
        }
        const expiry = Date.now();
        const directUrl = `${tokenUrl}${randomStr}?token=${passMatch[0].split("/").pop()}&expiry=${expiry}`;
        debugLog("Doodstream", "Constructed direct URL", directUrl);
        return directUrl;
      }
    }

    const extracted = findFirstUrl(html, [
      /(https?:\/\/[^\s"'<>]+\.mp4[^\s"'<>]*)/i,
      /(https?:\/\/[^\s"'<>]+\.m3u8[^\s"'<>]*)/i,
      /"file"\s*:\s*"([^"]+)"/i,
      /source\s*src\s*=\s*["']([^"']+)["']/i,
    ]);

    if (extracted) {
      debugLog("Doodstream", "Found fallback URL", extracted);
      return extracted;
    }

    debugLog("Doodstream", "No URL found");
    return null;
  } catch (err) {
    debugLog("Doodstream", "Error", err.message);
    return null;
  }
}

async function resolveDroploadUrl(url, referer) {
  debugLog("Dropload", "Resolving URL", url);
  try {
    const { html } = await fetchHtmlWithHeaders(url, referer);
    debugLog("Dropload", "Fetched HTML length", html.length);

    const extracted = findFirstUrl(html, [
      /(https?:\/\/[^\s"'<>]+\.m3u8[^\s"'<>]*)/i,
      /sources?\s*:\s*\[\s*\{[^}]*(?:file|src)\s*:\s*["'](https?:\/\/[^"']+)["']/i,
      /file\s*:\s*["'](https?:[^\s"']+)["']/i,
      /"file"\s*:\s*"([^"]+)"/i,
      /"source"\s*:\s*"([^"]+)"/i,
      /player\.config\s*=\s*\{[^}]*file\s*:\s*["']([^"']+)["']/i,
      /player\.setup\(\{[^}]*file\s*:\s*["']([^"']+)["']/i,
      /(https?:\/\/[^\s"'<>]+\.mp4[^\s"'<>]*)/i,
    ]);

    if (extracted && !extracted.startsWith("blob:")) {
      debugLog("Dropload", "Found URL", extracted);
      return extracted;
    }

    const dataMatch = html.match(
      /data-src=["']([^"']+\.(?:m3u8|mp4)[^"']*)["']/i,
    );
    if (dataMatch && dataMatch[1] && !dataMatch[1].startsWith("blob:")) {
      debugLog("Dropload", "Found data-src URL", dataMatch[1]);
      return normalizeExtractedUrl(dataMatch[1]);
    }

    debugLog("Dropload", "No URL found in HTML");
    return null;
  } catch (err) {
    debugLog("Dropload", "Error", err.message);
    return null;
  }
}

function extractJkPlayerMedia(html) {
  if (!html || typeof html !== "string") return null;
  const matches = html.match(/https?:\/\/[^"'\s<>\\]+\.(?:m3u8|mp4)(?:\?[^"'\s<>\\]*)?/gi) || [];
  for (const raw of matches) {
    const candidate = normalizeExtractedUrl(raw);
    if (candidate && isLikelyVideoUrl(candidate) && !isAdResource(candidate)) {
      return candidate;
    }
  }
  return null;
}

async function resolveJkPlayerUrl(url, referer, { signal, _depth = 0 } = {}) {
  debugLog("JKPlayer", "Resolving URL", url);
  try {
    const ua = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36";
    const effReferer = referer || "https://jkanime.net/";
    const res = await axiosGet(url, {
      signal,
      timeout: 5000,
      maxRedirects: 5,
      headers: { "User-Agent": ua, Referer: effReferer },
    });
    const html = String(res.data || "");
    const direct = extractJkPlayerMedia(html);
    if (direct) {
      rememberResolvedHeaders(direct, { Referer: effReferer, "User-Agent": ua });
      return direct;
    }
    if (_depth < 1) {
      const iframeMatch = html.match(/<iframe[^>]+src=["'](https?:\/\/[^"']+)["']/i);
      if (iframeMatch && iframeMatch[1] && !isAdResource(iframeMatch[1]) && iframeMatch[1] !== url) {
        return await resolveEmbedUrl(iframeMatch[1], url, { signal, _depth: _depth + 1 });
      }
    }
    return null;
  } catch (err) {
    if (signal?.aborted) throw err;
    debugLog("JKPlayer", "Error", err.message);
    return null;
  }
}

async function resolveEmbedUrl(url, parentUrl = null, { signal, _depth = 0 } = {}) {
  signal?.throwIfAborted();
  if (isAdResource(url)) return null;
  if (!url) {
    return null;
  }

  let parsed;
  try {
    parsed = new URL(url);
  } catch (_error) {
    return url;
  }

  const host = parsed.hostname.replace(/^www\./, "").toLowerCase();
  const pathname = parsed.pathname.toLowerCase();
  if (["http:", "https:"].includes(parsed.protocol) && /\.(mp4|m3u8|mpd|webm)$/i.test(pathname)) return url;
  const referer = getRefererForUrl(parentUrl || url);

  debugLog("resolveEmbed", `Host: ${host}, Path: ${pathname}`, url);

  // 0. Fast-fail for known-dead player.php URLs, non-stream file download hosts, and empty SPA embeds
  if (
    (/player\.(poseidonhd|poseidonhd2)/i.test(host) && /player\.php/i.test(pathname)) ||
    /(?:^|\.)mediafire\.com$/i.test(host) ||
    /(?:^|\.)byse[a-z0-9-]*\.[a-z]+$/i.test(host)
  ) {
    debugLog("resolveEmbed", "Known non-playable host, returning null", url);
    return null;
  }

  // 0.5. Fast HTTP unwrap for JKPlayers download/redirect wrappers (c1.jkplayers.com/d/...)
  if (/(?:^|\.)jkplayers\.com$/i.test(host)) {
    if (_depth >= 1) return null;
    try {
      const res = await axiosGet(url, {
        signal,
        timeout: 4500,
        maxRedirects: 5,
        headers: {
          "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36",
          Referer: "https://jkanime.net/",
        },
      });
      const finalUrl = res.request?.res?.responseUrl || "";
      if (finalUrl && finalUrl !== url && !/(?:^|\.)jkplayers\.com$/i.test(new URL(finalUrl).hostname)) {
        return await resolveEmbedUrl(finalUrl, url, { signal, _depth: _depth + 1 });
      }
    } catch (err) {
      if (signal?.aborted) throw err;
    }
    return null;
  }

  // 0.75. Fast HTTP resolver for JKAnime native players (/jkplayer/um, /jkplayer/umv, /jkplayer/tengu)
  if (/(?:^|\.)jkanime\.(?:net|org)$/i.test(host) && pathname.includes("/jkplayer/")) {
    const resolved = await resolveJkPlayerUrl(url, "https://jkanime.net/", { signal, _depth });
    if (resolved) return resolved;
    return null;
  }

  // 0.85. Fast HTTP resolver for Nupload (nupload.my / nupload.me -> ibra.lat HLS)
  if (/(?:^|\.)nupload\.(?:my|me|to|co|cc|tv)$/i.test(host)) {
    const resolved = await extractNupload(url, parentUrl || referer, { signal });
    if (resolved) return resolved;
    return null;
  }

  // 1. High Performance Modular Resolvers (StreamWish / HGCloud / VidHide / FileLions / EarnVids family)
  if (
    /wish|awish|playnix|medix|niramirus|kravaxxa|davioad|haxlopp|tryzendm|dumbalag|dhcplay|hgcloud|hglink|hgplay|hglamioz|vidhide|filelions|earnvids|smoothpre|callistanise|dingtezuni|minochinos/i.test(
      host,
    )
  ) {
    const resolved = await extractStreamwish(url, { signal });
    if (resolved) return resolved;
  }

  if (/streamtape/i.test(host)) {
    const resolved = await extractStreamtape(url, { signal });
    if (resolved) return resolved;
  }

  if (
    /voe|launchreliant|alejandro|diananature|jilliandescribe|christopheruntil|walterpretty|yodelswart|richardsign|robertorder|donaldline/i.test(
      host,
    )
  ) {
    const resolved = await extractVoe(url, { signal });
    if (resolved === CAPTCHA_BLOCKED) return null;
    if (resolved) return resolved;
  }

  // 2. Specific Inline Resolvers
  if (/hqq\.tv|netu|waaw/i.test(host)) {
    const resolved = await resolveHqqUrl(url, referer);
    if (resolved) return resolved;
  }

  if (/vidhide/i.test(host)) {
    const resolved = await resolveVidhideUrl(url, referer);
    if (resolved) return resolved;
  }

  if (/mixdrop|mxdcontent/i.test(host)) {
    const resolved = await resolveMixdropUrl(url, referer);
    if (resolved) return resolved;
  }

  if (/dood|dstream|ds2play|doods/i.test(host)) {
    const resolved = await resolveDoodstreamUrl(url, referer);
    if (resolved === CAPTCHA_BLOCKED) return null;
    if (resolved) return resolved;
  }

  if (/dropload|dr0pstream|drop\.download/i.test(host)) {
    const resolved = await resolveDroploadUrl(url, referer);
    if (resolved) return resolved;
  }

  if (/mp4upload/i.test(host)) {
    debugLog("resolveEmbed", "Using MP4Upload resolver", null);
    if (!pathname.includes("embed") && !pathname.endsWith(".html")) {
      const slug = pathname.split("/").filter(Boolean).pop();
      if (slug) {
        url = `https://www.mp4upload.com/embed-${slug}.html`;
        debugLog(
          "resolveEmbed",
          `Converted MP4Upload download URL to embed: ${url}`,
          null,
        );
      }
    }
    const resolved = await resolveMp4UploadUrl(url, referer);
    if (resolved) return resolved;
    return null;
  }

  // 2.5. yt-dlp High-Speed Resolver (as fallback before Puppeteer)
  if (ytdlpResolver.isAvailable) {
    const ytdlpResolved = await ytdlpResolver.extractWithYtdlp(url, referer, { signal });
    if (ytdlpResolved) return ytdlpResolved;
  }

  // 3. Single Puppeteer Fallback
  const isProtectedSite =
    /wish|playnix|medix|niramirus|kravaxxa|davioad|haxlopp|tryzendm|dumbalag|dhcplay|hglink|vidhide|voe|mixdrop|dood|dropload/i.test(
      host,
    );
  debugLog(
    "resolveEmbed",
    isProtectedSite
      ? "Using Puppeteer for protected site"
      : "Trying Puppeteer fallback",
    null,
  );
  signal?.throwIfAborted();
  const puppeteerResolved = await resolveEmbedWithPuppeteer(url, referer, { signal });
  if (puppeteerResolved) {
    return puppeteerResolved;
  }

  return null;
}

module.exports = {
  resolveStreamwishUrl: extractStreamwish,
  resolveStreamtapeUrl: extractStreamtape,
  resolveVoeUrl: extractVoe,
  resolveVidhideUrl,
  resolveHqqUrl,
  resolveMixdropUrl,
  resolveDoodstreamUrl,
  resolveDroploadUrl,
  resolveEmbedWithPuppeteer,
  resolveEmbedUrl,
  extractJkPlayerMedia,
};
