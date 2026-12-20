# Notas de Reutilización para Android TV (`app-tv`)

Este documento resume los componentes, casos de uso, proveedores y mejoras desarrolladas durante el pulido de la versión móvil (`app-mobile`) que son **directamente reutilizables** en `app-tv`, así como las adaptaciones específicas que requerirá Android TV (D-Pad, overscan, 10-foot UI).

## 1. Módulos 100% reutilizables sin cambios de UI

- **`haven-api` (Backend unificado)**:
    - Consolidación de `peliapi` + extractores de `anime1v-api` (`animeflv`, `jkanime`, `tioanime`, `monoschinos`, `animeav1`, `hentaila`) y nuevo router `/api/v1/sports/events` para agenda deportiva en vivo.
    - Endpoints `/api/v1/content/recent`, `/api/v1/content/catalog` (con filtros por tipo, género, año, orden y paginación) y `/api/v1/tv/channels`.
- **`core:designsystem` (`HavenColors`, `HavenTheme`, `haven_colors.xml`)**:
    - Nueva paleta unificada (`#683478`, `#3F2B6E`, `#1E2E60`, `#004456`, `#003A2D`) aplicada en tokens centrales.
    - Tipografía **Atkinson Hyperlegible** y reglas Flat 2.0 (sin sombras ni blur, borde sólido para foco).
- **`core:ui` + Coil `OkHttpNetworkFetcherFactory`**:
    - `HavenPosterImage` y la fábrica `SingletonImageLoader.Factory` usando `OkHttpClient` compartido (headers/User-Agent y timeouts) pueden replicarse idénticamente en `HavenTvApplication.kt`.
- **`data:providers:peliapi` y `core:data`**:
    - `MediaItemDto.year` mapeado en `PeliapiMapper` para ordenar estrenos `2026`.
    - `PeliapiProvider.getSportsChannels()` y sincronización automática en `ProviderBootstrap` (`haven:sports` + normalización de categorías vía `ChannelCategoryNormalizer`).
    - `IptvRepositoryImpl` con deduplicación inteligente de canales (priorizando logos y HTTPS).
- **`core:player` (`HavenPlayerController`, `HavenPlayerSurface`, `StreamSource`)**:
    - Soporte de `SubtitleSpec` externo (`.vtt` / `.srt`) en `MediaItem.SubtitleConfiguration`.
    - Renderizado nativo de subtítulos `CueGroup` en Compose dentro de `HavenPlayerSurface` (sin depender de `media3-ui`).
    - Preferencias por tipo de contenido (Películas, Series, Anime) y override por título en `PlayerViewModel`.

## 2. Lógica de ViewModel reutilizable en TV (con UI adaptada a 10-foot)

- **`HomeViewModel` & `HomeUiState`**:
    - Hero con estrenos `2026` (`HERO_LIMIT = 5`), `Continuar viendo`, carriles separados de **Estrenos 2026 · Películas**, **Capítulos y Series recientes**, **Animes de temporada**, y **Recomendado para ti** calculado con base en historial + favoritos locales (Room).
    - _Adaptación TV_: mantener filas horizontales enfocables con D-Pad (`LazyRow`), pausa automática del Hero al recibir foco y tarjetas sin texto saturado.
- **`SearchViewModel` & `SearchUiState`**:
    - Filtros combinables (Tipo, Género, Año, Idioma `SearchLanguage`, Orden `SearchSortOrder`), modo descubrimiento sin query (`DiscoverMediaUseCase`) y paginación (`loadMore()` / `canLoadMore`).
    - _Adaptación TV_: en lugar de `ModalBottomSheet` táctil, exponer los filtros en un panel lateral o fila de chips navegable con D-Pad.
- **`SettingsViewModel` & `SettingsContent`**:
    - Ocultamiento de listas IPTV públicas (`iptv-org`, `freecasthub`, `legalfree`, etc.) manteniendo visible únicamente la sección **Lista M3U privada** ("Agregar lista propia") y el control parental con PIN para **Explorar**.
    - _Adaptación TV_: asegurar `focusProperties` y confirmación con botón central del control remoto en los diálogos de PIN y URL privada.
- **`LiveTvViewModel` & `ExploreViewModel`**:
    - Categorías normalizadas incluyendo **Deportes** (`/api/v1/sports/events`) y **Explorar** oculto por defecto tras PIN.
    - _Adaptación TV_: zapping directo con D-Pad Arriba/Abajo en `LiveTvScreen` TV.

## 3. Extensiones del Plan de Mejoras Recomendadas

- **Preferencias de Red y Subtítulos (`PlaybackPreferences`)**:
    - `SubtitleBackgroundStyle` (`NONE`, `SEMI_TRANSPARENT`, `HIGH_CONTRAST`) + `subtitleFontScale` aplicados en `HavenPlayerSurface`.
    - `wifiOnlyHighQuality` y `warnOnMobileData` listos para reutilizarse si se desean en dispositivos portátiles/tablets.
    - `SettingsViewModel`: `testHavenConnection()`, `clearImageCache()`, `clearWatchHistory()`.
- **Reproductor (`PlayerContent` + `PlayerScreen` móvil)**:
    - Doble toque lateral (`±10s`), temporizador de apagado (`sleepTimerMinutes`) y Picture-in-Picture (`android:supportsPictureInPicture="true"` + `PictureInPictureParams` en Android 12+).
- **Mi lista (`FavoritesContent`) y Deportes (`sports.service.js`)**:
    - Filtros `Todos / VOD / Canales` en `FavoritesContent` y resolución `.m3u8` de 1 nivel en `scrapeRojaDirectaEvents`.
- **Configuración General Real**:
    - `StartDestinationPreference`, `CatalogRegionPreference`, `defaultPlaybackSpeed`, `seekIncrementSeconds` y `rememberPlaybackPosition` en `PlaybackPreferences`.
    - Priorización automática de `StreamSource` por idioma y calidad elegidos en `CatalogRepositoryImpl.streams()`.
    - Tarjetas Flat 2.0 en `SettingsSection` de `SettingsContent.kt` reutilizables en `app-tv`.

## 4. Evolución HAVEN Mobile (Reutilizable en TV)

- **Modelo y Backend (`haven-api`, `core:model`, `data:providers:peliapi`)**:
    - `MediaDetail` ahora incluye `durationMinutes`, `certification`, `studio` y `relatedTitles: List<RelatedTitle>` (solo cuando la fuente provee datos reales).
    - `DetailViewModel` expone `openPersonFilmography(name)`, `setFranchiseOrder(FranchiseSortOrder)` y `recommendations` sin acoplarse a UI móvil.
- **Reproductor y Preferencias (`core:model`, `core:data`, `feature:player`, `feature:settings`)**:
    - `PlaybackPreferences` agrega `skipIntroButtonEnabled` y `autoNextCountdownSeconds`.
    - `PlayerViewModel` implementa `tryFallbackServerOnError()` (máx. 2 cambios automáticos de servidor) y `jumpForward(85_000L)`.
- **Colecciones y Estadísticas (`feature:favorites`, `LibraryStatsViewModel`)**:
    - `FavoritesViewModel.assignCollection()` reutiliza `Favorite.group` en Room sin duplicar tablas.
    - `LibraryStatsViewModel` calcula métricas reales locales (películas vistas, minutos reproducidos, géneros más vistos, series en seguimiento) listas para exponerse en una pantalla TV equivalente.
