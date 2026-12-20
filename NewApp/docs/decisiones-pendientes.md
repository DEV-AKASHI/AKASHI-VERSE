# Decisiones pendientes

Cada punto debe resolverse antes de implementar la funcionalidad asociada. No se asume ninguna
decisión en el código hasta que esté confirmada.

## Identidad (decidido)

- Nombre de cara al usuario: **HAVEN**. Slogan: **«YOUR WORLD OF ENTERTAINMENT»**.
- `AkashiVerse` queda como nombre del repositorio/proyecto de trabajo.
- Registro completo en `docs/adr/0005-haven-identidad-y-reproduccion-nativa.md`.

## Diseño (decidido)

- Estilo flat / minimalista, sin sombras ni blur; animaciones de `alpha` y `transform`.
- Hardware objetivo: Xiaomi MiTV-MOOR6 (venom), Android TV 11 / API 30, 1.5–2 GB RAM.
- `minSdk = 26`; `targetSdk = 37` (a confirmar contra el dispositivo).
- Paleta (`core:designsystem`): `bg-primary #111827`, `surface-base #1F2937`, `surface-alt #2A3342`,
  `surface-high #374151`, `border #4B5563`, `accent-primary #06B6D4`, `accent-bright #00E5FF`,
  `text-primary #F9FAFB`, `text-secondary #9CA3AF`, `status-success #10B981`,
  `status-error #EF4444`, `status-warning #F59E0B`.
- Logo oficial: `docs/assets/haven_logo_ref.jpg` (monograma «H» con triángulo Play, cian sobre
  `#111827`; vectorizable a Android VectorDrawable).
- Foco D-Pad: borde de color + escala ~1.05×.
- Tipografía: **Atkinson Hyperlegible** (400/700), token en `core:designsystem`.
- TV: riel lateral overlay colapsado (~72 dp), expansión con ← en el borde.
- Móvil: barra inferior con los mismos destinos.
- Destinos: Inicio · Buscar · Anime/Series/Películas · TV en vivo · Deportes · Mi lista · Ajustes.
- TV en vivo unifica canales de televisión abierta (México/Latam) y FAST 24/7 (Pluto TV, anime, etc.) clasificados por categorías.
- Deportes en directo cuenta con su propia sección independiente con la agenda deportiva del día.
- Sección para adultos opcional: **«Explorar»** (desactivada/oculta por defecto en Ajustes, con control parental/PIN, stream nativo sin WebView).
- Inicio: hero en carrusel (pausa al enfocar, 6–8 s, `alpha`, máx. 5 ítems) y filas horizontales.
- Navegación: **Navigation Compose 2.10.2**.
- Reproducción: **100% nativa** con Media3/ExoPlayer; prohibido WebView.

## Contratos y endpoints resueltos

### Modelos y contrato

- `core/model`: `MediaType`, `MediaItem`, `MediaDetail`, `Season`, `Episode`, `StreamSource`,
  `StreamFormat`, `CatalogSection`, `ProviderInfo` y `ProviderCapabilities`.
- `data/providers/api`: interfaz `ContentProvider` con `info`, `getHomeCatalog`, `search`,
  `getDetail` y `getStreamSources`, todos devolviendo `Result`; errores con `ProviderException`
  y `ProviderErrorCode`.
- `data/providers/registry`: `ProviderRegistry` con registro dinámico, proveedor activo,
  prioridades (menor valor = preferido), activación/desactivación y fallback. Un resultado vacío
  se considera fallo para permitir el siguiente proveedor; `CancellationException` se propaga.
- Identificadores: `tipo:slug` para obras y `tipo:slug:sX:eY` para episodios.

### Cliente `peliapi`

- Retrofit + kotlinx.serialization desde `core/network` (`RetrofitFactory`, `NetworkJson`,
  `OkHttpFactory`). La URL base se inyecta; no hay URLs ni credenciales en el repositorio.
- Resolución de streams: `POST /api/v1/content/preflight` (URL directa validada) con fallback a
  `GET /api/v1/content/resolve` sobre los embeds. Solo se aceptan formatos HLS/MP4/DASH.

