/** Bounded playback probe: a 200/HEAD response alone is not evidence of usable media. */
async function probeStream(url, { headers = {}, timeoutMs = 6000, fetchImpl = fetch, onFailure = () => {}, signal, live = false } = {}) {
  const deadline = Date.now() + timeoutMs;
  async function sample(target, binary = false) {
    if (signal?.aborted || Date.now() >= deadline) return null;
    const controller = new AbortController();
    const abort = () => controller.abort();
    signal?.addEventListener('abort', abort, { once: true });
    const timer = setTimeout(() => controller.abort(), Math.max(1, deadline - Date.now()));
    try {
      const response = await fetchImpl(target, { signal: controller.signal,
        headers: { 'User-Agent': 'Mozilla/5.0 (compatible; Haven/1.0)', ...headers,
          ...(binary ? { Range: 'bytes=0-16383' } : {}) } });
      if (!response.ok) {
        onFailure({ stage: 'http', host: new URL(target).hostname, status: response.status });
        await response.body?.cancel(); return null;
      }
      const reader = response.body?.getReader();
      if (!reader) return null;
      const chunks = [];
      let size = 0;
      const limit = binary ? 16384 : 262144;
      try {
        while (size < limit) {
          const { done, value } = await reader.read();
          if (done) break;
          const chunk = Buffer.from(value).subarray(0, limit - size);
          chunks.push(chunk); size += chunk.length;
        }
      } finally { await reader.cancel().catch(() => {}); }
      const bytes = Buffer.concat(chunks);
      if (!bytes.length) return null;
      const prefix = bytes.subarray(0, 100).toString().trim().toLowerCase();
      if (prefix.startsWith('<!doctype') || prefix.startsWith('<html') || prefix.startsWith('{"error')) return null;
      return { bytes, base: response.url || target, type: response.headers.get('content-type') || '' };
    } catch (error) {
      onFailure({ stage: 'fetch', host: new URL(target).hostname, code: error.cause?.code || error.code || error.name });
      return null;
    } finally { clearTimeout(timer); signal?.removeEventListener('abort', abort); }
  }
  async function playlist(target, depth = 0) {
    if (depth > 2 || Date.now() >= deadline) return null;
    const result = await sample(target);
    if (!result) return null;
    const text = result.bytes.toString('utf8').replace(/^\uFEFF/, '').trim();
    if (!text.startsWith('#EXTM3U')) return null;
    if (/#EXT-X-KEY:.*(?:METHOD=SAMPLE-AES|KEYFORMAT="(?!identity))/i.test(text)) return null;
    if (live && lines_has_endlist(text)) return null;
    const lines = text.split(/\r?\n/).map(line => line.trim()).filter(Boolean);
    const audioRenditions = [];
    if (live) {
      for (const line of lines) {
        if (!line.startsWith('#EXT-X-MEDIA:') || !/TYPE=AUDIO/i.test(line)) continue;
        const uriMatch = line.match(/URI="([^"]+)"/i);
        if (uriMatch?.[1]) {
          audioRenditions.push({
            url: new URL(uriMatch[1], result.base).href,
            isDefault: /DEFAULT=YES/i.test(line),
          });
        }
      }
      audioRenditions.sort((a, b) => Number(b.isDefault) - Number(a.isDefault));
    }
    const variants = [];
    lines.forEach((line, index) => {
      if (!line.startsWith('#EXT-X-STREAM-INF:')) return;
      const next = lines.slice(index + 1).find(value => !value.startsWith('#'));
      const resMatch = line.match(/RESOLUTION=(\d+)x(\d+)/i);
      if (next) variants.push({ url: new URL(next, result.base).href,
        width: Number(resMatch?.[1] || 0),
        height: Number(resMatch?.[2] || 0),
        bandwidth: Number(line.match(/(?:^|,)BANDWIDTH=(\d+)/i)?.[1] || 0) });
    });
    if (variants.length) {
      if (live && audioRenditions.length) {
        let audioOk = false;
        for (const rendition of audioRenditions.slice(0, 2)) {
          const checkedAudio = await playlist(rendition.url, depth + 1);
          if (checkedAudio?.playable) {
            audioOk = true;
            break;
          }
        }
        if (!audioOk) {
          onFailure({ stage: 'hls-audio-rendition', host: new URL(target).hostname });
          return null;
        }
      }
      variants.sort((a, b) => b.height - a.height || b.width - a.width || b.bandwidth - a.bandwidth);
      for (const variant of variants.slice(0, 3)) {
        const checked = await playlist(variant.url, depth + 1);
        if (checked) return {
          ...checked,
          maxWidth: variant.width || checked.maxWidth || 0,
          maxHeight: variant.height || checked.maxHeight || 0,
          format: 'hls',
        };
      }
      return null;
    }
    const segment = lines.filter(line => !line.startsWith('#')).at(-2) || lines.find(line => !line.startsWith('#'));
    if (!segment) return null;
    const data = await sample(new URL(segment, result.base).href, true);
    if (!data || /text\/html|application\/json/i.test(data.type)) return null;
    const head = data.bytes.subarray(4, 8).toString();
    const isTransportStream = data.bytes[0] === 0x47 && (data.bytes.length < 376 || data.bytes[188] === 0x47);
    const isFragment = ['ftyp', 'styp', 'moof', 'sidx'].includes(head);
    const encrypted = /#EXT-X-KEY:.*METHOD=AES-128/i.test(text);
    if (encrypted) {
      const keyMatch = text.match(/#EXT-X-KEY:[^\r\n]*URI="([^"]+)"/i);
      if (keyMatch && keyMatch[1]) {
        const keyUrl = new URL(keyMatch[1], result.base).href;
        const keyData = await sample(keyUrl, true);
        if (!keyData || keyData.bytes.length < 16 || /text\/html|application\/json|text\/plain/i.test(keyData.type)) {
          onFailure({ stage: 'hls-key', host: new URL(keyUrl).hostname });
          return null;
        }
      }
    }
    if (!isTransportStream && !isFragment && !encrypted) {
      onFailure({ stage: 'segment-format', host: new URL(segment, result.base).hostname,
        type: data.type, prefix: data.bytes.subarray(0, 8).toString('hex') });
      return null;
    }
    return { playable: true, maxWidth: 0, maxHeight: 0, format: 'hls' };
  }
  try {
    if (/\.m3u8(?:$|\?)/i.test(url)) return await playlist(url);
    if (/\.mpd(?:$|\?)/i.test(url)) {
      const manifest = await sample(url);
      if (!manifest) return null;
      const xml = manifest.bytes.toString('utf8');
      if (!/<(?:\w+:)?MPD\b/i.test(xml) || /<ContentProtection\b/i.test(xml)) return null;
      const basePath = xml.match(/<BaseURL[^>]*>([^<]+)<\/BaseURL>/i)?.[1];
      const base = basePath ? new URL(basePath, manifest.base).href : manifest.base;
      const media = xml.match(/<SegmentURL[^>]*\bmedia=["']([^"']+)/i)?.[1];
      const templateTag = xml.match(/<SegmentTemplate\b[^>]*>/i)?.[0];
      const template = templateTag?.match(/\bmedia=["']([^"']+)/i)?.[1];
      const representation = xml.match(/<Representation\b[^>]*>/i)?.[0] || '';
      const id = representation.match(/\bid=["']([^"']+)/i)?.[1] || '';
      const start = templateTag?.match(/\bstartNumber=["'](\d+)/i)?.[1] || '1';
      const time = xml.match(/<S\b[^>]*\bt=["'](\d+)/i)?.[1] || '0';
      const target = media || template?.replace(/\$RepresentationID\$/g, id).replace(/\$Number\$/g, start).replace(/\$Time\$/g, time);
      const data = await sample(target ? new URL(target.replace(/&amp;/g, '&'), base).href : base, true);
      if (!data || !['ftyp', 'styp', 'moof', 'sidx'].includes(data.bytes.subarray(4, 8).toString())) return null;
      return {
        playable: true,
        maxWidth: Number(representation.match(/\bwidth=["'](\d+)/i)?.[1] || 0),
        maxHeight: Number(representation.match(/\bheight=["'](\d+)/i)?.[1] || 0),
        format: 'dash',
      };
    }
    const result = await sample(url, true);
    if (!result) return null;
    const textHead = result.bytes.subarray(0, 32).toString('utf8').replace(/^\uFEFF/, '').trim();
    if (textHead.startsWith('#EXTM3U') || /mpegurl/i.test(result.type)) {
      return await playlist(result.base || url);
    }
    const mp4 = result.bytes.subarray(4, 8).toString() === 'ftyp';
    const webm = result.bytes.subarray(0, 4).equals(Buffer.from([0x1a, 0x45, 0xdf, 0xa3]));
    if (mp4) return { playable: true, maxWidth: 0, maxHeight: 0, format: 'mp4' };
    if (webm) return { playable: true, maxWidth: 0, maxHeight: 0, format: 'webm' };
    return null;
  } catch { return null; }
}

function lines_has_endlist(text) {
  return /(?:^|\r?\n)#EXT-X-ENDLIST(?:\s*$|\r?\n)/i.test(text);
}

module.exports = { probeStream };
