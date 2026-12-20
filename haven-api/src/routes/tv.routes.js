const express = require("express");
const router = express.Router();
const tvService = require("../services/tv.service");
const plutoTvService = require("../services/plutotv.service");
const openPlayerLiveService = require("../services/openplayer-live.service");

function asyncHandler(handler) {
  return (req, res, next) => {
    Promise.resolve(handler(req, res, next)).catch(next);
  };
}

function buildPublicBaseUrl(req) {
  const forwardedProto = String(req.headers?.["x-forwarded-proto"] || "").split(",")[0].trim();
  const proto = forwardedProto || req.protocol || "https";
  const host = String(req.headers?.["x-forwarded-host"] || req.get?.("host") || "").split(",")[0].trim();
  return host ? `${proto}://${host}` : "";
}

function channelNormKey(name) {
  return String(name || "")
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "");
}

/**
 * Redirige al manifiesto HLS oficial de Pluto TV Latam con JWT recién firmado (sin pasar video por haven-api).
 * GET /pluto/:channelId/master.m3u8
 */
router.get(
  "/pluto/:channelId/master.m3u8",
  asyncHandler(async (req, res) => {
    const freshUrl = await plutoTvService.resolveLiveChannelUrl(req.params.channelId);
    if (!freshUrl) {
      return res.status(404).json({ success: false, error: "Canal de Pluto TV no encontrado" });
    }
    res.set("Cache-Control", "no-store");
    return res.redirect(302, freshUrl);
  })
);

/**
 * Obtener canales en vivo nativos (.m3u8/.mp4), parrilla oficial Pluto TV Latam y opcionalmente canales híbridos embed (openplayer.sbs)
 * GET /channels?includeHybrid=1
 */
router.get(
  "/channels",
  asyncHandler(async (req, res) => {
    const includeHybrid = String(req.query.includeHybrid || "").trim() === "1" ||
      String(req.query.includeHybrid || "").trim().toLowerCase() === "true";
    const publicBaseUrl = buildPublicBaseUrl(req);

    const [nativeChannels, plutoChannels, hybridChannels] = await Promise.all([
      tvService.getLiveChannels(),
      plutoTvService.getLiveChannels(publicBaseUrl).catch(() => []),
      includeHybrid ? openPlayerLiveService.getHybridChannels().catch(() => []) : Promise.resolve([]),
    ]);

    // Prioriza los canales oficiales de Pluto TV sobre antiguos enlaces jmp2.uk duplicados
    const plutoNames = new Set((plutoChannels || []).map((c) => channelNormKey(c.name)).filter(Boolean));
    const filteredNative = (Array.isArray(nativeChannels) ? nativeChannels : []).filter((ch) => {
      const isLegacyPluto = String(ch?.url || "").includes("jmp2.uk/plu-");
      return !(isLegacyPluto && plutoNames.has(channelNormKey(ch?.name)));
    });

    const combined = [
      ...filteredNative,
      ...(Array.isArray(plutoChannels) ? plutoChannels : []),
      ...(Array.isArray(hybridChannels) ? hybridChannels : []),
    ];
    res.status(200).json({
      success: true,
      data: combined,
    });
  })
);

/**
 * Obtener únicamente la parrilla de canales híbridos embed (openplayer.sbs)
 * GET /hybrid-channels
 */
router.get(
  "/hybrid-channels",
  asyncHandler(async (_req, res) => {
    const channels = await openPlayerLiveService.getHybridChannels();
    res.status(200).json({
      success: true,
      data: channels,
    });
  })
);

module.exports = router;