| Endpoint peliapi | Uso en HAVEN |
|---|---|
| `GET /api/v1/content/catalog?type=&genre=&page=` | `getHomeCatalog()` (secciones Películas, Series, Anime) |
| `GET /api/v1/content/search?q=&page=` | `search()` |
| `GET /api/v1/content/info/{slug}?type=&provider=` | `getDetail()` y servidores de películas |
| `GET /api/v1/content/servers?slug=&season=&episode=` | Servidores de episodios (fallback) |
| `POST /api/v1/content/preflight` | Resolución y validación de streams directos |
| `GET /api/v1/content/resolve?url=` | Resolución individual de embed |
| `GET /api/v1/tv/channels` | Fuente de TV en vivo (a integrar en `data:iptv`) |

### Persistencia, dominio y DI

- `core/database`: Room 3 con `BundledSQLiteDriver`, 5 entidades, 4 DAOs reactivos y `DatabaseModule`.
- `core/domain`: 4 contratos de repositorio y 5 casos de uso; `SettingsRepository.exploreEnabled`
  empieza en `false` y el PIN se guarda como salt + hash SHA-256, nunca en texto plano.
- `core/data`: repositorios, `NetworkModule`, `ProvidersModule` (base URL inyectable; registro
  vacío si no se configura) y `DataModule`. Fakes en `core/testing`.

### Presentación y tests

- Un `@HiltViewModel` por feature en `presentation/common`, con `UiState` inmutable y
  `StateFlow` (`WhileSubscribed(5_000)`).
- `SearchViewModel`: debounce 350 ms, `distinctUntilChanged` y `flatMapLatest`; el reintento
  reemite el mismo texto.
- `LiveTvViewModel` consume `IptvRepository`: ya no hay dependencia directa de `data:iptv/*`.
- `core/player`: `PlayerModule` expone un único `HavenPlayerController`.
- Tests unitarios con `kotlinx-coroutines-test` y `MainDispatcherRule` en `core/testing` para
  `HomeViewModel`, `SearchViewModel`, `DetailViewModel` y `SettingsViewModel`.
- Fakes nuevos: `FakeSettingsRepository`, `FakeIptvRepository`; `FakeCatalogRepository` admite
  fallos, retardo y registro de consultas.

## Diseño pendiente

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 1 | Color de acento (`#06B6D4` / `#00E5FF`) | `core:designsystem`, foco, CTAs | Resuelto (en `AGENTS.md`) |
| 2 | Colores de texto (`#F9FAFB`, `#9CA3AF`) y estados (`#10B981`, `#EF4444`, `#F59E0B`) | `core:designsystem`, accesibilidad | Resuelto (en `AGENTS.md`) |
| 3 | Logo de HAVEN (`docs/assets/haven_logo_ref.jpg`) — vectorizar a `ic_haven_logo.xml`, adaptive icon y TV banner | `app-*`, Play Store | Resuelto (vectorizado; banner y adaptive icons) |
| 4 | Pesos intermedios: ¿Atkinson Hyperlegible Next o solo 400/700? | `core:designsystem` | Pendiente |
| 5 | ¿Separar la UI TV en módulos para no incluir `tv-material` en el APK móvil? | Features, tamaño de APK | Parcial: las pantallas TV usan Material3 y `app-tv` conserva `tv-material` sin usarlo; decidir si se adopta en componentes TV o se retira la dependencia |

## Toolchain y build

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 6 | Versión de Gradle compatible con AGP 9.3.1 y generación del wrapper (`gradlew`, `gradle-wrapper.jar`) | Build local y CI | **Resuelto**: wrapper Gradle `9.5.0` generado y `.github/workflows/newapp-ci.yml` actualizado |
| 7 | Verificar pines del catálogo (AGP, Kotlin, KSP, Compose BOM, Media3, `tv-material` 1.1.0, Navigation Compose 2.10.2) | Sync y compilación | **Resuelto**: compilación real `debug` y `release` verificada (`media3-exoplayer-dash` añadido) |
| 8 | Confirmar `targetSdk` 37 frente a API 30 del dispositivo y requisitos de Play | Publicación | Pendiente |
| 9 | Activar Detekt/ktlint y Spotless en CI (hoy solo existe `config/detekt.yml`) | Calidad | Pendiente |
| 10 | Estrategia de firma y secretos para release | Distribución | Pendiente |
| 10b | Medir el APK release (`assembleRelease`) y comprobar el límite de 50 MB | `app-*` | **Resuelto**: `app-mobile-release-unsigned.apk` = 6.66 MB; `app-tv-release-unsigned.apk` = 6.65 MB (≤ 50 MB) |

