require("dotenv").config();

const path = require("node:path");
const express = require("express");
const cors = require("cors");
const helmet = require("helmet");
const morgan = require("morgan");
const compression = require("compression");
const rateLimit = require("express-rate-limit");

const contentRoutes = require("./routes/content.routes");
const tvRoutes = require("./routes/tv.routes");
const sportsRoutes = require("./routes/sports.routes");
const downloadService = require("./services/download.service");
const { getBrowserMetrics, cleanup: cleanupBrowser } = require("./utils/browser");
const { ApiError } = require("./utils/api-error");
const { requestLifecycle } = require("./middlewares/request-lifecycle");
const { errorHandler } = require("./middlewares/error-handler");

const { librarySyncRoutes } = require('./routes/library-sync.routes');
const { accountsRoutes } = require('./routes/accounts.routes');
const debridRoutes = require('./routes/debrid.routes');

const app = express();
const port = Number(process.env.PORT || 5555);
const rateLimitEnabled = String(process.env.DISABLE_RATE_LIMIT).toLowerCase() !== "true";

// Trust proxy (necessary for rate-limit behind Nginx/PM2)
app.set("trust proxy", 1);

// Global Middlewares
app.use(compression());
app.use(
  helmet({
    contentSecurityPolicy: {
      directives: {
        defaultSrc: ["'self'"],
        frameSrc: ["'self'", "*"], // Allow iframe embeds from any domain
        scriptSrc: ["'self'", "'unsafe-inline'", "https://unpkg.com"],
        connectSrc: ["'self'", "https://unpkg.com"], // Allow Ionicons fetch SVGs
        styleSrc: ["'self'", "'unsafe-inline'", "https://fonts.googleapis.com"],
        fontSrc: ["'self'", "https://fonts.gstatic.com"],
        imgSrc: ["'self'", "data:", "https:"],
      },
    },
    crossOriginResourcePolicy: { policy: "cross-origin" },
  })
);
app.use(cors());
const apiLifecycle = requestLifecycle();
app.use("/api", (req, res, next) => {
  // File transfers have their own streaming lifecycle; the JSON response
  // deadline must not truncate a download that is still making progress.
  if ((req.method === "GET" || req.method === "HEAD") &&
      (req.path === "/downloads" || req.path.startsWith("/downloads/"))) return next();
  apiLifecycle(req, res, next);
});
app.use(express.json({ limit: "1mb" }));
// A body parser can finish after the request budget has already expired.
app.use((req, _res, next) => { if (!req.signal?.aborted) next(); });
app.use(morgan("dev", { skip: req => req.path.startsWith('/api/v1/accounts') }));

// Rate Limiting (amplio para navegación fluida en móvil y TV)
const apiLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 180,
  standardHeaders: true,
  legacyHeaders: false,
  message: { success: false, message: "Demasiadas peticiones. Espera unos segundos." }
});

const scrapeLimiter = rateLimit({
  windowMs: 60 * 1000,
  max: 60,
  standardHeaders: true,
  legacyHeaders: false,
  message: { success: false, message: "Límite de peticiones alcanzado. Espera unos segundos." }
});

// En desarrollo local, DISABLE_RATE_LIMIT=true debe desactivar tanto el
// contador diario como los límites de Express. Antes solo desactivaba el
// primero: búsquedas recientes podían bloquear la resolución de un episodio.
if (rateLimitEnabled) {
  app.use("/api/", apiLimiter);
  app.use("/api/v1/content/resolve", scrapeLimiter);
  app.use("/api/v1/content/search", scrapeLimiter);
  app.use("/api/pelisplus/resolve", scrapeLimiter);
  app.use("/api/pelisplus/search", scrapeLimiter);
}

app.use('/api/v1/library-sync', librarySyncRoutes());
app.use('/api/v1/accounts', accountsRoutes());
app.use('/api/v1/debrid', debridRoutes);

// Static files
const downloadsDir = downloadService.getDownloadsDir();
const staticDownloadOptions = {
  index: false,
  fallthrough: false,
  setHeaders: (res, filePath) => {
    res.setHeader("Content-Disposition", `attachment; filename="${path.basename(filePath)}"`);
  },
};

