/**
 * TV en vivo Service
 * Proveedor de canales de TV, iptv y streams de YouTube.
 */

const channels = [
  // Canales gratuitos FAST de Anime 24/7 con logos individuales
  {
    id: "iptv-pluto-anime-latam",
    name: "Pluto TV Anime LatAm",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde17bf6591d0009839e02.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde17bf6591d0009839e02/colorLogoPNG.png"
  },
  {
    id: "iptv-crunchyroll-channel",
    name: "Crunchyroll Channel",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-65652f7fc0fc88000883537a.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/0/08/Crunchyroll_Logo.png"
  },
  {
    id: "iptv-retrocrush",
    name: "RetroCrush",
    category: "Anime",
    type: "m3u8",
    url: "https://linear-899.frequency.stream/dist/cineverse/899/hls/master/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/6/6f/RetroCrush_logo.png"
  },
  {
    id: "iptv-anime-hidive",
    name: "Anime x HIDIVE",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-6793eaa4bc03978b9bc63db1.m3u8",
    logo: "https://images.pluto.tv/channels/6793eaa4bc03978b9bc63db1/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-anime-movies",
    name: "Pluto TV Anime Movies",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-67ed8f7e443f0671bc2b2368.m3u8",
    logo: "https://images.pluto.tv/channels/67ed8f7e443f0671bc2b2368/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-anime",
    name: "Pluto TV Anime",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5812b7d3249444e05d09cc49.m3u8",
    logo: "https://images.pluto.tv/channels/5812b7d3249444e05d09cc49/colorLogoPNG.png"
  },
  {
    id: "iptv-naruto-es",
    name: "Naruto en Español",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5ee92e72fb286e0007285fec.m3u8",
    logo: "https://images.pluto.tv/channels/5ee92e72fb286e0007285fec/colorLogoPNG.png"
  },
  {
    id: "iptv-naruto-shippuden",
    name: "Naruto Shippuden",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-64c92f965580090008084968.m3u8",
    logo: "https://images.pluto.tv/channels/64c92f965580090008084968/colorLogoPNG.png"
  },
  {
    id: "iptv-one-piece-latam",
    name: "One Piece LatAm",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5ff4b9ccf938f8000779eb99.m3u8",
    logo: "https://images.pluto.tv/channels/5ff4b9ccf938f8000779eb99/colorLogoPNG.png"
  },
  {
    id: "iptv-one-piece-es",
    name: "One Piece España",
    category: "Anime",
    type: "m3u8",
    url: "https://jmp2.uk/plu-680ba8992472a7200a183eb5.m3u8",
    logo: "https://images.pluto.tv/channels/680ba8992472a7200a183eb5/colorLogoPNG.png"
  },
  {
    id: "iptv-yugioh-es",
    name: "Yu-Gi-Oh! en Español",
    category: "Anime",
    type: "m3u8",
    url: "https://amg01796-amg01796c18-rakuten-es-7491.playouts.now.amagi.tv/playlist/amg01796-fastmediafast-yugiohees-rakutenes/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/1/11/Yu-Gi-Oh%21_%28Logo%29.jpg/640px-Yu-Gi-Oh%21_%28Logo%29.jpg"
  },
  // Cine y Entretenimiento FAST 24/7 (Pluto TV LatAm / ES)
  {
    id: "iptv-pluto-cine-estelar",
    name: "Pluto TV Cine Estelar",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde437229eff00091b6c30.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde437229eff00091b6c30/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-cine-accion",
    name: "Pluto TV Cine Acción",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde0cc229eff00091b6c17.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde0cc229eff00091b6c17/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-cine-comedia",
    name: "Pluto TV Cine Comedia",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde29b229eff00091b6c22.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde29b229eff00091b6c22/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-cine-terror",
    name: "Pluto TV Cine Terror",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde380229eff00091b6c2c.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde380229eff00091b6c2c/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-cine-drama",
    name: "Pluto TV Cine Drama",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde2f8229eff00091b6c26.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde2f8229eff00091b6c26/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-cine-suspenso",
    name: "Pluto TV Cine Suspenso",
    category: "Películas",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dcde33a229eff00091b6c29.m3u8",
    logo: "https://images.pluto.tv/channels/5dcde33a229eff00091b6c29/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-series-latam",
    name: "Pluto TV Series",
    category: "Entretenimiento",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dd6d6b05025210009727481.m3u8",
    logo: "https://images.pluto.tv/channels/5dd6d6b05025210009727481/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-south-park-es",
    name: "South Park en Español",
    category: "Entretenimiento",
    type: "m3u8",
    url: "https://jmp2.uk/plu-6081a068617c420007a528a2.m3u8",
    logo: "https://images.pluto.tv/channels/6081a068617c420007a528a2/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-nick-clasico",
    name: "Nick Clásico",
    category: "Infantil",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5ddd7c77229eff00091b6e49.m3u8",
    logo: "https://images.pluto.tv/channels/5ddd7c77229eff00091b6e49/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-bob-esponja",
    name: "Bob Esponja (Pluto TV)",
    category: "Infantil",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5f988c074a7f6c0007e3c6b9.m3u8",
    logo: "https://images.pluto.tv/channels/5f988c074a7f6c0007e3c6b9/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-kids",
    name: "Pluto TV Kids",
    category: "Infantil",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5ddd7b42229eff00091b6e43.m3u8",
    logo: "https://images.pluto.tv/channels/5ddd7b42229eff00091b6e43/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-deportes",
    name: "Pluto TV Deportes",
    category: "Deportes",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5dd6d9105025210009727488.m3u8",
    logo: "https://images.pluto.tv/channels/5dd6d9105025210009727488/colorLogoPNG.png"
  },
  {
    id: "iptv-pluto-mtv-hits",
    name: "MTV Hits (Pluto TV)",
    category: "Música",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5f2b12f9c54f9d0007200c1e.m3u8",
    logo: "https://images.pluto.tv/channels/5f2b12f9c54f9d0007200c1e/colorLogoPNG.png"
  },
  // Noticias y Deportes internacionales en español / globales
  {
    id: "iptv-rtve-24h",
    name: "Canal 24 Horas (RTVE)",
    category: "Noticias",
    type: "m3u8",
    url: "https://ztnr.rtve.es/ztnr/1694255.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1a/Canal_24_horas_2012.svg/512px-Canal_24_horas_2012.svg.png"
  },
  {
    id: "iptv-redbull",
    name: "Red Bull TV",
    category: "Deportes",
    type: "m3u8",
    url: "https://rbmn-live.akamaized.net/hls/live/590964/BoRB-AT/master.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/en/thumb/f/f5/Red_Bull_TV_logo.svg/1200px-Red_Bull_TV_logo.svg.png"
  },
  {
    id: "iptv-bein-xtra-es",
    name: "beIN SPORTS XTRA en Español",
    category: "Deportes",
    type: "m3u8",
    url: "https://dc1644a9jazgj.cloudfront.net/beIN_Sports_Xtra_Espanol.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/BeIN_Sports_logo.svg/512px-BeIN_Sports_logo.svg.png"
  },
  {
    id: "iptv-bein-xtra",
    name: "beIN SPORTS XTRA",
    category: "Deportes",
    type: "m3u8",
    url: "https://bein-xtra-bein.amagi.tv/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/BeIN_Sports_logo.svg/512px-BeIN_Sports_logo.svg.png"
  },
  {
    id: "iptv-espn-ocho",
    name: "ESPN8: The Ocho",
    category: "Deportes",
    type: "m3u8",
    url: "https://d3b6q2ou5kp8ke.cloudfront.net/ESPNTheOcho.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/2/2f/ESPN_wordmark.svg/512px-ESPN_wordmark.svg.png"
  },
  {
    id: "iptv-cbs-sports-hq",
    name: "CBS Sports HQ",
    category: "Deportes",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5e9f2c05172a0f0007db4786.m3u8",
    logo: "https://images.pluto.tv/channels/5e9f2c05172a0f0007db4786/colorLogoPNG.png"
  },
  {
    id: "iptv-bellator-mma",
    name: "Bellator MMA",
    category: "Deportes",
    type: "m3u8",
    url: "https://jmp2.uk/plu-5ebc8688f3697d00072f7cf8.m3u8",
    logo: "https://images.pluto.tv/channels/5ebc8688f3697d00072f7cf8/colorLogoPNG.png"
  },
  {
    id: "iptv-showsport",
    name: "Canal Showsport",
    category: "Deportes",
    type: "m3u8",
    url: "https://livestream.lumpentv.com.ar/hls/lumpen.m3u8",
    logo: null
  },
  {
    id: "iptv-france24",
    name: "France 24 (Español)",
    category: "Noticias",
    type: "m3u8",
    url: "https://static.france24.com/live/F24_ES_HI_HLS/live_web.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/c/cd/France_24_logo.svg/512px-France_24_logo.svg.png"
  },
  {
    id: "iptv-dw-espanol",
    name: "DW Español",
    category: "Noticias",
    type: "m3u8",
    url: "https://dwamdstream104.akamaized.net/hls/live/2015530/dwstream104/index.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/7/75/Deutsche_Welle_symbol_2012.svg/512px-Deutsche_Welle_symbol_2012.svg.png"
  },
  {
    id: "iptv-euronews-es",
    name: "Euronews Español",
    category: "Noticias",
    type: "m3u8",
    url: "https://euronews-euronews-spanish-1-es.samsung.wurl.tv/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/6/64/Euronews_2016_logo.svg/512px-Euronews_2016_logo.svg.png"
  },
  {
    id: "iptv-telesur",
    name: "teleSUR",
    category: "Noticias",
    type: "m3u8",
    url: "https://cdnesmain.telesur.ultrabase.net/mbliveMain/hd/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b3/TeleSUR_logo.svg/512px-TeleSUR_logo.svg.png"
  },
  // Canales abiertos México (M3U8 directos con logos reales)
  {
    id: "mx-las-estrellas",
    name: "Las Estrellas",
    category: "General",
    type: "m3u8",
    url: "https://channel01-onlymex.akamaized.net/hls/live/2022749/event01/index.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/4/45/Las_Estrellas_logo_2016.svg/512px-Las_Estrellas_logo_2016.svg.png"
  },
  {
    id: "mx-imagen-tv",
    name: "Imagen TV",
    category: "General",
    type: "m3u8",
    url: "https://igd-it-runtime.otteravision.com/igd/it/it.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/0/02/Imagen_Televisi%C3%B3n_logo_2016.svg/512px-Imagen_Televisi%C3%B3n_logo_2016.svg.png"
  },
  {
    id: "mx-azteca-uno",
    name: "Azteca UNO",
    category: "General",
    type: "m3u8",
    url: "https://mdstrm.com/live-stream-playlist/609b243156cca108312822a6.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/5/59/Azteca_Uno_logo_2018.svg/512px-Azteca_Uno_logo_2018.svg.png"
  },
  {
    id: "mx-azteca-7",
    name: "Azteca 7",
    category: "General",
    type: "m3u8",
    url: "https://mdstrm.com/live-stream-playlist/609ad46a7a441137107d7a81.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f4/Azteca_7_logo_2017.svg/512px-Azteca_7_logo_2017.svg.png"
  },
  {
    id: "mx-adn40",
    name: "adn40",
    category: "Noticias",
    type: "m3u8",
    url: "https://mdstrm.com/live-stream-playlist/60b578b060947317de7b57ac.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/1/14/ADN40_logo.svg/512px-ADN40_logo.svg.png"
  },
  {
    id: "mx-multimedios-mty",
    name: "Canal 6 Multimedios",
    category: "General",
    type: "m3u8",
    url: "https://mdstrm.com/live-stream-playlist/57b4dbf5dbbfc8f16bb63ce1.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/7/74/Canal_6_Multimedios_logo.svg/512px-Canal_6_Multimedios_logo.svg.png"
  },
  {
    id: "mx-milenio-tv",
    name: "Milenio Televisión",
    category: "Noticias",
    type: "m3u8",
    url: "https://mdstrm.com/live-stream-playlist/610178c7db32a4112be45440.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/8/85/Milenio_Televisi%C3%B3n_logo.svg/512px-Milenio_Televisi%C3%B3n_logo.svg.png"
  },
  {
    id: "mx-canal-once",
    name: "Canal Once",
    category: "General",
    type: "m3u8",
    url: "https://vivo.canaloncelive.tv/alivepkgr3/ngrp:cepro_all/playlist.m3u8",
    logo: "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e0/Canal_Once_logo_2019.svg/512px-Canal_Once_logo_2019.svg.png"
  }
];

