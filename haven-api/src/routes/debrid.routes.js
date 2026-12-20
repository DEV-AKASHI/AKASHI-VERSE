const express = require("express");
const realDebridService = require("../services/realdebrid.service");

const router = express.Router();

/**
 * Verifica el token personal de Real-Debrid enviado por cabecera (`X-Real-Debrid-Token`)
 * o en el cuerpo (`{ token }`). Nunca guarda el token en disco ni en logs.
 * POST /api/v1/debrid/verify
 */
router.post("/verify", async (req, res) => {
  try {
    const rawToken = req.headers["x-real-debrid-token"] || req.body?.token || "";
    const status = await realDebridService.verifyToken(rawToken);
    res.setHeader("Cache-Control", "no-store");
    if (!status.valid) {
      return res.status(401).json({ success: false, message: status.reason || "Token inválido" });
    }
    return res.status(200).json({
      success: true,
      data: {
        username: status.username,
        type: status.type,
        isPremium: status.isPremium,
        expiration: status.expiration,
        premiumDays: status.premiumDays,
      },
    });
  } catch (err) {
    res.setHeader("Cache-Control", "no-store");
    return res.status(502).json({ success: false, message: "No se pudo verificar Real-Debrid en este momento" });
  }
});

module.exports = router;
