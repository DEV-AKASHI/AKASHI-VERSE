# HAVEN — Your World of Entertainment

Aplicación nativa de streaming en **Kotlin + Jetpack Compose** para **Android móvil** y **Android TV**, con reproducción 100 % nativa sobre **Media3 / ExoPlayer** (sin WebViews ni anuncios emergentes), diseño **Bento + Liquid Glass estático** optimizado para hardware modesto y actualizaciones internas verificadas desde **GitHub Releases**.

> **Nota del repositorio:** `AkashiVerse` se conserva únicamente como nombre histórico del repositorio. La antigua versión web React/Capacitor fue eliminada para enfocar el desarrollo en la experiencia nativa móvil y Android TV de **HAVEN**.

---

## Estructura del proyecto

| Carpeta | Descripción |
|---|---|
| `NewApp/` | App nativa HAVEN en Kotlin + Jetpack Compose (`app-mobile`: `com.akashidevhaven.mobile`, `app-tv`: `com.akashidevhaven.tv`) |
| `haven-api/` | Backend unificado en Node.js (puerto `5555`) para catálogo, resolución de streams directos, TV en vivo y deportes |
| `docs/` | Sitio web oficial estático de HAVEN (HTML5 + CSS3 + JS vanilla, listo para GitHub Pages) |
| `.github/workflows/` | CI (`newapp-ci.yml`) y publicación automática de APKs firmados + `SHA256SUMS.txt` (`haven-release.yml`) |

---

## Sitio web oficial (`docs/`)

Página estática ligera con la identidad oficial de HAVEN (Atkinson Hyperlegible autoalojada, paleta obsidiana/cian, capturas reales de móvil y Android TV) conectada a la API pública de GitHub Releases para descargar los APKs más recientes.

- **Vista local:** abrir `docs/index.html` o servir la carpeta `docs/`.
- **Publicación gratuita en GitHub Pages:** en *Settings → Pages*, elegir rama `main` y carpeta `/docs`.

---

## Requisitos para `haven-api`

| Dependencia | Necesaria | Uso |
|---|---|---|
| Node.js 20+ | **Sí** | Runtime de `haven-api` |
| `ffmpeg` | **Sí** | Soporte multimedia y descargas |
| `yt-dlp` | Recomendado | Resolvedor primario de streams directos |
| Chromium / Puppeteer | **Sí** | Extracción en sitios con protección JS |

```bash
cd haven-api
npm install
cp .env.example .env
npm start   # http://127.0.0.1:5555
```

---

## Compilación de HAVEN (Android Móvil y TV)

```bash
cd NewApp
./gradlew testDebugUnitTest :core:model:test :data:iptv:parser:test
./gradlew :app-mobile:assembleDebug :app-tv:assembleDebug
```

Consulta la guía de publicación y actualizaciones internas en `NewApp/docs/ACTUALIZACIONES_GITHUB.md` y el sistema de diseño en `NewApp/DESIGN.md`.