const { probeStream } = require("../utils/stream-probe");
const { withTimeout } = require("../utils/async-budget");
const mxplusService = require("./mxplus.service");
const iptvDiscovery = require('./iptv-discovery');
const HEALTH_CACHE_TTL_MS = 5 * 60 * 1000;

function candidatePriority(candidate) {
  return iptvDiscovery.streamReliabilityScore(candidate?.url || '');
}

class TvService {
  constructor({ sourceChannels = channels, discover = async () => {
    const results = await Promise.allSettled([
      withTimeout(mxplusService.getLiveChannels(), 3500, []), iptvDiscovery.getLiveChannels(),
    ]);
    return results.flatMap(result => result.status === 'fulfilled' ? result.value : []);
  }, probe = probeStream } = {}) {
    this.cachedChannels = null;
    this.cachedAt = 0;
    this.pendingRefresh = null;
    this.sourceChannels = sourceChannels;
    this.discover = discover;
    this.probe = probe;
  }

  async isChannelHealthy(channel) {
    const candidates = [channel, ...(channel.alternatives || [])]
      .filter(candidate => candidate?.url)
      .sort((a, b) => candidatePriority(b) - candidatePriority(a));
    for (const candidate of candidates) {
      const result = await this.probe(candidate.url, { headers: candidate.headers || {}, timeoutMs: 4500, live: true });
      if (result?.playable === true) {
        channel.url = candidate.url;
        channel.headers = candidate.headers || {};
        channel.quality = result.maxHeight > 0 ? result.maxHeight + 'p' : candidate.quality || null;
        return true;
      }
    }
    return false;
  }