## Identidad técnica

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 11 | `applicationId` y paquete base (`com.akashidevhaven.mobile` / `.tv`, paquetes internos `com.akashiverse.*`) | `app-mobile`, `app-tv`, Play Store | **Resuelto** (`com.akashidevhaven.*` en `build.gradle.kts`) |
| 12 | Disponibilidad del nombre HAVEN en Google Play, dominio y marcas | Publicación, legal | Pendiente |

## Mobile / TV

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 13 | Confirmar el patrón `presentation/{common,mobile,tv}` frente a módulos separados por variante | Estructura | **Resuelto**: ADR-0002 aplicado en las 8 features |
| 14 | Navegación compartida entre apps o dos grafos independientes | `app-*` | **Resuelto**: cada app tiene su `NavHost` y `HavenRoutes` con los mismos patrones |
| 33 | Pistas reales multi-idioma/4K, aviso al reconfigurar y preferencia por título | `core:model`, `core:player`, `feature:player` | **Resuelto**: `TitlePlaybackOverride` por `mediaId`, `PlayerState.isReconfiguring` y detección de `audioLanguageCount`/`maxVideoHeightPx` |

## Proveedores web (VOD)

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 15 | `peliapi`: URL base y credenciales de acceso (endpoints ya mapeados) | `data:providers:peliapi` | Parcial: URL editable en Ajustes (`SettingsRepository.peliapiBaseUrl`), debug `http://10.0.2.2:5555` (puerto real de `peliapi`); `provider` preservado en `PeliapiIds`; `x-api-key` opcional pospuesta para Fase 2 |
| 16 | Lista definitiva de proveedores a soportar | `data:providers/*` | Pendiente |
| 17 | Contrato exacto de `ContentProvider` | `data:providers:api` | **Resuelto**: ver sección «Contratos y endpoints resueltos» |
| 18 | Autenticación por proveedor y almacenamiento de secretos | `core:network`, settings | Pendiente |
| 19 | Política de prioridad y fallback entre proveedores | `registry`, UX | **Resuelto**: `ProviderRegistry` |
| 20 | Scraping en el cliente vs APIs existentes (`peliapi`, `anime1v-api`) | Arquitectura de datos | Pendiente |
| 21 | Caché y TTL de catálogo/detalle/servidores | `core:database` | Parcial: inicio en Room; detalle/streams pendientes |
| 22 | Cumplimiento de términos de uso y límites de tasa de cada sitio | Legal/operativo | Pendiente |
| 22b | Proveedores del modo «Explorar» (adultos) | `data:providers/*` | **Resuelto**: Se usarán todas las opciones funcionales (`pornhub`, `xvideos`, `javxxxporn`, `superporn`, `javxxx.me`, `javenspanish`) con extracción a stream nativo (.mp4/.m3u8), aisladas con PIN seguro. |
| 22c | Fuente de la parrilla de Deportes en directo (agenda y enlaces) | Futura `feature:sports` | **Resuelto**: `futbolvivo.tv`, `futbollibre.wtf`, `rojadirectago.org` (canales y eventos en vivo) y canal oficial `Layvtime` (YouTube) con agenda y enlaces HLS dinámicos. |
| 22d | Fuentes ampliadas de TV en Vivo (México y FAST) | `data:iptv`, `peliapi:tv` | **Resuelto**: Incorporar `cxtvenvivo.com`, `mxplus.tv`, `canalesdemexicoenvivo.com`, `tvazteca.com`, `plex.tv` y `pluto.tv`. |
| 22e | Proveedores VOD ampliados (Cine, Series, Anime) | `peliapi`, `data:providers` | **Resuelto**: Implementar todos los funcionales (`seriesflixhd`, `pelisplushd`, `poseidonhd2`, `cinefiliamalversaminiseries`, `lamovie`, `sololatino`, `fuegocine`, `pelisgo`, `pelisflix1`, `kissanime`, `animegratis`, `veranimes`, `animeflv`, `animeyt`, `tioanime`, `animed23`). |

