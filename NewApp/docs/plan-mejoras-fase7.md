# Plan de Mejoras Fase 7 — HAVEN (Móvil + Android TV)

> Plan de evolución continua para madurar HAVEN más allá de los ajustes base, alineado con `.agents/DESIGN` (HBO Max / Netflix), `proveedores_nuevas_opciones.txt`, `analisis-brechas-streaming.md` y las restricciones de hardware objetivo (Xiaomi MiTV-MOOR6 API 30, 1.5–2 GB RAM, APK ≤ 50 MB, reproducción 100% nativa sin WebView).

---

## 1. Extractores Nativos de TV en Vivo y Deportes (`peliapi`)
- **Canales mexicanos y TV abierta (`mxplus.tv`, `cxtvenvivo.com`, `canalesdemexicoenvivo.com`, `envivo.tvazteca.com`)**:
  - Evaluar cada sitio con las skills `scrape-plan` y `scrape` antes de codificar.
  - Crear endpoints en `peliapi/src/services/tv.service.js` que resuelvan el `.m3u8` real (sin iframes ni WebView) y lo cacheen con TTL corto (5–15 min).
- **Agenda Deportiva en Directo (`rojadirectago.org`, `futbolvivo.tv`, `futbollibre.wtf`, `@Layvtime`)**:
  - Exponer `/api/v1/sports/events` con partido, liga, hora, estado (`EN VIVO` / `PRÓXIMO`) y streams `.m3u8` resueltos directamente para la sección independiente **Deportes**.
- **Verificación de streams (`preflight`)**:
  - Health-check periódico en `peliapi` para filtrar enlaces caídos (`403`/`404`/timeout) antes de mandarlos a la app, evitando canales muertos en la parrilla.

## 2. Expansión Multi-Proveedor de Catálogo (`peliapi`)
- **Series y Películas** (`seriesflixhd.ws`, `poseidonhd2.co`, `sololatino.net`, `lamovie.org`, `pelisgo.online`, `pelisflix1.guru`, `fuegocine.com`):
  - Agregar adaptadores modulares en `peliapi/src/providers/` con interfaz unificada para que "Más series", búsquedas y estrenos tengan múltiples fuentes con fallback automático.
- **Anime dedicado** (`tioanime.com`, `animeflv.or.at`, `animeyt.cc`, `kissanime.com.cv`, `wwv.veranimes.net`, `animed23.com`):
  - Separar catálogo de Anime con soporte de episodios subtitulados/doblados y mapeo de temporadas.
- **Sección "Explorar" (desactivada por defecto con PIN)**:
  - Integrar extractores directos `.m3u8`/`.mp4` para los proveedores de `proveedores_nuevas_opciones.txt` sin anuncios ni WebViews.

## 3. Experiencia Visual y Navegación (`.agents/DESIGN` + HAVEN Flat 2.0)
- **Detalle de título estilo cine (HBO Max / Netflix)**:
  - Backdrop a sangre con degradado suave hacia `#111827`, botón principal **"Reproducir"** sólido en `#06B6D4`, botón secundario **"Mi lista"** outline `1.dp`, selector de **Temporada / Episodio** compacto, metadatos (año, duración, rating) y sinopsis limpia.
  - Botón explícito **"Cambiar servidor / fuente"** cuando un servidor de `peliapi` falle o esté lento.
- **Imágenes y caché**:
  - Placeholder y fallback inteligente cuando un póster de un proveedor externo falle o devuelva `403`/`timeout` (retry con `User-Agent` / proxy opcional vía `peliapi`).
- **TV en Vivo (Móvil + Android TV)**:
  - **Mini-guía EPG / categoría rápida** al hacer zapping sin salir del reproductor.
  - **Indicador de estado del canal** (carga / en vivo / reintentando) y botón de reporte o salto automático al siguiente canal si un stream falla.
  - **Canales favoritos** fijados al inicio de la parrilla de TV en vivo.

## 4. Reproductor Nativo Media3 / ExoPlayer
- **Selector de pistas en pantalla**:
  - Audio (Español Latino / Subtitulado / Original), Subtítulos (`.srt` / `.vtt` con tamaño configurable desde Ajustes) y Calidad (`Auto`, `1080p`, `720p`, `480p`).
- **Controles D-Pad y táctiles refinados**:
  - Adelantar/retroceder ±10 s, botón **"Siguiente episodio"** automático al final del capítulo (respetando la preferencia en Ajustes), y bloqueo de pantalla en móvil.
- **Modo Picture-in-Picture (PiP)** en móvil al minimizar durante reproducción.

## 5. Offline, Rendimiento y Calidad (Xiaomi MiTV-MOOR6 / API 30)
- **Paginación real (`Paging` o carga incremental)** en Inicio y Buscador para no cargar cientos de ítems en memoria de golpe.
- **Base de datos y caché**:
  - TTL configurable de caché en Room (`catalog_cache`) y limpieza automática de ítems antiguos para mantener el almacenamiento ligero.
- **Pruebas reales en TV y Móvil**:
  - Benchmarks de memoria y recomposición en Android TV API 30 (`< 8 MB` buffer Media3, sin `blur`, solo `alpha`/`transform`).
  - Pruebas E2E con `adb` verificando reproducción real de película, episodio de serie, canal de TV en vivo (Azteca 7 / deportes) y filtros del buscador.