  async refresh() {
    const discovered = await withTimeout(Promise.resolve().then(this.discover).catch(() => []), 5000, []);
    const ordered = [];
    for (let i = 0; i < Math.max(this.sourceChannels.length, discovered.length); i++) {
      if (discovered[i]) ordered.push(discovered[i]);
      if (this.sourceChannels[i]) ordered.push(this.sourceChannels[i]);
    }
    const candidates = [...new Map(ordered.map(channel => [channel.url, channel])).values()];
    const verified = [];
    const previous = this.cachedChannels;
    let index = 0;
    await Promise.all(Array.from({ length: 6 }, async () => {
      while (index < candidates.length) {
        const channel = candidates[index++];
        try {
          if (await this.isChannelHealthy(channel)) {
            verified.push(channel);
            this.cachedChannels = [...new Map([...(previous || []), ...verified].map(item => [item.id, item])).values()];
          }
        } catch { /* Keep checking independent broadcasters. */ }
      }
    }));
    this.cachedChannels = verified.length ? verified : previous || [];
    this.cachedAt = Date.now();
    return this.cachedChannels;
  }

  async getLiveChannels() {
    if (this.cachedChannels && Date.now() - this.cachedAt < HEALTH_CACHE_TTL_MS) return this.cachedChannels;
    if (!this.pendingRefresh) this.pendingRefresh = this.refresh().finally(() => { this.pendingRefresh = null; });
    if (this.cachedChannels?.length) return this.cachedChannels;
    const result = await withTimeout(this.pendingRefresh, 14000, null);
    return result || this.cachedChannels || [];
  }
}

module.exports = new TvService();
module.exports.TvService = TvService;