## IPTV

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 23 | Listas IPTV de partida y quién las aporta | `data:iptv:source` | **Resuelto**: catálogo curado de listas públicas en `core:model.RecommendedPlaylists`; Ajustes las ofrece una a una y solo se agregan con acción del usuario |
| 24 | Soporte Xtream Codes además de M3U/M3U8 | `data:iptv:parser` | Pendiente |
| 25 | EPG/XMLTV: pospuesto; no hay módulo hasta confirmar fuente y formato | Futuro `data:iptv:epg` | Pospuesto |
| 26 | Validación de canales caídos: método, timeout y periodicidad | Futuro `data:iptv:health` | Pospuesto |
| 27 | Refresco de listas: manual, periódico (WorkManager) o ambos | `data:iptv:source` | Parcial: `IptvRepository.refresh()`; programación pendiente |
| 28 | Límites de tamaño de lista y estrategia de importación por streaming | `data:iptv:parser` | **Resuelto**: `Sequence`/`BufferedReader` |
| 29 | Zapping: precarga de canales vecinos y reconexión HLS/TS | `core:player` | Parcial: `LiveTvViewModel` cambia de canal sin recrear el player; precarga de vecinos pendiente |

**Implementado en esta entrega:** `core/player` (`PlayerState`, `HavenPlayerController`,
`HavenPlayerSurface`, buffer ligero y headers por fuente), `core/model` (`Channel`, `ChannelGroup`,
`PlaylistSource`, `PlaylistSourceKind`, `RecommendedPlaylists`), `data/iptv/parser` (tests incluidos) y
`data/iptv/source` (`PlaylistLoader`, caché y repositorio). El catálogo solo contiene URLs públicas
(iptv-org, FreeCastHub, Nexonic y LegalStream); no se importa ninguna lista sin que el usuario pulse
«Agregar» y no hay credenciales en el repositorio.

> **Descartado:** Wiwi Xuper solo existe como APK, sin API; no se hará ingeniería inversa.

## Producto

| # | Decisión | Impacto | Estado |
|---|---|---|---|
| 30 | Paridad exacta con `app/` (qué se conserva y qué cambia en TV) | Todas las features | Pendiente |
| 31 | Idioma y localización (es/en) | Recursos | Pendiente |
| 32 | Analítica y crash reporting | `app-*` | Pendiente |

## UI y configuración (actualizado)

- **Resuelto:** la pantalla de Ajustes distingue visualmente las preferencias generales
  (inicio, región y progreso), reproducción global, contenido/control parental, fuentes,
  almacenamiento y servidor avanzado.
- **Resuelto:** la variante TV conecta todos los controles de Ajustes con `SettingsViewModel`,
  incluidos subtítulos, velocidad, saltos, autoplay, caché, historial, conexión y destino inicial.
- **Resuelto:** la configuración individual por película/serie/anime permanece accesible desde el
  panel de ajustes del reproductor y se guarda por `mediaId`; la configuración global sigue siendo
  el valor de respaldo.
- **Resuelto:** los encabezados de categoría ya no usan emojis y las acciones "Ver más" de los
  carriles usan el componente de botón enfocable de HAVEN.
- **Pendiente de validación real:** recorrer Ajustes con D-pad en el Xiaomi MiTV-MOOR6 y comprobar
  que el IME del televisor, el foco inicial de cada sección y el retorno desde diálogos se sientan
  naturales a 720p.

## Estado de la v1 (compilación y verificación real)

Verificado localmente con JDK 21 (Android Studio JBR) + Gradle 9.5.0:

1. `./gradlew :app-mobile:assembleDebug :app-tv:assembleDebug` → **BUILD SUCCESSFUL** (`app-mobile-debug.apk` 23.04 MB, `app-tv-debug.apk` 23.54 MB).
2. `./gradlew testDebugUnitTest test` → **52/52 tests unitarios pasando** (`M3uParserTest`, `ChannelCategoryNormalizerTest`, `PeliapiMapperTest`, `ExploreHtmlParserTest`, `HomeViewModelTest`, `SearchViewModelTest`, `DetailViewModelTest`, `PlayerResumeTest`, `PlayerTitlePreferenceTest`, `SettingsViewModelTest`).
3. `./gradlew :app-mobile:assembleRelease :app-tv:assembleRelease` → **BUILD SUCCESSFUL** (`app-mobile-release-unsigned.apk` 6.73 MB, `app-tv-release-unsigned.apk` 6.72 MB).

Pendiente de prueba en dispositivo/emulador real:

1. Ejecutar la app móvil y de TV contra `peliapi` local (`http://10.0.2.2:5555` o IP local de la PC/laptop).
2. Probar foco D-Pad real, zapping, selector de pistas reales y diálogo de salida en **Xiaomi MiTV-MOOR6 (`venom`, API 30)**.
3. Integraciones Fase 2 pendientes: nuevos proveedores VOD (tras análisis `scrape-plan`), Deportes en directo (`feature/sports`), contenido real de «Explorar» y Xtream Codes.

