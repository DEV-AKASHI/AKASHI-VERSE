const express = require("express");
const router = express.Router();
const sportsService = require("../services/sports.service");

/**
 * Agenda deportiva cronológica (eventos + señales asociadas)
 * GET /api/v1/sports/events
 */
router.get("/events", async (_req, res, next) => {
  try {
    const events = await sportsService.getSportsEvents();
    res.status(200).json({
      success: true,
      data: events,
    });
  } catch (error) {
    next(error);
  }
});

/**
 * Resuelve en vivo el stream (.m3u8/.mpd) de una señal específica de un evento
 * GET /api/v1/sports/resolve?url=...
 */
router.get("/resolve", async (req, res, next) => {
  try {
    const targetUrl = String(req.query.url || "").trim();
    if (!targetUrl) {
      return res.status(400).json({
        success: false,
        error: "Falta el parámetro url",
      });
    }
    const resolved = await sportsService.resolveSportsStream(targetUrl);
    if (!resolved || !resolved.streamUrl) {
      return res.status(404).json({
        success: false,
        error: "No se pudo resolver la señal en este momento",
      });
    }
    res.status(200).json({
      success: true,
      data: resolved,
    });
  } catch (error) {
    next(error);
  }
});

module.exports = router;
