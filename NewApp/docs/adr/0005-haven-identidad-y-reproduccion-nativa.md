# ADR 0005 — HAVEN: identidad, hardware objetivo y reproducción nativa

- **Estado:** aceptado
- **Fecha:** 2026-11-16

## Contexto

La app nativa necesita nombre de producto, un dispositivo de referencia realista y una regla
inequívoca de reproducción. La app React depende de WebViews y extractores que no controlan
anuncios ni decodificación; en TV de gama baja eso es inaceptable.

## Decisión

### Identidad

- Nombre de cara al usuario: **HAVEN**.
- Slogan: **«YOUR WORLD OF ENTERTAINMENT»**.
- `AkashiVerse` queda como nombre del repositorio y del proyecto de trabajo.
- `applicationId` y paquete base siguen pendientes (`com.akashiverse` es provisional).

### Hardware objetivo

- Referencia: Xiaomi MiTV-MOOR6 (`venom`), Android TV 11 / API 30, CPU quad-core básica, 1.5–2 GB RAM.
- `minSdk = 26`; `targetSdk = 37` (a confirmar).
- Sin blur, sin sombras, sin capas profundas; animaciones de `alpha`/`transform`.

### Reproducción

- Todo video se resuelve a la **URL directa del stream** (`.m3u8`/`.mp4`).
- Se reproduce con **Media3/ExoPlayer** y `PlayerSurface` en `core:player`.
- **Prohibido WebView** para reproducir o para ventanas con anuncios.
- El player controla buffer, reconexión, decodificación por hardware y D-Pad.

### Proveedores e IPTV

- `peliapi` es el proveedor inicial de pruebas.
- Nuevos proveedores se analizan con las skills de scraping antes de integrarse.
- IPTV: solo `parser` y `source` en esta fase; EPG y health-check quedan pospuestos.
- Sin listas, URLs privadas ni credenciales en el repositorio.

## Consecuencias

- Las features nunca reciben HTML ni enlaces intermedios: reciben URLs reproducibles.
- Cualquier extractor vive en `data:providers:<nombre>` y se testea sin UI.
- El rendimiento en el dispositivo de referencia es criterio de aceptación.
- El nombre visible y el slogan viven en recursos (`strings.xml`), no hardcodeados.