app.use(express.static(path.join(__dirname, "../public")));
app.use("/downloads", express.static(downloadsDir, staticDownloadOptions));
app.use("/api/downloads", express.static(downloadsDir, staticDownloadOptions));

// Routes
app.get("/api", (_req, res) => {
  res.status(200).json({
    success: true,
    message: "PeliApi scraper y descargas backend",
    version: "1.0.0",
    endpoints: {
      modern: [
        "/api/v1/content/search",
        "/api/v1/content/catalog",
        "/api/v1/content/genres",
        "/api/v1/content/info/:slug",
        "/api/v1/content/servers",
        "/api/v1/content/resolve",
      ],
      legacy: [
        "/api/pelisplus/search",
        "/api/pelisplus/catalog",
        "/api/pelisplus/genres",
        "/api/pelisplus/info/:slug",
        "/api/pelisplus/servers",
        "/api/pelisplus/resolve",
      ],
    },
  });
});

app.get("/health", (_req, res) => {
  const metrics = getBrowserMetrics();
  const rssMb = Math.round(process.memoryUsage().rss / (1024 * 1024));
  res.status(200).json({
    success: true,
    status: "ok",
    uptimeSec: Math.round(process.uptime()),
    activePages: metrics.activePages,
    queuedRequests: metrics.queuedRequests,
    browserConnected: metrics.browserConnected,
    rssMb,
    memoryWarning: rssMb > 1024 || metrics.queuedRequests > 10,
  });
});

if (process.env.NODE_ENV !== "production" || String(process.env.ENABLE_APK_DOWNLOAD).toLowerCase() === "true") {
  app.get("/apk", (_req, res) => {
    const apkPath = path.resolve(__dirname, "../../NewApp/app-mobile/build/outputs/apk/debug/app-mobile-debug.apk");
    res.download(apkPath, "haven-mobile-debug.apk");
  });

  app.get("/apk-tv", (_req, res) => {
    const apkPath = path.resolve(__dirname, "../../NewApp/app-tv/build/outputs/apk/debug/app-tv-debug.apk");
    res.download(apkPath, "haven-tv-debug.apk");
  });
}

app.use("/api/v1/content", contentRoutes);
app.use("/api/pelisplus", contentRoutes);
app.use("/api/v1/tv", tvRoutes);
app.use("/api/v1/sports", sportsRoutes);

// 404
app.use((_req, _res, next) => {
  next(new ApiError(404, "Endpoint no encontrado"));
});

// Error handler
app.use(errorHandler);

// Importing the app for local HTTP tests must not bind a port, probe tools or
// register process-wide shutdown handlers.
function startServer() {
process.on('unhandledRejection', (reason, promise) => {
  console.error('Unhandled Rejection at:', promise, 'reason:', reason);
});

// Check yt-dlp availability at startup (non-blocking)
const ytdlpResolver = require("./utils/resolvers/ytdlp.resolver");
ytdlpResolver.checkYtdlpAvailability().then(() => {
  if (ytdlpResolver.isAvailable) {
    console.log(`[SYSTEM] yt-dlp detectado con éxito. Utilizando como resolvedor primario.`);
  } else {
    console.log(`[SYSTEM] yt-dlp no está instalado o no se encuentra en el PATH. Se usará Puppeteer como fallback.`);
  }
});

const host = process.env.HOST || "0.0.0.0";
const server = app.listen(port, host, () => {
  console.log(`Haven API listening on http://${host}:${port}`);
});

server.timeout = 35000;
server.keepAliveTimeout = 35000;
server.headersTimeout = 36000;
server.requestTimeout = 36000;

let shuttingDown = false;
async function shutdown(signal) {
  if (shuttingDown) return;
  shuttingDown = true;
  console.log(`${signal} received. Shutting down Haven API gracefully...`);
  const forceTimer = setTimeout(() => process.exit(1), 5000);
  forceTimer.unref();
  await new Promise((resolve) => server.close(() => resolve()));
  await cleanupBrowser();
  process.exit(0);
}

process.on("SIGINT", () => { shutdown("SIGINT"); });
process.on("SIGTERM", () => { shutdown("SIGTERM"); });
return server;
}

if (require.main === module) startServer();
module.exports = { app, startServer };
