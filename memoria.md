# Documentación de AkashiVerse y DevOps (Render)

## Despliegue en Render.com (Monorepo)

Tu proyecto consta de múltiples APIs (por ejemplo, `anime1v-api` y `peliapi`) y un cliente React (`app`) dentro del mismo repositorio.
Render.com soporta perfectamente despliegues en "Monorepos" usando el campo **Root Directory**.

A continuación, los pasos para subir cada API a Render de forma gratuita o de pago:

### 1. Subir la API de Películas (`peliapi`)

1. Ve a Render.com y crea un nuevo **Web Service**.
2. Conecta tu repositorio de GitHub.
3. En la configuración inicial, establece:
   - **Name:** `akashiverse-peliapi`
   - **Root Directory:** `peliapi`
   - **Environment:** `Node`
   - **Build Command:** `npm install`
   - **Start Command:** `npm start` (o `node server.js` dependiendo de tu package.json)
4. En la sección de **Environment Variables** (Variables de entorno), agrega:
   - `PORT`: `5555`
   - Si tu API usa Puppeteer (como `cinecalidad` o `cuevana`), es crucial agregar:
     - `PUPPETEER_SKIP_CHROMIUM_DOWNLOAD`: `true`
     - `PUPPETEER_EXECUTABLE_PATH`: `/usr/bin/google-chrome-stable`
       _(Nota: En Render, para que Puppeteer funcione bien, puede que necesites usar un entorno Docker o especificar dependencias adicionales de Chrome. Sin embargo, con **Unlimplay**, los requerimientos pesados de scraping se reducen drásticamente ya que devuelve JSON directo)._

### 2. Subir la API de Anime (`anime1v-api`)

1. Crea un nuevo **Web Service** en Render.
2. Selecciona el mismo repositorio.
3. Configuración:
   - **Name:** `akashiverse-animeapi`
   - **Root Directory:** `anime1v-api`
   - **Environment:** `Node`
   - **Build Command:** `npm install`
   - **Start Command:** `npm start`
4. En **Environment Variables**:
   - `PORT`: `4000`
   - Cualquier otra variable que tengas en el `.env` local de esa carpeta.

### 3. Subir el Frontend (`app`)

Para el frontend React (Vite):

1. Crea un **Static Site** en Render.
2. Selecciona el repositorio.
3. Configuración:
   - **Root Directory:** `app`
   - **Build Command:** `npm install && npm run build`
   - **Publish Directory:** `dist`
4. En **Environment Variables**, es fundamental reescribir las URLs a las nuevas APIs de Render (si usas variables `.env` estáticas) o asegurarte de usar el proxy correctamente, por ejemplo:
   - `VITE_API_URL`: `https://akashiverse-peliapi.onrender.com`
   - `VITE_ANIME_API_URL`: `https://zenkai-anime.onrender.com`
     _(Asegúrate de que estas rutas concuerden con lo que tu código en `api.ts` o `config.ts` necesita)._

## Notas Adicionales sobre Unlimplay

El nuevo proveedor **Unlimplay** ha sido integrado a `peliapi`.

- Se requiere el parámetro `tmdbId` en las peticiones `/servers` para que Unlimplay pueda ejecutarse.
- Si `/api/v1/content/servers?tmdbId=12345` es ejecutado, la API intentará usar Unlimplay primero y, si falla, hará un "cascade" (búsqueda en cascada) por el resto de los proveedores.
- Al usar IDs numéricos en el frontend, puedes pasarlos directamente en tus llamadas y evitar depender excesivamente del scraping.

## TV en Vivo (Placeholder)

- Se preparó la base para la sección de **TV en Vivo** (`/tv`), pero actualmente se encuentra en modo "Próximamente" debido a ajustes de diseño pendientes.

# Documentación de AkashiVerse y DevOps (Render)

## Despliegue en Render.com (Monorepo)

Tu proyecto consta de múltiples APIs (por ejemplo, `anime1v-api` y `peliapi`) y un cliente React (`app`) dentro del mismo repositorio.
Render.com soporta perfectamente despliegues en "Monorepos" usando el campo **Root Directory**.

A continuación, los pasos para subir cada API a Render de forma gratuita o de pago:

### 1. Subir la API de Películas (`peliapi`)

1. Ve a Render.com y crea un nuevo **Web Service**.
2. Conecta tu repositorio de GitHub.
3. En la configuración inicial, establece:
   - **Name:** `akashiverse-peliapi`
   - **Root Directory:** `peliapi`
   - **Environment:** `Node`
   - **Build Command:** `npm install`
   - **Start Command:** `npm start` (o `node server.js` dependiendo de tu package.json)
4. En la sección de **Environment Variables** (Variables de entorno), agrega:
   - `PORT`: `5555`
   - Si tu API usa Puppeteer (como `cinecalidad` o `cuevana`), es crucial agregar:
     - `PUPPETEER_SKIP_CHROMIUM_DOWNLOAD`: `true`
     - `PUPPETEER_EXECUTABLE_PATH`: `/usr/bin/google-chrome-stable`
       _(Nota: En Render, para que Puppeteer funcione bien, puede que necesites usar un entorno Docker o especificar dependencias adicionales de Chrome. Sin embargo, con **Unlimplay**, los requerimientos pesados de scraping se reducen drásticamente ya que devuelve JSON directo)._

### 2. Subir la API de Anime (`anime1v-api`)

1. Crea un nuevo **Web Service** en Render.
2. Selecciona el mismo repositorio.
3. Configuración:
   - **Name:** `akashiverse-animeapi`
   - **Root Directory:** `anime1v-api`
   - **Environment:** `Node`
   - **Build Command:** `npm install`
   - **Start Command:** `npm start`
4. En **Environment Variables**:
   - `PORT`: `4000`
   - Cualquier otra variable que tengas en el `.env` local de esa carpeta.

### 3. Subir el Frontend (`app`)

Para el frontend React (Vite):

1. Crea un **Static Site** en Render.
2. Selecciona el repositorio.
3. Configuración:
   - **Root Directory:** `app`
   - **Build Command:** `npm install && npm run build`
   - **Publish Directory:** `dist`
4. En **Environment Variables**, es fundamental reescribir las URLs a las nuevas APIs de Render (si usas variables `.env` estáticas) o asegurarte de usar el proxy correctamente, por ejemplo:
   - `VITE_API_URL`: `https://akashiverse-peliapi.onrender.com`
   - `VITE_ANIME_API_URL`: `https://zenkai-anime.onrender.com`
     _(Asegúrate de que estas rutas concuerden con lo que tu código en `api.ts` o `config.ts` necesita)._

## Notas Adicionales sobre Unlimplay

El nuevo proveedor **Unlimplay** ha sido integrado a `peliapi`.

- Se requiere el parámetro `tmdbId` en las peticiones `/servers` para que Unlimplay pueda ejecutarse.
- Si `/api/v1/content/servers?tmdbId=12345` es ejecutado, la API intentará usar Unlimplay primero y, si falla, hará un "cascade" (búsqueda en cascada) por el resto de los proveedores.
- Al usar IDs numéricos en el frontend, puedes pasarlos directamente en tus llamadas y evitar depender excesivamente del scraping.

## TV en Vivo (Placeholder)

- Se preparó la base para la sección de **TV en Vivo** (`/tv`), pero actualmente se encuentra en modo "Próximamente" debido a ajustes de diseño pendientes.
- La ruta fue agregada al enrutador (`App.tsx`) y a la navegación superior (`TopBar.tsx`).

## Detección de App Nativa (Capacitor)

- En el componente `TopBar.tsx`, se añadió la constante `isNativeApp` que verifica la existencia de `window.Capacitor`.
- Si el usuario navega desde la app nativa (APK/Android/TV), el botón "Descargar App" se ocultará automáticamente.

## Próximos Pasos / Tareas Pendientes

- **UI y Responsividad en Móviles (Android):** Arreglar el espacio superior (Safe Area / Padding) en la barra de navegación (Header/TopBar). Actualmente, en la versión de la app instalada (APK), el logo y los botones de menú chocan y se superponen con la barra de estado del sistema (batería, hora, señal).
- **Botón de Retroceso Nativo (Android):** Dar soporte al botón de retroceso físico/gestual de los móviles usando Capacitor (`App.addListener('backButton')`) para que navegue hacia atrás en lugar de cerrar la app o no hacer nada.
- **Reproductor de Video (Bucle de Carga):** Revisar por qué el reproductor nativo se queda en un bucle infinito (cargando constantemente) al reproducir películas/series/animes que sí tienen servidores válidos disponibles.
- **Servidores de Anime:** Investigar la causa de los errores "Error al cargar los servidores" en animes específicos (ej. Dandelion) para determinar si es un problema del endpoint, del mapeo o de que el proveedor realmente no tiene el contenido.
- **Bloqueos de Extracción (Películas/Series):** Se registran mensajes como "El proveedor bloqueó la extracción" (ej. en _Reflejo de Ti_ o _El cielo te está esperando_). Esto ocurre porque servicios como DoodStream, SBFast o Mystream detectan la IP del servidor (Render) y bloquean el scraping (403 Forbidden). Habrá que mejorar los `resolvers` o implementar una caída (fallback) que abra el `embedUrl` directo si falla la extracción del MP4 nativo.

## Actualizaciones Recientes (Agosto 2026)

### 1. Correcciones de Bugs (TypeScript y Lógica)

- **Pantalla de Inicio (Episodios Recientes):** Se corrigió la consulta en la pantalla principal para que llame a `animeApi.recentEpisodes()` y navegue directamente al reproductor del episodio recién salido, separándolo de la lógica general del catálogo de anime.
- **Errores de Tipado en Favoritos:** Se arreglaron errores de TypeScript al pasar `urlParams` y `rank` de forma innecesaria al componente `MediaCard`. Se estandarizó la interfaz `HistoryEntry` en el hook `useFavorites.ts` para mantener coherencia en las firmas de tipos.
- **Filtros del Catálogo:** Se corrigió el uso de `matchesAnimeCategory(item, animeType, false)` en `Catalog.tsx`, pasando los tres parámetros requeridos por la firma.

### 2. Soporte y Optimización para Smart TV

- **Android Manifest (Leanback):** Se inyectaron configuraciones en `AndroidManifest.xml` (`android.software.leanback`, `LEANBACK_LAUNCHER`, `touchscreen required="false"`) para que el APK generado sea 100% compatible y nativo en Android TV.
- **Navegación con Control Remoto (D-Pad):** Se actualizó el hook `useSpatialNav.ts` añadiendo `e.preventDefault()` en la tecla "Enter" para evitar que el navegador envíe clics dobles al invocar `.click()` de forma programática.
- **Estilos Visuales de TV:** Se añadió una clase CSS global para `[data-focus="true"]` en `index.css`, proveyendo de un contorno brillante (outline), transformaciones de escala y sobras (box-shadow) que aseguran que el usuario de TV jamás pierda de vista el elemento seleccionado por su control remoto.

### 3. Rediseño y Despliegue de APK Nativos

- **Rediseño de la sección Apps:** La pantalla `Apps.tsx` pasó de ser un texto básico a una **Landing Page Premium** empleando fondos radiales, diseño Glassmorphism, y micro-animaciones en tarjetas. Ahora muestra claramente los beneficios de las versiones Móvil y TV de AkashiVerse.
- **Descargas Directas (Forzadas):** Se añadió el atributo HTML `download` a las anclas de descarga, asegurando que las rutas de los instaladores no sean interceptadas por el enrutamiento de la SPA.
- **Compilación de APK Local con Java 17:** Se resolvieron incompatibilidades (Java `invalid source release: 21`) entre Capacitor 8 y el JDK del sistema mediante la modificación de las directivas `sourceCompatibility JavaVersion.VERSION_17` en los distintos archivos `build.gradle` (core, app, plugins), lo que permitió la correcta compilación mediante `gradlew assembleDebug`.

## NewApp / HAVEN — Progreso (17 Nov 2026)

- Scaffolding Kotlin multi-módulo creado en `NewApp/`: 25 módulos (2 apps, 10 core, 8 features, 3 providers, 2 IPTV), `build-logic` con 7 convention plugins, version catalog, docs (`arquitectura.md`, `convenciones.md`, `decisiones-pendientes.md`, ADRs 0001–0005) y CI en `.github/workflows/newapp-ci.yml`.
- Identidad **HAVEN** («YOUR WORLD OF ENTERTAINMENT»); `AkashiVerse` queda como nombre del repositorio. Documentados: paleta base, tipografía Atkinson Hyperlegible, estilo flat, foco D-Pad (borde + escala ~1.05×), riel lateral en TV y barra inferior en móvil.
- Catálogo: AGP 9.3.1, Kotlin 2.3.21, KSP 2.3.10, Compose BOM 2026.06.01, `minSdk 26`, `targetSdk 37`, `tv-material` 1.1.0, Navigation Compose 2.10.2, Media3 1.11.1, Room 3.0.3, Hilt 2.60.1, Retrofit 3.0.0.
- IPTV reducido a `data/iptv/parser` + `source`; EPG y health-check pospuestos. Proveedor inicial `data/providers/peliapi` creado (cliente/extractor/dto vacíos).
- En curso (sin commit): contratos `ContentProvider` y modelos de `core/model`, `ProviderRegistry` y cliente `peliapi`.
- `peliapi` revisado: endpoints `/api/v1/content/{search,catalog,info/:slug,servers,resolve}` y `/api/v1/tv/channels`; respuestas `{success,data,source}`; servidores `{name, server, language, embedUrl}`; resolución a `.m3u8`/`.mp4` vía `/resolve`. Nada de WebView.
- Verificación realizada: TOML/XML/Markdown/YAML OK; 25 `include(...)` ↔ 25 carpetas con build; grafo sin ciclos ni `feature→feature` ni `feature→core:data`. Limitaciones: sin JDK/Gradle no hubo compilación real; sin parser YAML ni renderizador Mermaid.
- Pendiente: implementar DTOs, mappers y cliente de `peliapi`; wrapper de Gradle; `applicationId`/paquete base; color de acento y texto; logo; configuración real de `peliapi`; listas IPTV y proveedores web.

### Avance posterior (17 Nov): contratos y cliente `peliapi`

- Implementados modelos en `core/model`: `MediaItem`, `MediaDetail`, `Season`, `Episode`, `StreamSource`, `StreamFormat`, `CatalogSection`, `ProviderInfo`/`ProviderCapabilities`, `MediaType`.
- `data/providers/api`: interfaz `ContentProvider` y errores normalizados (`ProviderException`, `ProviderErrorCode`). `data/providers/registry`: `ProviderRegistry` con proveedor activo, prioridades y fallback.
- `core/network`: `NetworkJson`, `OkHttpFactory` y `RetrofitFactory` (Retrofit 3.0.0 + kotlinx.serialization).
- `data/providers/peliapi`: DTOs, cliente Retrofit, mapper a dominio, ids compuestos `tipo:slug` / `tipo:slug:sX:eY`, proveedor con `preflight` → `resolve` y factory. URL base se inyecta; sin WebView.
- Documentación: `decisiones-pendientes.md` marca el contrato `ContentProvider` como resuelto y lista los endpoints mapeados de `peliapi`.
- Verificación: alias del catálogo, packages y balance léxico de 22 archivos Kotlin de producto OK; sin JDK/Gradle no hay compilación real.

### Avance posterior (17 Nov): ViewModels, UiState y tests de features

- `core/player`: `PlayerModule` (Hilt) expone un único `HavenPlayerController` para VOD y zapping.
- Ocho `@HiltViewModel` en `presentation/common`: `HomeViewModel`, `SearchViewModel`, `DetailViewModel`, `PlayerViewModel`, `LiveTvViewModel`, `FavoritesViewModel`, `HistoryViewModel`, `SettingsViewModel`, cada uno con su `UiState` inmutable y `StateFlow` (`WhileSubscribed(5_000)`).
- `SearchViewModel`: debounce 350 ms, `distinctUntilChanged`, `flatMapLatest` y estados `Idle/Loading/Empty/Success/Error`.
- `SettingsViewModel`: «Explorar» desactivado por defecto; con PIN configurado exige verificación; el PIN solo viaja a `SettingsRepository` (hash + salt). Gestión de fuentes M3U con refresco inmediato.
- `core:domain`: `LibraryRepository.removeProgress()`; `feature:livetv` ya no depende de `data:iptv/*`, usa `IptvRepository`.
- `core:testing`: `MainDispatcherRule`, `FakeSettingsRepository`, `FakeIptvRepository`; `FakeCatalogRepository` con fallos, retardo y registro de consultas.
- Tests (kotlinx-coroutines-test, reloj virtual): `HomeViewModelTest`, `SearchViewModelTest`, `DetailViewModelTest`, `SettingsViewModelTest` (17 casos). Sin JDK/Gradle no se ejecutaron.
- Docs: `arquitectura.md` elimina la excepción de Live TV y lista la capa de presentación; `decisiones-pendientes.md` registra el zapping parcial y la nueva capa; paleta/acento/texto/logo actualizados en `AGENTS.md` y en la tabla de diseño.

### Avance posterior (17 Nov): design system, componentes base y logo vectorial

- `core:designsystem`: `HavenColors` (12 tokens), `HavenTypography` (Atkinson Hyperlegible 400/700, 15 voces M3), `HavenTheme` con `HavenSpacing` (móvil por defecto, `HavenSpacing.Tv` de 48 dp de margen), `HavenFocusTokens` (borde 2 dp, reposo 1 dp, escala 1.05, 120 ms), formas cortas y `darkColorScheme` mapeado token a token. `res/values/haven_colors.xml` es el espejo XML para los `VectorDrawable`.
- Contraste verificado sobre `#111827`: texto 17.0:1, secundario 7.0:1, acento 7.3:1, bordes 2.35:1 (solo bordes); texto claro sobre cian 2.4:1, por eso `onPrimary = BgPrimary`.
- `core:ui`: `HavenFocusableCard`, `HavenPosterImage` (Coil 3 + fundido 120 ms), `HavenContentRow`, `HavenHeroCarousel` (máx. 5, 7 s, pausa con foco, solo `alpha`), `HavenButton` (3 variantes) y `HavenLoadingErrorEmpty`. El foco es borde + escala en `graphicsLayer`: cero sombras, cero `blur()`, cero elevación difuminada.
- Coil se movió de `core:designsystem` a `core:ui` (`api(coil.compose)` + `implementation(coil.network.okhttp)`); `core:designsystem` ya no depende de `core:model`.
- Logo: isotipo vectorizado desde `haven_logo_ref.jpg` (contornos con OpenCV, inclinación 107/186 conservada) en `ic_haven_logo.xml` a 108 dp con el dibujo a 100 dp. Los iconos adaptativos de `app-mobile` y `app-tv` lo reutilizan con `<inset>` de 25 dp, y `app-tv` declara `tv_banner.xml` (320×180) con wordmark y eslogan trazados desde los TTF con fontTools.
- Verificación: 15 XML bien formados, 12 tokens presentes en Kotlin y XML, sin literales de color fuera de los dos archivos permitidos, imports internos resueltos salvo los 3 falsos positivos conocidos (`R` generado, `ProviderErrorCode`). Sin JDK/Gradle no hubo compilación ni ejecución de tests; la validación del logo y del banner fue por rasterizado propio.
- Docs: `core/designsystem/README.md` y `core/ui/README.md` reescritos; `arquitectura.md` separa las dependencias de `core:ui` y `core:designsystem`; `decisiones-pendientes.md` marca el logo como resuelto (queda abierto el punto 4, pesos intermedios).
- Pendiente: wrapper de Gradle, `applicationId` definitivo, `peliapi` con URL real, listas IPTV y lista de proveedores web.

### Avance posterior (18 Nov): pantallas, navegación y shells de móvil/TV

- `core:ui` ampliado con componentes sin modelo: `HavenPosterContent`, `HavenPosterCard`, `HavenContentGrid`, `HavenTextField`, `HavenTopBar`, `HavenListRow`, `HavenToggleRow` y `HavenFormat` (duración, fracción y porcentaje de progreso).
- Ocho features con `presentation/common` (estado + cuerpo compartido) y variantes `mobile`/`tv`: home (hero ≤5 + filas + continuar viendo), search (debounce y rejilla), detail (póster, metadatos, Play cian, Mi lista, temporadas y episodios), player (Media3 a pantalla completa con controles propios y selector de calidad), livetv (pestañas de categoría, canales y zapping), favorites, history y settings (listas M3U, «Explorar» oculto + PIN y URL de `peliapi` editable).
- `app-mobile`: `HavenMobileApplication` (`@HiltAndroidApp`), `MainActivity` edge-to-edge, `ShellViewModel`, `HavenMobileApp` con `Scaffold` + `NavigationBar` + `NavHost`, y `HavenLibraryScreen` que alterna Mi lista/Historial.
- `app-tv`: `HavenTvApplication`, `MainActivity` con `HavenSpacing.Tv`, riel lateral overlay de 72 dp (232 dp expandido) que se expande con el foco, reglas de Atrás (player → anterior; riel en raíz → salir; riel en profundo → anterior; contenido en raíz → foco al riel; resto → anterior), diálogo de salida y riel oculto solo en el reproductor.
- Rutas en ambas apps: `home`, `search`, `livetv`, `library`, `settings`, `explore`, `detail/{mediaId}` y `player/{mediaId}?episodeId={episodeId}&title={title}`; los argumentos se codifican con `Uri.encode` y los opcionales llegan como `null`.
- `peliapi` configurable en caliente: `SettingsRepository.peliapiBaseUrl` + `PeliapiConfig` + `ProviderBootstrap` vuelven a registrar el proveedor; en debug el valor inicial es `http://10.0.2.2:3000` y ambos manifiestos `src/debug` permiten tráfico en claro. En release no hay URL ni cleartext.
- Tamaño de APK: `AndroidApplicationConventionPlugin` activa R8 (`isMinifyEnabled` + `isShrinkResources`) en `release` con `proguard-rules.pro` vacío en cada app; el bundle `compose` incluye `androidx.compose.animation` para `Crossfade`/`AnimatedVisibility`.
- Verificación: 27 XML bien formados, 158 archivos `.kt`, sin literales de color fuera de los tokens, llaves/paréntesis balanceados; quedan los falsos positivos conocidos del verificador (imports cuyo archivo tiene otro nombre, `R` generado, `BuildConfig`, `ProviderErrorCode`) y una línea >120 en `M3uParserTest.kt:15`. Sin JDK/Gradle no hubo compilación ni ejecución de tests.
- Docs actualizadas: `arquitectura.md` (pantallas, rutas, reproductor, shells, configuración en caliente y límite de APK), READMEs de `app-*` y de las 8 features, `decisiones-pendientes.md` (puntos 13/14 resueltos; wrapper, medición de APK, proveedores de «Explorar» y Deportes pendientes) y este `memoria.md`.
- Pendiente inmediato: generar wrapper de Gradle, compilar `:app-mobile` y `:app-tv` en Android Studio, ejecutar en emulador/dispositivo con `peliapi`, medir el APK release y validar foco D-Pad en el televisor objetivo.

## Avance completado (18 Nov 2026) — Compilación real, Tests, APK Release y Fase 2A (`NewApp/HAVEN`)

- **Identidad y wrapper**: `applicationId` actualizado a `com.akashidevhaven.mobile` y `com.akashidevhaven.tv`; wrapper de **Gradle 9.5.0** generado (`gradlew`, `gradlew.bat`, `gradle/wrapper/*`); `.github/workflows/newapp-ci.yml` actualizado para ejecutar tests unitarios y `assembleDebug` usando `./gradlew`.
- **Correcciones de primera compilación real**:
  - `M3uParser.kt`: `emit(...)` → `yield(...)` dentro de `sequence { ... }`.
  - `ProviderRegistry.kt`: `.map { it.provider }` en `candidatesLocked()`.
  - `HavenFocusableCard.kt`: `androidx.compose.ui.graphics.RectangleShape`.
  - `IptvDao.kt`: `sourceId` → `source_id` en la query SQL de borrado.
  - `HavenPlayerController.kt` + `libs.versions.toml`: añadido `androidx.media3:media3-exoplayer-dash` y uso de `setMediaSource(mediaSource, startPositionMs)`.
  - `DetailScreen.kt` (móvil/TV): copia local `val overview = detail.overview` para evitar smart-cast entre módulos.
  - `DatabaseModule.kt`: `androidx.sqlite.driver.bundled.BundledSQLiteDriver`.
  - `SettingsRepositoryImpl.kt`: corregido guardado y verificación del hash SHA-256 del PIN (`hash(...).hex()` y comparación directa de `ByteArray`).
- **Alineación `peliapi` (Fase 2A) y mejoras de reproducción (`comentarios del diseño extra.txt`)**:
  - Puerto por defecto en `debug` corregido de `:3000` a `:5555` (`SettingsRepositoryImpl.kt` + `SettingsContent.kt`).
  - `PeliapiIds`, `PeliapiMapper`, `PeliapiApi`, `PeliapiDto` y `PeliapiProvider`: preservan `provider` en el ID compuesto (`tipo@provider:slug`), lo reenvían en `info`/`servers`/`preflight`, y corrigen `${PeliapiProvider.PROVIDER_ID}` en secciones.
  - **Reanudación y pistas reales Media3**: `LibraryRepository.getProgress`, `PlayerViewModel` (reanuda desde progreso guardado > 5 s y < 95%, guarda al pausar y en `onCleared`), `HavenTrackSelector` + `HavenPlayerController` + `PlayerContent` (selección real de resolución de video, idioma de audio y subtítulos solo cuando existen pistas reales en el stream).
- **Verificación ejecutada**:
  - `:app-mobile:assembleDebug :app-tv:assembleDebug` → **BUILD SUCCESSFUL** (`22.94 MB` móvil / `23.44 MB` TV).
  - `testDebugUnitTest test` → **32/32 tests pasando** (`M3uParserTest` 4, `PeliapiMapperTest` 4, `DetailViewModelTest` 6, `HomeViewModelTest` 3, `PlayerResumeTest` 2, `SearchViewModelTest` 5, `SettingsViewModelTest` 8).
  - `:app-mobile:assembleRelease :app-tv:assembleRelease` → **BUILD SUCCESSFUL** (`app-mobile-release-unsigned.apk` = **6.66 MB**, `app-tv-release-unsigned.apk` = **6.65 MB**, muy por debajo de la regla de oro ≤ 50 MB).
- **Siguiente al retomar**: pruebas en dispositivo/emulador contra `peliapi` local (`:5555`) y **Xiaomi MiTV-MOOR6 (`venom`)**, seguido por Fase 2B–2E (nuevos proveedores VOD con `scrape-plan`, TV en vivo unificada, Deportes en directo y contenido de «Explorar»).

## Avance completado (18 Nov 2026) — Catálogo de fuentes IPTV abiertas (`NewApp/HAVEN`)

- **Dónde se conectan los canales:** `ProviderBootstrap` siembra canales integrados (`peliapi:tv` e `iptv-org:mx`) en Room; `feature:livetv` los observa vía `IptvRepository` y `LiveTvViewModel` los agrupa por `group-title`. Ajustes permite agregar listas M3U/M3U8 manuales que pasan por el mismo flujo (`PlaylistSource` → `IptvRepository.refresh()` → `PlaylistLoader`/`M3uParser` → Room).
- **Catálogo nuevo:** `core:model.RecommendedPlaylists` reúne 14 listas públicas de **iptv-org** (México, deportes, noticias y catálogo completo), **FreeCastHub** (canales públicos, noticias y deportes), **Nexonic** (verificados, México, noticias y catálogo completo) y **LegalStream** (noticias, deportes y entretenimiento), con id estable (`iptv-org:mx`, `freecasthub:news`, `legalstream:sports`…), descripción, categoría y repo de origen.
- **UI de Ajustes:** sección «Fuentes recomendadas» con un botón «Agregar» por lista (se desactiva y muestra «Agregada» cuando la fuente ya existe) y el alta manual de siempre. Nada se descarga en segundo plano.
- **Bootstrap:** `iptv-org:mx` deja de reemplazar la lista del usuario en cada arranque; la semilla recortada (120 HLS) solo se aplica si esa fuente no está configurada.
- **Parser:** soporta listas que escriben los atributos después del primer separador (`#EXTINF:0, tvg-logo="" group-title="",Nombre`, formato de LegalStream) sin ensuciar el nombre del canal.
- **Verificación:** `:app-mobile:assembleDebug` y `:app-tv:assembleDebug` → **BUILD SUCCESSFUL** (23.91 MB / 24.41 MB); `testDebugUnitTest test` → **39/39 tests** (nuevos: parser con atributos tras la coma y `addRecommendedSource`); `assembleRelease` con R8 → **6.71 MB / 6.69 MB**.
- **Docs actualizadas:** `arquitectura.md` (flujo de TV en vivo y catálogo), `decisiones-pendientes.md` (#23 resuelto y mediciones), `feature/settings/README.md` y este `memoria.md`.
- **Siguiente al retomar:** validar en dispositivo real que las listas recomendadas descargan y reproducen (incluido el tamaño de las completas), y continuar con Fase 2B–2E.

## Avance completado (18 Nov 2026) — Reproductor: multi-idioma, 4K y preferencia por título (`NewApp/HAVEN`)

- **Detección real de pistas:** `HavenTrackSelector` recorre todas las pistas soportadas (ya no solo la primera de cada grupo), deduplica audio por idioma conservando la seleccionada o la de más canales, y expone etiquetas legibles (`Español`, `Japonés · 5.1`). Las calidades se agrupan por altura y se etiquetan `4K (2160p)`, `2K (1440p)`, `1080p`, `720p`, etc.
- **Indicadores en UI:** `PlayerState.audioLanguageCount` y `maxVideoHeightPx` alimentan chips `N idiomas` y `4K` en la barra superior; el panel de ajustes confirma «4K real disponible» o «una sola resolución».
- **Cargando nueva configuración:** `PlayerState.isReconfiguring` se activa al cambiar calidad o idioma y se limpia al volver a `READY` (timeout de 900 ms audio / 1.4 s video). Se muestra como overlay de pantalla completa y como aviso dentro del panel, sin cerrar los ajustes.
- **Preferencia por título:** nuevo `TitlePlaybackOverride` + `PlaybackPreferences.withTitleOverride()`. `SettingsRepository` incorpora `titlePlaybackOverrides` y `setTitlePlaybackOverride()`; `SettingsRepositoryImpl` las guarda en SharedPreferences con prefijo `title_playback:` y el `FakeSettingsRepository` en memoria. El botón «Dejar esta configuración para esta película / toda la serie / todo el anime» solo se habilita tras un cambio manual y se reaplica al abrir cualquier episodio del mismo `mediaId`.
- **Tests nuevos:** `PlayerTitlePreferenceTest` (7) cubre override sobre globales, override parcial, encode/decode, alturas → preferencia y etiquetas de alcance.
- **Verificación:** `testDebugUnitTest test` → **52/52 tests**; `:app-mobile:assembleDebug` / `:app-tv:assembleDebug` → 23.04 MB / 23.54 MB; `assembleRelease` con R8 → **6.73 MB / 6.72 MB**.
- **Docs actualizadas:** `arquitectura.md`, `decisiones-pendientes.md` (#33), `feature/player/README.md` y este `memoria.md`.

## Pausa solicitada — 4 de diciembre de 2026

Pendientes reportados por el usuario para revisar al retomar:

- **Portadas:** todavía percibe baja calidad en el móvil, pese a los cambios para solicitar originales. Falta validar visualmente la resolución real de las imágenes recibidas y su presentación; no considerar este punto resuelto solo porque la compilación pase.
- **Fuentes y servidores:** algunos contenidos siguen mostrando que el servidor tardó en responder. Revisar los casos concretos y sus logs. En la última prueba aislada, Vidara entregó un enlace directo y VidHide no; no se puede dar por resuelta la disponibilidad de todos los servidores externos.
- **Solicitud de ampliar proveedores:** el usuario pidió dejar registrada también la incorporación de más proveedores, incluida la sección Explorar. Esta solicitud queda documentada sin implementar: no se agregó ningún proveedor nuevo para esa sección.

El debug más reciente quedó instalado en el móvil mediante USB, con el puente de API en el puerto 5555. El usuario pidió una pausa: no continuar cambios ni realizar nuevas instalaciones hasta que indique retomar.

### Referencia visual opcional — captura de Monsters, Inc.

El 4 de diciembre de 2026 el usuario adjuntó una captura y pidió conservarla como posible inspiración para el diseño de HAVEN. Es una referencia por evaluar al retomar, no un rediseño aprobado ni una sustitución de las decisiones visuales actuales.

Elementos observables que interesa conservar como referencia:

- Hero panorámico dominante, con los personajes a la derecha y la información del título a la izquierda.
- Fondo negro y degradados oscuros que integran la ilustración con los textos y las filas inferiores.
- Logotipo del contenido, metadatos y sinopsis breve junto a una acción principal de reproducción y acciones secundarias compactas.
- Navegación superior discreta, que deja protagonismo a la imagen.
- Filas horizontales debajo del hero, empezando por «Seguir viendo», con tarjetas apaisadas y foco claramente visible.
- Composición amplia como referencia especialmente útil para TV o pantallas horizontales; revisar su adaptación móvil antes de implementar.

La captura original permanece adjunta a la conversación. Aquí se registra su descripción; no se creó una copia local del archivo de imagen. Mantener la pausa y revisar esta opción con el usuario cuando vuelva.

## Trabajo retomado — 4 de diciembre de 2026

El usuario autorizó retomar las mejoras generales de HAVEN en móvil, TV y servidor. No solicitó instalar otro debug en esta intervención.

- **Subtítulos:** se respeta la elección de desactivarlos, sin activarlos de nuevo por una etiqueta del proveedor. Se muestran todas las pistas compatibles de cada grupo, se elimina el duplicado de «Desactivados» y se explica cuando no existen pistas seleccionables. Los subtítulos integrados en la imagen no se pueden ocultar. El renderizador nativo Media3 admite texto e imagen, conserva posiciones y usa Atkinson, tamaño configurable y fondo configurable.
- **Preferencias por título:** ahora guardan también activación e idioma de subtítulos, mantienen compatibilidad con los valores antiguos y conservan los cambios de sesión entre episodios/servidores. Guardar una opción parcial conserva las demás opciones ya fijadas. Quitar la configuración vuelve a aplicar los ajustes generales conservando la posición.
- **Calidad:** se vuelve a ordenar por idioma y calidad usando las preferencias del título/sesión. La interfaz distingue resolución realmente reproducida, máxima publicada por el stream y límite preferido. Un servidor de resolución única ya no ofrece botones que aparentan convertirlo en 4K.
- **Servidor:** preflight comparte trabajo concurrente del mismo episodio sin almacenar después URLs firmadas. Conserva respuestas útiles cuando otro proveedor no termina, acepta enlaces directos al agregarlos y da un margen acotado a una fuente de mayor calidad. Conserva Referer/Origin/User-Agent suministrados para que la comprobación y Media3 puedan usar las mismas cabeceras. Un idioma desconocido permanece desconocido; «Sub Español» no se convierte en audio castellano.
- **Continuación y recuperación:** se usa la precarga antes de borrarla; una nueva selección cancela la resolución anterior para impedir que un episodio viejo reemplace al actual. Si el stream permanece en buffer durante 20 segundos, prueba otra fuente disponible; agotadas las alternativas, ofrece un error recuperable.
- **UI móvil/TV:** ajustes del reproductor en un diálogo completo, pestañas compactas en móvil, riel en pantallas anchas, foco del mando y cierre con Atrás. Controles con objetivo de 48 dp, mayor legibilidad y texto oscuro sobre botones cian. Audio separado para películas/series/anime; aclaraciones sobre prioridad de preferencias y limitaciones de las fuentes.
- **Portadas:** TV usa el mismo cliente de imágenes configurado que móvil. Si falta un verdadero backdrop, los heroes/fondos encajan el póster en lugar de ampliarlo y recortarlo para llenar toda la pantalla. El hero conserva la identidad existente y limita el ancho de lectura en TV. Se elimina la duplicación de acciones que abrían la misma vista previa.

Verificación funcional: **47 pruebas locales Android y 24 del servidor aprobadas**. Prueba nativa de varias pistas de subtítulos compilada para Android, pendiente de ejecución en dispositivo. Ambas variantes debug compiladas, por debajo de 50 MB. No se instaló nada ni se reinició la API del usuario.

Pendiente de validación real: durante esta intervención no respondió la API local del puerto 5555. Revisar portadas recibidas, calidad efectiva, pistas y servidores con la API encendida y dispositivos reales. No dar por garantizada la disponibilidad de proveedores externos ni Full HD cuando el origen solo proporciona una miniatura o un stream de menor resolución. La referencia de Monsters, Inc. continúa como inspiración opcional, sin sustituir la identidad visual decidida.

## Correcciones de los casos reportados — 5 de diciembre de 2026

El usuario autorizó implementar los problemas observados en sus capturas y continuar el trabajo. Esta intervención prepara APK debug locales; no autoriza ni realiza otra instalación en el teléfono.

- **Identidad del contenido:** las alternativas entre proveedores buscan y verifican título, tipo y año cuando existe, usando el identificador propio del proveedor alternativo. Se rechazan otras temporadas, episodios, secuelas y remakes con año distinto. Los IDs numéricos sin título conocido no se reutilizan en otros proveedores. Las páginas de episodio se contrastan con la serie y el episodio solicitado; el resolver descarta videos publicitarios conocidos. Esto verifica la identidad publicada por el proveedor, no certifica visualmente cada archivo de su catálogo.
- **Corrección adicional en el móvil:** la recuperación mediante servidores suministrados vuelve a contrastar la ficha del candidato con la identidad original. Se reprodujo con una prueba el fallo por el que una búsqueda correcta seguida de una ficha equivocada podía entregar otra película; quedó corregido. Las pruebas cubren título distinto, remake de otro año y conservación de una alternativa válida.
- **Temporadas:** se conservan los identificadores propios de cada temporada relacionada, se infiere el número explícito de títulos como «2nd Season» y se excluyen películas/OVA/especiales de la agrupación de temporadas ordinarias. La selección determina los episodios mostrados y la acción de reproducción; el panel del reproductor también permite cambiar de temporada. No se inventan temporadas ausentes de la fuente.
- **Metadatos:** PelisPlus obtiene géneros, cartel, ficha y episodios del contenedor del título, sin mezclar enlaces ni categorías laterales de otras series. En «Fiel al amor» la validación real obtuvo Drama/Comedia, una temporada y 14 episodios; la página del episodio 1 devolvió cuatro servidores asociados a la serie correcta.
- **Portadas y vista previa:** las URLs conocidas de miniaturas de PelisPlus solicitan el original, con retorno a la miniatura si falla. Para «Fiel al amor» ambos recursos respondieron y el original pesó 98.570 bytes frente a 12.347 de la miniatura. En móvil, cuando solo hay póster, la vista previa usa una composición vertical con degradado y título legible; el verdadero backdrop mantiene su tratamiento panorámico. Se acortan sinopsis y categorías en la vista previa. Pendiente contrastar el resultado visual en el teléfono y el televisor.
- **Controles:** en vertical las acciones de saltar introducción/siguiente episodio quedan fuera del área estrecha de video. Con controles de pantalla completa visibles se integran en el flujo para evitar solaparse con la barra de progreso y «Similares». Se mantienen ajustes, pistas y resolución real del trabajo anterior.
- **Reproducción y red:** se detecta falta de avance y congelación de cuadros, se intenta otra fuente verificada y los reintentos vuelven a resolver URLs firmadas. Media3 permite adaptación al ancho de banda con preferencia máxima de hasta 2160p cuando existe, buffer acotado y alternativa de decodificador. Las cabeceras Referer/Origin/User-Agent de la extracción llegan tanto a la comprobación de medios como al reproductor; OkHttp ya no reemplaza el User-Agent específico del stream. Se corrigió además el desbordamiento de cabeceras de algunos proveedores con un límite HTTP de 64 KiB.
- **Validación de fuentes:** una respuesta HTTP 200 o una etiqueta «HD» ya no bastan. Se comprueban manifiestos y bytes de segmentos HLS, MP4/WebM y DASH sin DRM. Las variantes HLS se prueban comenzando por la resolución mayor. No se omiten licencias, autenticación ni CAPTCHA. La calidad desconocida permanece desconocida y no se promete 4K donde el origen no lo ofrece.
- **TV en vivo:** adaptador MXPlus con descubrimiento dinámico y comprobación de las señales públicas antes de exponerlas. En la prueba real respondieron 12 de 12: Canal 21, Canal 14, TV Migrante, France 24, Canal Once, TV UNAM, Canal 22, SMRTV, TV Puebla, Televisión Mexiquense, DW y RT. Esta prueba comprueba medios en red, no decodificación en el dispositivo. Las actualizaciones de canales en Room son transaccionales; las comprobaciones de listas públicas comparten un límite de concurrencia y leen muestras pequeñas para no competir excesivamente con la reproducción. Una falla temporal conserva el canal seleccionado y ofrece recuperación.
- **Proveedor adicional de anime:** integrado AnimeGratis, incluido en la lista del usuario. Se verificaron búsqueda y catálogo mediante su endpoint JSON y la lista completa declarada de 37 episodios de Death Note, incluidos los episodios 25 y 37. Una extracción real del episodio 1 produjo un stream cuya comprobación de medios fue satisfactoria. No se confunden todas sus opciones de embed con fuentes ya comprobadas.

### Verificación y límites que siguen pendientes

- **135 pruebas Android y 46 pruebas Node aprobadas**, sin fallos. `testDebugUnitTest test :app-mobile:assembleDebug :app-tv:assembleDebug` terminó correctamente. La regresión de identidad primero falló y después pasó con la corrección.
- APK móvil: `NewApp/app-mobile/build/outputs/apk/debug/app-mobile-debug.apk`, **24,79 MiB**. APK TV: `NewApp/app-tv/build/outputs/apk/debug/app-tv-debug.apk`, **25,23 MiB**. No se instalaron ni se enviaron al móvil y no se reinició la API que utiliza el usuario.
- **«Fiel al amor» sigue sin fuente reproducible verificada en esta red.** El preflight real terminó sin fuentes utilizables. Una comprobación independiente del CDN resuelto agotó 15 segundos tanto con Axios como con fetch, conservando las cabeceras originales y sin proxy de entorno. No hay evidencia para atribuirlo exclusivamente al cliente Android ni para dar este contenido por arreglado. Se mantiene el rechazo de contenido distinto como alternativa.
- **ESPN TV y Animax Clásico:** no se obtuvo una señal nativa verificable de las opciones analizadas; no se agregaron canales falsos ni se presentó ESPN Radio como ESPN TV. Seguir investigando fuentes disponibles y autorizadas antes de anunciarlos como incorporados.
- No se agregaron proveedores a la sección de adultos. Las correcciones del reproductor compartido no equivalen a ampliar esa sección.
- No hubo validación visual/decodificación nueva en móvil o TV: el teléfono se desconectó y no había AVD disponible. Los cambios del servidor necesitan ejecutarse con el código actualizado para que el usuario los pruebe; no asumir que un proceso antiguo los tiene cargados.
- Evidencia JSON de medios y metadatos: `.scrape/haven-public-tv/mxplus-live-validation.json`, `.scrape/haven-anime-candidates/animegratis-adapter-validation.json`, `.scrape/haven-anime-candidates/animegratis-playback-validation.json`, `.scrape/haven-general-validation/fiel-al-amor.json`, `.scrape/haven-general-validation/fiel-al-amor-playback.json` y `.scrape/haven-general-validation/stream-connectivity.json`. Las utilidades locales de análisis en `.tools/` están ignoradas y no forman parte de los APK.

## Restauración de Nuevos capítulos — 5 de diciembre de 2026

Tras la solicitud expresa de instalar el debug anterior, se actualizó el móvil A024 por USB,
se configuró `adb reverse tcp:5555 tcp:5555` y los logs confirmaron acceso de la app a
`http://127.0.0.1:5555`. Después el usuario reportó que faltaban las filas de capítulos nuevos.

- Causa: Inicio disponía de filas del catálogo de series/anime, pero no de un feed de episodios
  recientes. Se implementó `/api/v1/content/latest-episodes`, separado de los estrenos y del año
  de estreno de la serie. Conserva el orden del proveedor y la identidad propia de cada episodio.
- JKAnime: extracción limitada al bloque de programación, comprobando que la etiqueta de episodio
  coincide con su URL. SeriesFlix: bloque «Últimos Episodios», con temporada/episodio contrastados
  contra la etiqueta y póster unido por título y slug exactos a la ficha del mismo documento.
  Se preservan sufijos de slug; no se construyen identificadores a partir del título.
- Validación real del código: **32 episodios de anime y 12 de series**. Evidencia y muestras:
  `.scrape/home-episode-updates/live-validation.json`. Esto valida el feed de metadatos, no la
  reproducción ni la fecha absoluta de estreno de los 44 archivos.
- Móvil/TV: filas «Nuevos capítulos · Series» y «Nuevos capítulos · Anime», número de temporada/
  episodio, «Ver más» y aviso con reintento cuando no se reciben novedades. Abrir una tarjeta
  lleva a la ficha de su propia serie. Se usa la caché existente sin cambiar el esquema de Room.
- Los episodios se excluyen del hero y rankings del catálogo. Las comprobaciones de actualización
  del inicio usan un umbral de cinco minutos; la API comparte consultas y cachea dos minutos,
  conservando el feed funcional si falla el otro proveedor.
- Se pidieron también recomendaciones pornográficas por categoría. Esa ampliación no se
  implementó; se ofrecieron como alternativa mejoras generales de organización y filtros.
- Verificación: **140 pruebas Android y 50 Node aprobadas**; ambos APK debug compilan
  (móvil 24,79 MiB / TV 25,23 MiB). Esta nueva compilación aún **no se instaló**. La regresión
  de clasificación de episodios primero falló y luego pasó con la corrección.
- El proceso de API que está ejecutando el usuario devuelve **404** para la ruta nueva: necesita
  reiniciarse con el código actualizado. No se reinició su proceso ni se sustituyó otra vez su APK.
  La comprobación visual de estas filas en móvil/TV queda pendiente de cargar ambos cambios.

## Mejora visual de móvil y TV — 6 de diciembre de 2026

El usuario autorizó continuar de forma autónoma el pulido visual y de uso de ambas variantes.
Se mantuvieron la identidad HAVEN, Atkinson y las superficies oscuras con acentos cian.

- **Inicio:** eliminadas las repeticiones del Top 10 y de filas que volvían a mostrar el mismo
  catálogo. Se conservan Continuar viendo, capítulos nuevos, películas recientes, series, anime
  y recomendaciones, con encabezados más claros y menos marcos superpuestos en las portadas.
- **Hero:** composición vertical de 0,9:1 en móvil y panorámica de 2,8:1 en TV. El póster vertical
  conserva su proporción a la derecha en TV; una copia atenuada aporta ambiente al fondo sin
  desenfoque en tiempo real. Cuando falla la imagen, el hero se compacta. Los indicadores van
  debajo de la imagen, tienen objetivos de 48 dp y se distinguen con el mando; el foco pausa
  el relevo automático. El área no interactiva deja de exponerse como botón deshabilitado.
- **Navegación móvil:** cabecera más compacta, sin repetir el eslogan; el eslogan se mantiene
  en el menú. Barra inferior Material con cinco accesos: Inicio, Buscar, TV, Deportes y Mi lista.
  Ajustes sigue accesible desde la cabecera y el menú. El estado activo usa el acento cian.
- **TV:** tipografía secundaria y de controles más legible, foco mediante borde y escala ligera,
  recuperación del foco de las filas y ocultación de barras del sistema al recuperar la ventana.
  La capa ambiental del hero solo usa imagen, opacidad y degradados; no se añadió ninguna librería.
- **Controles compartidos:** nuevo `HavenFilterChip` para Inicio, búsqueda, categorías de TV y
  navegación de Ajustes. Objetivo mínimo de 48 dp, estado seleccionado accesible y foco visible.
  Se eliminaron sombras permanentes y bordes redundantes de las tarjetas; los botones centran
  su contenido. Los interruptores exponen su estado y rol correctos a accesibilidad.
- **Ajustes:** accesos por General, Reproducción, Almacenamiento, Contenido, Fuentes y API fuera
  del área desplazable. Se verificó que saltar a Reproducción conserva la navegación visible.
  Móvil aprovecha la cabecera del shell para evitar el título duplicado; TV conserva la propia.
- **Búsqueda:** limpiar, voz y enviar disponen de objetivos de 48 dp. Voz y limpiar no compiten
  simultáneamente por el ancho del campo. Se mejoraron la etiqueta accesible, el tamaño del
  texto y los selectores de vista; las sugerencias con año usan el año del dispositivo.
- **Estados:** carga, vacío y error mantienen una presentación común, iconografía existente,
  textos legibles y recuperación. «Quitar de Continuar viendo» tiene área de 48 dp y etiqueta.

### Verificación y artefactos

- **141 pruebas Android aprobadas, 0 fallos**, sobre la instantánea de integración aislada.
  Los 39 casos de los módulos de UI también pasaron por separado. Ambas apps debug compilaron.
- Las verificaciones iniciales coincidieron con cambios y compilaciones paralelas en los módulos
  de tráileres y Explorar. Se conservaron esos archivos y se compiló una copia independiente en
  `.tools/ui-review/NewApp`, sin competir por la caché ni los directorios de salida originales.
  La copia integrada final compiló correctamente y su suite completa pasó.
- APK definitivos de esta revisión, guardados de forma estable para la próxima instalación:
  `.tools/ui-review/dist/app-mobile-debug.apk` (**24,42 MiB**) y
  `.tools/ui-review/dist/app-tv-debug.apk` (**24,88 MiB**). Hashes y procedencia en
  `.tools/ui-review/dist/build-manifest.json`. Usar estos artefactos para probar esta revisión;
  los APK de los directorios de trabajo normales pueden corresponder a otra compilación paralela.
- Logs: `.tools/ui-review/isolated-build.log` y `.tools/ui-review/isolated-tests.log`.
- Revisión visual nativa en emulador Android 36: móvil de 384 dp de ancho y formato TV de unos
  960 × 540 dp; navegación con teclas D-Pad, búsqueda con fuente al 130 % y salto por temas de
  Ajustes. El tamaño de fuente original se restauró. La ventana TV simulada no sustituye una
  prueba de rendimiento o reproducción en el Xiaomi MiTV con Android TV 11.
- Capturas en `NewApp/docs/assets/ui-review/`: móvil, búsqueda con texto ampliado, Ajustes,
  Inicio TV y foco del mando. Son capturas del renderizado nativo, no maquetas web.
- Solo se instalaron las compilaciones en el emulador desechable `emulator-5580`. **No se instaló
  esta revisión en el móvil del usuario ni se reinició su API de 5555.** La revisión de capítulos
  nuevos utilizó un proceso local aislado en 5561 con las rutas actuales.
- Se mantuvieron los pendientes sobre disponibilidad de fuentes externas y calidad real del
  origen; esta revisión visual no garantiza que todos los servidores reproduzcan ni que exista 4K.
- Al finalizar se cerraron el emulador de revisión y el servidor aislado de 5561. Se comprobó
  la fuente del sistema restaurada a 1,0; no se cerró la API del usuario ni otros dispositivos.

## Corrección de capítulos nuevos y reanudación — 6 de diciembre de 2026

- Inicio reconstruye dos filas independientes, «Nuevos capítulos de series» y «Nuevos capítulos
  de anime». Cada «Ver más» utiliza su propia clave y filtra exclusivamente su tipo y entradas
  con temporada y episodio; elimina duplicados y no incorpora títulos generales del catálogo.
  Las pantallas compartidas conservan esta separación tanto en móvil como en TV. Una fuente
  vacía conserva su encabezado y permite actualizar sin ocultar la otra fila.
- La API antigua de 5555 devolvía 404 para `/api/v1/content/latest-episodes`. Se sustituyó el
  proceso antiguo por las rutas actuales durante la primera corrección. Al reanudar, la API
  del usuario volvió a estar disponible en 5555 y se verificaron 12 entradas de series y 32
  de anime. No se modificaron los scrapers en esta corrección.
- Instantánea compilada en `.tools/episode-fix/NewApp`: 145 pruebas Android sin fallos y
  ambas variantes debug generadas. Al reanudar pasaron nuevamente los cinco casos específicos
  de `EpisodePresentationTest` y las cuatro pruebas de `haven-api/test/episode-updates.test.js`.
- APK móvil estable: `.tools/episode-fix/dist/app-mobile-debug.apk`, 25.623.794 bytes,
  SHA256 `2745EBF1DD530077E66450972EEE69D68367923F2E429EBDA0561F40403D93D2`.
  Este APK sí se instaló con `-r` en el móvil durante la primera corrección; no se borraron
  sus datos. Esta anotación sustituye el estado anterior de «solo instalado en emulador».
- La comprobación visual completa de ambos «Ver más» sigue pendiente: inicialmente el móvil
  pasó a reproducción y después el usuario solicitó una pausa. En la reanudación se preparó
  un verificador ADB que compara también los títulos visibles con el tipo recibido por la API.
  La prueba unitaria sí confirma que las listas no mezclan series y anime.
- Se cerraron el emulador desechable `emulator-5580` y la API temporal de 5561 de esta
  reanudación. La API del usuario en 5555 se conservó. Al pedir nuevamente el envío del debug,
  ADB y los dispositivos USB presentes aún no detectaban el móvil; se solicitó reconectarlo
  y aceptar la depuración. La nueva instalación queda pendiente de que aparezca por ADB.

### Instalación y comprobación física completadas

- El móvil `0002015CK000787` volvió a aparecer por ADB. El primer puerto USB interrumpía
  repetidamente las transferencias con `Input/output error` y `EOF`. Tras cambiar de puerto,
  `adb install --no-streaming -r` finalizó con `Success`, conservando los datos de HAVEN.
- Se restableció `adb reverse tcp:5555 tcp:5555` y se abrió HAVEN en el móvil.
- **Pendiente cerrado:** se pulsaron ambos «Ver más» en el dispositivo real. Series mostró
  su encabezado y **12 capítulos**; anime mostró su encabezado y **32 capítulos**. Además
  del contador, se compararon los títulos visibles con los grupos de la API: pertenecían
  al tipo esperado y no había títulos exclusivos del otro grupo. Se regresó a Inicio.
- Evidencia en `.tools/episode-fix/phone-verification.json`, `series-list.xml`, `anime-list.xml`
  y el manifiesto actualizado `.tools/episode-fix/dist/build-manifest.json`. Estas comprobaciones
  sustituyen las notas anteriores que dejaban pendiente la prueba física y la reinstalación.

## Reproducción directa de capítulos nuevos — 6 de diciembre de 2026

- A petición del usuario, las tarjetas de «Nuevos capítulos de series» y «Nuevos capítulos
  de anime» ahora abren directamente el reproductor del episodio anunciado. La acción se
  aplica tanto a las filas de Inicio como a las listas de «Ver más», en móvil y TV.
- Se conserva el ID completo del episodio, con proveedor, temporada y número. El ID de la
  obra padre viaja por separado para detalles, progreso y preferencias del título. La acción
  compartida vive en `feature/home/.../common/EpisodeNavigation.kt`; las tarjetas normales
  del catálogo siguen abriendo su vista previa. Esta petición sustituye la decisión anterior
  de abrir la ficha de la obra al pulsar un capítulo nuevo.
- Se añadieron tres pruebas de navegación: episodio exacto para ambos tipos, vista previa
  de catálogo e imposibilidad de iniciar un episodio arbitrario si falta el identificador.
  Pasaron 53 pruebas de Inicio, reproductor y proveedor Peliapi; debug móvil y TV compilaron.
- Se instaló en el móvil `0002015CK000787` con `-r`, preservando datos y conexión USB a 5555.
  En «Ver más» se comprobó que Canada's Drag Race abre T7 Cap. 3 y Tensei Kizoku 3rd Season
  abre T3 Cap. 11, coincidiendo con las tarjetas y el feed. La comprobación confirmó la ruta
  y el episodio mostrado; no se esperó a resolver/reproducir completamente cada stream.
- Nuevos artefactos estables en `.tools/episode-playback/dist/`, manifiesto con hashes y
  procedencia; APK móvil SHA256
  `F516C3B9E463002C2C26F9CE9236294531F2588C0DFB0594C8B2FCEC2176D3B9`.
  Evidencia física: `.tools/episode-playback/playback-verification.json` y XML de cada player.

## Fuentes, publicidad, máxima calidad y TV — 6 de diciembre de 2026

El usuario aportó el log de Pati y autorizó corregir la selección de anuncios/fuentes,
las esperas, priorizar 4K disponible y ampliar los canales funcionales.

- **Resolución:** `collectReady` ahora acepta trabajos diferidos con concurrencia limitada y
  aborta el trabajo sobrante al elegir un resultado o vencer el presupuesto. El preflight
  utiliza dos comprobaciones simultáneas y prioriza calidades verificadas. La cola compartida
  del navegador es cancelable, no deja esperas abandonadas y admite dos páginas por defecto,
  respetando la configuración externa. Se eliminó el lanzamiento simultáneo de hasta ocho
  extractores y la cifra de canales ofrecidos ya no limita la lista a los primeros ocho.
- **Publicidad y fuentes:** el extractor de navegador ya no devuelve el primer MP4/HLS de la
  red. Consulta las fuentes configuradas en JW Player/Video.js y el video nativo de origen
  correspondiente; rechaza candidatos ambiguos, rutas publicitarias conocidas y ventanas
  emergentes. No inspecciona videos nativos de iframes de otro origen como evidencia de la obra.
  Los embeds duplicados se comprueban una sola vez y etiquetas de idioma contradictorias
  para la misma fuente se presentan como Automático. Esto no elimina publicidad incrustada
  dentro del propio archivo de video ni garantiza reconocer cualquier anuncio desconocido.
- **Pati:** en prueba real T1 E1 produjo un HLS validado de 1080p. T1 E2 sigue sin una fuente
  reproducible entre las comprobadas. La API indica `resolutionHandled=true`; el cliente nuevo
  evita repetir el cascade completo para acabar en un timeout artificial. APIs antiguas sin
  el campo conservan el fallback anterior. No se ha afirmado que el capítulo 2 esté reparado
  en los hosts externos ni se han sorteado sus CAPTCHA.
- **4K:** `HavenTrackSelector.applyQualityPreference` selecciona el mayor bitrate compatible
  con el techo elegido y elimina el límite automático por tamaño físico de pantalla. 4K tiene
  techo 2160; «Máxima (Auto)» selecciona la mejor pista compatible sin techo. Límites manuales
  como 720p se respetan. No se inventan pistas ni se fuerza a superar la capacidad del decoder.
- **TV:** nuevo descubrimiento de listas M3U configurables mediante `IPTV_PLAYLIST_URLS`,
  activadas localmente las listas públicas de México y España de iptv-org. No se incrustan
  nuevas listas ni credenciales en el código de la app. Hay deduplicación por identidad,
  categorías, logos y alternativas por señal. Se comprueban manifiestos y segmentos antes
  de publicar canales; si falla una variante de alta resolución se prueba su alternativa.
  El catálogo anterior sigue visible mientras se revalida. El sondeo de prueba llegó a
  **181 señales** frente a 19 en la API anterior; la API desplegada confirmó **165** durante
  su calentamiento. La disponibilidad y el número varían con los emisores y la región.
- **Verificación:** 151 pruebas Android aprobadas y ambas variantes debug compiladas;
  se volvió a comprobar core/player tras el ajuste final de máxima calidad. 59 pruebas Node
  aprobadas, incluyendo cancelación, publicidad antes del video, rechazo de candidatos de red
  sin fuente principal, listas IPTV y alternativas de señal.
- **API principal actualizada y en ejecución en 5555**, PID inicial 21044, registrado también
  en `.tools/stream-quality/api-live.pid`. Logs en `.tools/stream-quality/api-live.log` y
  `api-live-error.log`. Salud final: sin páginas activas ni peticiones en cola. Se cerró la
  API temporal de 5561 y su navegador; se conservó la API principal.
- **Debug nuevo pendiente de instalación:** el móvil dejó de aparecer por ADB. Artefactos
  estables en `.tools/stream-quality/dist/` y manifiesto `build-manifest.json`; móvil de
  25.749.667 bytes, SHA256 `900F623572EC39355267B61BD4E1A2B5D20F42F19528EBCF113C041A755638DE`.
  TV de 26.212.278 bytes. Al próximo envío usar estos APK, que incluyen reproducción directa
  del capítulo nuevo y estas correcciones. El móvil aún conserva el debug de episode-playback.

## Recomendaciones al terminar y descubrimiento — 6 de diciembre de 2026

El usuario autorizó agregar recomendaciones tras la reproducción y otras mejoras útiles
para HAVEN en móvil y TV, con autonomía para implementarlas.

- Nueva pantalla **«¿Qué vemos ahora?» / «Porque viste…»** al finalizar realmente un video:
  requiere fin de reproducción, primer fotograma renderizado y ausencia de errores. No se
  muestra en directos, cargas ni fallos. Si existe siguiente episodio y autoplay está activo,
  conserva prioridad; al cancelar autoplay o tenerlo desactivado se ofrece avance manual.
- Recomendaciones por contenido relacionado, tipo y género disponible, con prioridad para
  títulos guardados y valoración. Se excluyen el contenido actual, duplicados entre
  proveedores y títulos completados identificables en los candidatos. Explorar mantiene
  su catálogo separado del normal. No se inicia automáticamente otra película recomendada;
  «Ver detalles» abre la vista previa habitual.
- Acciones funcionales: **guardar/quitar de Mi lista**, **No me interesa**, **Deshacer** y
  **recuperar sugerencias ocultas**. Las exclusiones persisten localmente en ajustes y se
  aplican también a las recomendaciones de Inicio. La identidad usa título normalizado,
  tipo, año y espacio público/Explorar para evitar depender solo del ID de proveedor.
- Inicio explica el contexto de recomendaciones con el último título terminado disponible.
  Se conserva el filtrado del historial y de favoritos y se evitan sugerencias ocultas.
- Ajustes de reproducción incorpora **«Recomendaciones al finalizar»**, activado inicialmente,
  independiente de «siguiente episodio». Progreso final guardado al recibir el fin real del
  reproductor, además del guardado periódico existente. Se incluyen volver a ver, explorar,
  reintentar sugerencias y estados de carga/error/vacío sin impedir usar esas salidas.
- UI nativa compartida: disposición vertical en móvil y dos columnas en TV, imágenes con
  proporción conservada, márgenes seguros, desplazamiento, foco cian y controles con D-pad.
  Sin nuevas dependencias ni cambios de API en esta entrega.
- **Verificación:** 158 pruebas en 35 suites, cero fallos/errores, ambos APK debug compilados.
  Snapshot aislado `.tools/post-play/NewApp`; 330 archivos de código/configuración coinciden
  con el origen al empaquetar. Logs `postplay-integration.log` y `visual-refinement-build.log`.
- Revisión visual e interacción en emulador API 36 de solo lectura: guardar, ocultar,
  deshacer, foco y acción con D-pad, estado vacío y texto al 130 %. Capturas reales del
  componente compartido en `NewApp/docs/assets/post-play/` y evidencias XML/JSON en
  `.tools/post-play/`. La actividad de demostración existe solo en `src/debug`; conserva
  el permiso de tráfico HTTP local del manifiesto debug y no forma parte de release.
  Esta revisión usa datos de demostración con portadas reales: no prueba el final de una
  película real ni un televisor físico. El arranque frío de esa actividad produjo ANR de
  foco en el emulador; la revisión final pasó esperando la ventana enfocada y con arranques
  cálidos. No se ha atribuido ese ANR al flujo de fin de reproducción de producción.
- **APK vigentes:** `.tools/post-play/dist/app-mobile-debug.apk` (25.885.004 bytes,
  SHA256 `EAE195103A4A575EAFB40AA53E67BD0287F273EE601D0E0A360EB00DC0297E2F`) y
  `app-tv-debug.apk` (26.347.541 bytes). Manifiesto y hashes en el mismo directorio.
  Sustituyen los APK anteriores de stream-quality para el próximo envío. **No instalados
  en móvil físico en esta entrega**: únicamente estaba conectado el emulador de pruebas.

### Instalación del debug post-play en móvil — 6 de diciembre de 2026

El usuario inició manualmente la API y pidió enviar el debug. Instalado con adb install -r (Success), conservando datos, en A024 / 0002015CK000787. APK vigente: .tools/post-play/dist/app-mobile-debug.apk, SHA256 EAE195103A4A575EAFB40AA53E67BD0287F273EE601D0E0A360EB00DC0297E2F. HAVEN abierta en MainActivity (Status: ok) y pantalla Inicio comprobada mediante UI XML. Conexión por USB: reverse tcp:5555 tcp:5555, API por defecto http://127.0.0.1:5555. API del usuario escuchando en 5555, PID observado 22024; no se reinició. Evidencia en .tools/post-play/phone-installation.json y phone-install-check.xml. Queda actualizada la nota anterior: este debug ya está instalado en el móvil físico.

## Continuidad, temporadas, años y tráileres — 6 de diciembre de 2026

El usuario reportó años ausentes, pidió aviso del siguiente episodio a 85 segundos del
final, marcar automáticamente el anterior al comenzar el sucesor, corregir tráileres de
otras obras y recuperar temporadas faltantes. Autorizó continuar las correcciones.

- **Continuidad:** política compartida `EpisodeContinuity.kt`. Aviso a 85 segundos del
  final en episodios con duración mayor a ese margen. La cuenta automática conserva el
  intervalo configurado (3–12 s), se congela al pausar o hacer buffering, y permite cancelar
  para ver créditos. No se activa durante carga/error/directos ni sin primer fotograma.
  En vertical se muestran Siguiente y Ver créditos fuera del video y antes de la ficha;
  pantalla completa conserva Siguiente/Cancelar. Las opciones se reinician por episodio.
- **Visto automático:** la transición automática registra el episodio saliente como pendiente.
  Solo lo marca visto y guarda completado su progreso cuando el sucesor solicitado realmente
  está reproduciendo, ya entregó un fotograma y corresponde a la fuente seleccionada. Solicitar
  el siguiente o fallar al resolverlo no basta. La navegación manual no usa esta finalización.
- **Temporadas/partes:** el servidor busca coincidencias de familia dentro del mismo proveedor,
  excluye películas/OVA/obras distintas y conserva cada slug. Espera los resultados de temporadas
  dentro de un presupuesto acotado, con concurrencia dos, en lugar de descartar las lentas tras
  el primer éxito. El mapper Android convierte cada parte antes de agrupar: mantiene IDs locales,
  une las partes de la temporada y numera sin perder episodios cuando ambas empiezan en 1.
  El título del reproductor usa el número mostrado, sin confundirlo con el ID local del proveedor.
- **Selección/reanudación:** actualizar progreso ya no sustituye una temporada elegida por el
  usuario. Abrir una segunda parte comienza en su episodio local; tras verlo, la acción principal
  sigue desde el último visto en lugar de volver a episodios anteriores de la primera parte.
- **Años:** recuperación desde metadatos de estreno y fechas del proveedor o año explícito entre
  paréntesis. No se interpreta un número narrativo como Blade Runner 2049 como año de estreno.
  El servidor reutiliza el año confirmado en búsquedas posteriores; Room actualiza los años
  ausentes de las tarjetas al consultar el detalle. Inicio omite el subtítulo si no hay año fiable.
- **Tráileres:** eliminado el fallback por primera palabra, coincidencia parcial/artista y el
  primer resultado libre de yt-dlp. iTunes exige identidad completa y tipo/año compatibles;
  anime usa un registro Jikan con título o alias completo y temporada/año correctos. Solo se
  resuelve el enlace de ese registro. El detalle puede recibir el preview verificado de forma
  asíncrona sin bloquear la ficha. Si no existe uno verificable se conserva la portada propia.
- **Prueba real de API temporal 5561:** Slime devolvió año 2018 y temporadas 1 (24 episodios),
  2 parte 1 (12), 2 parte 2 (12), 3 (24) y 4 (24). La unión Android deja la temporada 2 en 24
  episodios con slugs originales para resolver sus enlaces. Esto verifica el listado del
  proveedor, no la disponibilidad de reproducción de cada uno de los 96 episodios.
  No hubo tráiler directo verificable para Slime: se devolvió null, nunca otro anime.
  JSON en `.tools/episode-continuity/slime-detail.json` y `slime-preview.json`.
- **Verificación:** 165 pruebas Android en 36 suites y 65 Node, cero fallos/errores. Compilación
  completa de ambos debug y nueva comprobación de detalle después del último ajuste de selección.
  Snapshot aislado `.tools/episode-continuity/NewApp`; 333 archivos coinciden con el origen.
  Logs `android-regression.log`, `android-final-selection.log` y `.tools/episode-continuity-node.log`.
- **UI:** componente PlayerContent real renderizado con estado controlado en una actividad solo
  debug. Confirmados aviso a 85 s, botones visibles y cancelación en vertical; en distribución
  TV, foco y cancelación mediante D-pad. Capturas `NewApp/docs/assets/episode-continuity/`,
  XML y `ui-verification.json` en `.tools/episode-continuity/`. No se reprodujo un episodio real
  ni se probó un televisor físico. El emulador tuvo ANR de System UI en el arranque; se resolvió
  el diálogo y se comprobó la interfaz en arranque caliente. Emulador restaurado y cerrado.
- **Debug vigente listo, aún sin instalar en el móvil físico:**
  `.tools/episode-continuity/dist/app-mobile-debug.apk`, 26.008.793 bytes,
  SHA256 `1D2B950F7C328333D97188C7825441E4D2C1ECDA555217150AAC68405002DF73`;
  TV `app-tv-debug.apk`, 26.471.014 bytes. Manifiesto y hashes en el mismo directorio.
  Estos sustituyen los APK de post-play para el próximo envío; el teléfono conserva aquel debug.
- **API:** cerrada la instancia temporal de 5561 con sus procesos hijos. No se reinició la API
  manual del usuario. Al cierre no había listener en 5555; para probar estas correcciones hay que
  iniciar la API con el código actualizado e instalar el debug nuevo. Estado en `cleanup.json`.

### Debug de continuidad instalado en móvil — 6 de diciembre de 2026

Instalado el APK vigente .tools/episode-continuity/dist/app-mobile-debug.apk (SHA256 1D2B950F7C328333D97188C7825441E4D2C1ECDA555217150AAC68405002DF73) en A024 / 0002015CK000787 con adb install -r: Success. MainActivity abierta y en primer plano, Status: ok. Conexión USB reverse tcp:5555 tcp:5555 confirmada; API manual del usuario escuchando en 5555 (PID observado 14364), sin reiniciarla. Evidencia en .tools/episode-continuity/phone-installation.json. La instalación pendiente de la nota anterior ya está completada.

## Pulido visual de HAVEN en móvil y TV — 6 de diciembre de 2026

El usuario aprobó aplicar las recomendaciones de diseño a Inicio, vista previa,
reproductor y ajustes, conservando identidad, colores, Atkinson y navegación.

- **Inicio:** hero móvil adaptado a aproximadamente 40 % del alto, con límite de 240–340 dp.
  Indicadores del carrusel integrados sobre la imagen y botones con espacio reservado;
  se conserva el relevo y la pausa por foco. Primer carril visible en la pantalla inicial.
  En TV, cuando falta un backdrop real se compone el póster con márgenes, esquinas suaves
  y fondo del sistema, sin inventar una imagen panorámica ni usar blur. Encabezados de filas
  más discretos en móvil. Barra inferior móvil de 72 dp, cinco destinos conservados.
- **Vista previa:** Ver ahora, Mi lista y Episodios/Detalles agrupados junto a los metadatos.
  Pausa/reintento y sonido son controles de 48 dp sobre el video con el foco común de HAVEN.
  Se eliminaron acciones duplicadas debajo de la sinopsis. Sinopsis de tres líneas con
  Leer más/Leer menos; portada alineada arriba cuando no hay backdrop para preservar rostros.
  Cerrar la vista previa usa también el contenedor enfocable compartido.
- **Ajustes:** nueva `HavenChoiceRow` compartida: fila con valor actual y lista vertical
  de opciones, selección marcada y radio accesible. Aplicada a pantalla inicial, región,
  calidad, idiomas por tipo, subtítulos, velocidad, salto y cuenta regresiva. Callbacks
  originales y persistencia del ViewModel conservados; se explica la prioridad del ajuste
  por título y la diferencia entre subtítulos seleccionables e integrados en la imagen.
- **Mando:** grupos de foco para recorrer toda la lista, foco inicial en el valor actual y
  retorno al activador al elegir o cerrar. Se corrigió una pérdida de foco al alternar toque
  y D-pad: en TV se pide modo Keyboard al propietario correcto del diálogo y del activador.
  Verificado el recorrido completo desde 4K hasta 360p y el retorno a Calidad máxima.
- **Reproductor:** progreso con trazo fino y cursor circular, área táctil mínima de 48 dp y
  borde de foco visible. Etiqueta de calidad neutra y sin check que insinuara una capacidad
  sin detectar. En móvil horizontal se priorizan título, metadatos y controles; la sinopsis
  sigue disponible en la ficha. TV mantiene su resumen. Aviso a 85 s y Cancelar conservados.
- **Sistema visual:** botones con radio compartido de 12 dp, secundarios de menor intensidad
  y terciarios sin borde en reposo. El foco cian sigue visible; no hay nuevas bibliotecas,
  bitmaps decorativos, cambios de familia tipográfica ni efectos pesados.
- **Verificación:** 165 pruebas Android en 36 suites, cero fallos/errores, con ambos debug
  compilados. Regresión final en `.tools/visual-polish/android-final-regression.log`.
  336 archivos de código/configuración coinciden con el snapshot aislado de compilación;
  lista de 16 archivos cambiados y hashes en el manifiesto de distribución.
- **Revisión visual/interactiva:** emulador Pixel_7 API 36 de solo lectura. Componentes
  nativos de producción con datos controlados y portadas reales, solo en `src/debug`.
  Cabecera y barra inferior reales reutilizadas en móvil. Comprobados Inicio, vista previa,
  guardado en Mi lista, expansión de sinopsis, cambios de calidad/idioma, texto al 130 %,
  desplazamiento táctil y recorrido completo de calidades con D-pad. Reproductor comprobado
  a 800x360 dp en móvil horizontal y 960x540 dp en distribución TV, con sinopsis extensa y
  controles/progreso/Cancelar accesibles. Capturas en `NewApp/docs/assets/visual-polish/`;
  XML y `ui-verification.json` en `.tools/visual-polish/`. No se verificó reproducción real
  de red ni un televisor físico en esta entrega. Se restauró y cerró el emulador.
- **Incidencias de la revisión resueltas:** el primer fixture JSON creado con PowerShell
  quedó envuelto en un objeto y falló al iniciar; se regeneró mediante Python como array,
  conservando por separado metadatos de cada obra. El fixture final funciona y está excluido
  de release. El aviso de Android al entrar por primera vez en pantalla completa se cerró
  solo en el emulador. Se retiró una captura inicial inválida del lanzador.
- **Debug vigentes preparados, pendientes de instalar en el móvil físico:**
  `.tools/visual-polish/dist/app-mobile-debug.apk`, 26.276.143 bytes,
  SHA256 `1BF1A4FED067B32D1DD8DA53331AA0103E544AD624DD398807A5BE5A7410A5D2`.
  TV: `app-tv-debug.apk`, 26.476.366 bytes,
  SHA256 `B144B02E98E856DCD48CF009B37FA08E8093D2B0EE976ABBB0F638FD99271C71`.
  Ambos por debajo de 50 MB. Manifiesto `build-manifest.json` y `source-hashes.json`
  en el mismo directorio. Sustituyen los APK de episode-continuity para el próximo envío;
  la última instalación física registrada sigue siendo la de episode-continuity.
- **Servidor:** no se modificó ni reinició la API. Este cambio de UI no requiere reiniciar
  el servidor; al próximo envío se conectará por USB a 5555 como en las instalaciones anteriores.

### Debug de pulido visual instalado — 6 de diciembre de 2026

A petición del usuario, instalado .tools/visual-polish/dist/app-mobile-debug.apk en A024 / 0002015CK000787 con adb install -r: Success, conservando datos. SHA256 1BF1A4FED067B32D1DD8DA53331AA0103E544AD624DD398807A5BE5A7410A5D2. HAVEN abierta en MainActivity, Status: ok y primer plano confirmado. Reverse USB tcp:5555 tcp:5555 activo; API del usuario escuchando en 5555 (PID observado 14364), sin reiniciarla. Evidencia en .tools/visual-polish/phone-installation.json. Queda completada la instalación pendiente de la nota anterior.

### Cambio de audio con continuidad — 6 de diciembre de 2026

- Solicitud: cambiar idiomas en películas, series y anime conservando el minuto, y añadir mejoras relacionadas. El usuario indicó expresamente NO instalar nada más en el móvil por ahora. Se respetó: solo hubo instalaciones en el emulador desechable `emulator-5580`; la última instalación física sigue siendo visual-polish.
- Audio nativo: selección de pistas reales de Media3; el estado seleccionado se confirma desde el reproductor. Conserva posición exacta (incluido 0), intención de pausa/reproducción y velocidad. Las preferencias pueden guardarse para el título mediante el control existente; solo se guarda el idioma detectado tras un cambio satisfactorio.
- Cambio de fuente: usa exclusivamente alternativas de la misma lista resuelta para el contenido/episodio actual. Conserva posición y velocidad; aplica las preferencias de subtítulos independientemente del audio. Transacción limitada a 20 segundos con recuperación de fuente, posición, pausa, selección y preferencias anteriores ante error, espera agotada, duración incompatible o contradicción entre idioma solicitado y detectado. Detener/salir cancela la transacción y evita que se reinicie después.
- Idiomas: `AudioLanguage.kt` normaliza etiquetas y BCP-47; Subtitulado/Original nunca se convierten en inglés o japonés por suposición. El panel separa pistas reales de alternativas declaradas por el proveedor; no promete doblajes inexistentes. Se conservaron las precauciones previas contra etiquetas incorrectas de anime. La normalización se aplica también a la priorización por idioma.
- UX móvil/TV: acceso directo Audio de 48 dp, audio/subtítulos antes de los servidores, listado de servidores plegable, avisos de cambio/recuperación. Corregido el fondo del diálogo que absorbía el foco de D-pad; ahora entra en la pista seleccionada. Mientras cambia audio/fuente se suspende la cuenta del siguiente episodio, las recomendaciones al terminar y el guardado de progreso/completado, y se evitan cambios de configuración simultáneos.
- Validación: `testDebugUnitTest :data:iptv:parser:test :app-mobile:assembleDebug :app-tv:assembleDebug` en `.tools/audio-switch/NewApp`; 174 pruebas, 38 suites, cero errores/fallos. 342 archivos de código/configuración coinciden con la copia compilada. El manifiesto compara con visual-polish e incluye cambios previos de Home/hero del workspace compartido, que se conservaron.
- Integración real: 10 comprobaciones con Media3 en Pixel_7 API 36 usando video VP9, dos audios PCM etiquetados inglés/español y subtítulos, generados expresamente para pruebas, sin contenido de terceros. Comprobados minuto 5, minuto 0 pausado, 1.5x, subtítulos independientes, cambio de servidor, recuperación HTTP 503/duración distinta/idioma contradictorio/fuente sin respuesta y cancelación al detener. Evidencia `.tools/audio-switch/integration-final.json`. El selector táctil y D-pad pasó; capturas `NewApp/docs/assets/audio-switch/` y XML en `.tools/audio-switch/`. No se probó un TV físico ni se garantizan idiomas de proveedores que no los ofrecen.
- Artefactos preparados y NO instalados en el móvil:
  - `.tools/audio-switch/dist/app-mobile-debug.apk`: 25.960.673 bytes, SHA256 `88EF10067B05A173051BF15DF1168D099952CBB6CB4FDA81C4DA14949BB52B7D`.
  - `.tools/audio-switch/dist/app-tv-debug.apk`: 26.389.351 bytes, SHA256 `5E0A250EA00E976F5533025379A42C7E9B547DAABF99358DD8AFB3F070153DE9`.
  - Ambos bajo 50 MB, sin dependencias nuevas. Manifiesto y hashes en ese directorio; estos reemplazan visual-polish para un próximo envío autorizado.
- Limpieza: restaurados tamaño/densidad/fuente del emulador y cerrado. Servidor sintético local 5563 (Python PID 24408) cerrado tras verificar su comando. API del usuario 5555/PID 14364 permanece activa, sin reiniciar ni modificar. No se alteró el backend en esta entrega.

### Ajustes funcionales, calidad real y experiencia móvil/TV — 13 de diciembre de 2026

- Solicitud aprobada: configuración funcional y comprensible, calidades reales, ajustes de sesión/título/generales y mejoras de biblioteca, perfiles y reproducción. No se instaló nada en el móvil físico ni se modificó/reinició haven-api.
- Calidad: solo se muestran resoluciones compatibles detectadas en el stream, separando resolución actual, máxima detectada y límite general. Máxima disponible prioriza la mejor calidad compatible. 4K depende de la fuente y el dispositivo; no se garantiza en todos los contenidos.
- Cambiar resolución conserva minuto, pausa, velocidad, audio y subtítulos, confirma el fotograma/resolución real y recupera la configuración anterior ante fallo. Corregida la selección antes de prepare() en pausa; se conserva también la altura exacta elegida cuando una fuente progresiva cambia sus identificadores de TrackGroup al recargarse. Se comprueba que el tiempo no vuelva a cero.
- Ajustes: sesión temporal, guardar para el título, guardar como general y volver a los generales. El guardado general de audio afecta solo al tipo actual (película/serie/anime). Una selección fallida no se ofrece para guardar. Restaurar reproducción conserva biblioteca, perfiles, PIN y fuentes. Audio/subtítulos se confirman desde Media3, sin asumir Latino; vista previa de tamaño/fondo de subtítulos y explicación de los incrustados en la imagen.
- UI: panel inferior desplazable en móvil, panel lateral y foco en la pista/resolución seleccionada en TV. Se conservaron identidad, tokens y Atkinson, sin efectos pesados ni nuevas dependencias de producción.
- Mi lista: filtros películas/series/anime/canales, selector explícito de colecciones, portadas mayores y acciones organizadas. Explorar se oculta si está desactivado. Se puede marcar/desmarcar la temporada seleccionada completa; se conserva quitar de Continuar viendo.
- Perfiles locales: hasta cinco, crear/renombrar/elegir. Principal conserva sus datos anteriores. Favoritos, historial y episodios vistos se aíslan por perfil sin cambiar el esquema Room. Los guardados tardíos conservan el perfil de origen y un reproductor anterior no puede detener/sobrescribir una nueva sesión. Cambiar de perfil descarta la navegación guardada y vuelve a Inicio.
- Temporizador de 5/15/30/45/60/90 minutos: pausa y guarda progreso, bloqueando siguiente episodio/recomendaciones mientras está vencido. Diagnóstico copiable desde Detalles/error con estado, resolución y segundo, sin URLs, cabeceras, tokens ni excepciones crudas.
- Verificación: 191 pruebas Android, 44 suites, cero fallos/errores; ambos debug compilados. Log `.tools/experience-upgrade/final-quality-regression.log`. Los 355 archivos de código/configuración coinciden con el snapshot compilado; manifiesto y hashes en `.tools/experience-upgrade/dist/`.
- Integración: Pixel_7 API 36 desechable con video original de pruebas (90p/180p), dos audios y subtítulos. Cuatro comprobaciones pasaron dos veces con el APK final: resolución menor conservando minuto 5/pausa/1.25x/subtítulos, regreso a máxima, temporizador y aislamiento con Room real. No se probó disponibilidad 4K de proveedores ni TV físico.
- UI comprobada: creación/cambio de perfil, subtítulos grandes persistentes tras reiniciar, filtro Películas, calidad móvil y selección Español/90p con D-pad conservando foco. Capturas en `NewApp/docs/assets/experience-upgrade/`; XML, `native-checks.json`, `ui-verification.json` y recorridos D-pad en `.tools/experience-upgrade/`. Se corrigió el controlador de pruebas para rechazar volcados antiguos de uiautomator. Un intento se canceló al recrearse la actividad por orientación; se restauró y repitió satisfactoriamente. El fixture está solo en src/debug y exige android.permission.DUMP.
- APK preparados y NO instalados en el móvil; sustituyen audio-switch para el próximo envío autorizado:
  - `.tools/experience-upgrade/dist/app-mobile-debug.apk`: 26.262.321 bytes; SHA256 `AC9AC8F77FE5D551404CCF9A60453CF8D9C8D718FEDD83CF3625B62F803BDDB7`.
  - `.tools/experience-upgrade/dist/app-tv-debug.apk`: 26.674.595 bytes; SHA256 `4ABF15AF0AAD5E871D5AA2FE8EFB4452BD814164B0531F3712EFE42D20EEE067`.
- Ambos bajo 50 MB. Última instalación física: visual-polish del 6 de diciembre. Restaurados tamaño/densidad/fuente del emulador y cerrados emulador, ADB aislado 5041 y servidor sintético 5563/Python 5700. Cierre confirmado; ADB general y API del usuario conservados.

### Pausa de ajustes publicos - 16 de diciembre de 2026

Usuario pide dejar pendiente y retomarlo en un rato. Implementacion compilada: 244 pruebas en 54 suites sin fallos, 6 instrumentadas y 6 comprobaciones reales ExoPlayer/Room/SharedPreferences aprobadas. Falta terminar QA visual y generar dist/hashes finales. Estado detallado y bloqueo del controlador UI en `.tools/settings-v2/PAUSED.md`. No continuar ni instalar en movil hasta nueva instruccion. No se modifico la API ni la configuracion de adultos. Herramientas temporales cerradas al pausar.

### Bento y cristal estatico - 16 de diciembre de 2026

Inicio modular en movil y TV, navegacion flotante y paneles de cristal mediante tintes, degradados y bordes. Sin blur en tiempo real, zoom de foco ni fundidos de imagen. Atkinson y paleta HAVEN conservados.

Ajustes con seis accesos por tema, formularios conectados al repositorio, control de texto y subtitulos. Los ajustes publicos pendientes se completaron; la configuracion de adultos/PIN conserva su implementacion.

API: presupuesto de respuesta HTTP, cancelacion por desconexion, respuestas JSON consistentes, trabajo compartido con vencimiento y correccion de cache. Los avances exigen identidad completa; una coincidencia ambigua no se reproduce.

## Validacion

- Android: 247 pruebas en 55 suites; API: 82 pruebas, cero fallos.
- 6 comprobaciones con ExoPlayer, Room y SharedPreferences reales en emulador API 36 con video original de pruebas.
- Revision tactil y D-pad, texto al 130%, idioma prioritario, estilo de subtitulos persistente y calidad seleccionada real.
- Ambos APK debug compilados; codigo/configuracion fuente cotejados con el snapshot. Sin dependencias nuevas de produccion.
- Sin instalar en movil fisico ni iniciar/reiniciar la API de produccion. La prueba de proveedores reales y rendimiento en TV fisico sigue pendiente.

## Artefactos

- mobile: 26,399,022 bytes; SHA256 `CE48A3CD3F89008B425919646F76193C755FD5CA68DD689E66D6D4DD5BB85075`.
- tv: 26,774,861 bytes; SHA256 `CB73F24DD3FD1D3290F769325BA654D7EE917FE64E222410F61F5913252977D2`.

Ubicacion: `.tools/bento-glass/dist/`. Capturas: `NewApp/docs/assets/bento-glass/`.

La mejor resolucion depende de las pistas compatibles ofrecidas por la fuente/dispositivo. No se comprobo disponibilidad 4K externa. La sincronizacion no puede cambiar subtitulos incrustados en la imagen; formatos especiales y anuncios multiperiodo requieren validacion adicional.

Para la siguiente prueba, el usuario debe encender haven-api manualmente. Enviar este debug al movil solo tras su aviso.

### Debug bento instalado en movil - 16 de diciembre de 2026

A peticion del usuario, instalado `.tools/bento-glass/dist/app-mobile-debug.apk` en JDY_LX3P / AM7XCP4A21410347 con `adb install -r`: Success, conservando datos. SHA256 instalado verificado `CE48A3CD3F89008B425919646F76193C755FD5CA68DD689E66D6D4DD5BB85075`. MainActivity abierta y en primer plano. Reverse USB tcp:5555 tcp:5555 activo; `/health` responde y la app confirma URL efectiva http://127.0.0.1:5555 alcanzable. API no reiniciada. Evidencia `.tools/bento-glass/phone-installation.json` y `phone-installed.png`. Sustituye visual-polish como ultima instalacion fisica.

### Liquid Glass estático, Bento refinado y Cloudflare Tunnel HTTPS — 16 de diciembre de 2026

- **Sistema Liquid Glass estático (`core/designsystem`, `core/ui`)**:
  - Nuevo lienzo atmosférico estático `Modifier.havenBackdrop()` (obsidiana `#080C14` con halos radiales suaves estáticos en `#0A4D68` / `#152A4E` / `#083A52` cacheados en `drawWithCache`, cero blur y cero animaciones).
  - Cuatro niveles semánticos en `HavenGlassStyle` (`Chrome`, `Panel`, `Control`, `Overlay`) con cuerpo translúcido en capas, reflejo especular superior, catchlight diagonal, rebote interno cian y borde biselado direccional dibujado tras el contenido; foco D-pad instantáneo de 2 dp en `#00E5FF`.
  - Nuevo `HavenGlassIconButton` y eliminación de bordes redundantes («cajas dentro de cajas») en barra superior móvil, dock inferior flotante, drawer, riel lateral de TV, cápsula de búsqueda, diálogos de selección (`HavenChoiceRow`) y modal/OSD del reproductor.
- **Bento móvil y TV**:
  - Inicio (`HomeBento.kt`): Hero con bisel de cristal y cápsula de metadatos; módulos bento separados de capítulos nuevos de series y anime con imagen translúcida, insignia cian de episodio (`T2 · Ep. 5` / `T1 · Ep. 21`) y ajuste de altura en TV para evitar recortes del contador.
  - Ajustes (`SettingsContent.kt`, `PublicSettingsSections.kt`): cabecera editorial abierta (sin caja), portada bento de 6 módulos con iconos y filas de igual altura (`IntrinsicSize.Max`), y configuración directa de la URL HTTPS pública en «Conexión». Configuración de adultos y PIN intacta.
  - Vista previa (`ContentPreviewScreen.kt`, `HavenTrailerPreview.kt`), Mi lista (`FavoritesContent.kt`), Búsqueda (`SearchContent.kt`) y Reproductor (`PlayerContent.kt`) alineados al mismo cristal líquido estático.
- **Conexión HTTPS por internet (Cloudflare Tunnel -> puerto 5555)**:
  - Scripts `haven-api/scripts/start-cloudflare-tunnel.ps1` y `start-tunnel.cmd` (aprovecha túnel con nombre si existe configuración/token o levanta Quick Tunnel contra `http://127.0.0.1:5555` y actualiza `NewApp/.env`).
  - Nueva política `ApiUrlPolicy` (`core/model`) + `SettingsRepositoryImpl` + `ProviderBootstrap`: cualquier dirección local guardada anteriormente (`127.0.0.1`, `localhost`, `10.0.2.2`, `192.168.*`, `10.*`) deja de tener prioridad sobre una URL HTTPS pública; se eliminaron los fallbacks hardcodeados a `192.168.1.239:5555` y `127.0.0.1:5555`; en `release` la URL default permanece vacía y en `debug` solo inyecta `PELIAPI_URL` si existe en `.env`.
  - Túnel activo de prueba: `https://cuisine-accountability-christopher-listed.trycloudflare.com` → `http://127.0.0.1:5555`.
- **Verificación y artefactos (NO instalados todavía en el móvil físico)**:
  - **251 pruebas unitarias en 56 suites, 0 fallos** (incluye `ApiUrlPolicyPersistenceTest`).
  - Capturas reales revisadas en emulador `Pixel_7` (móvil vertical 1.0×/1.3×, Ajustes bento, Vista previa, Reproductor horizontal, TV 960×540dp + foco D-pad) en `NewApp/docs/assets/liquid-glass/`. Emulador desechable y ADB aislado 5041 cerrados al terminar.
  - APK móvil debug: `.tools/liquid-glass/dist/app-mobile-debug.apk` (**25.22 MB**, SHA256 `5C18927A72D830EA3B42F69432DB7A6561B9C69D07DED19744C460A823B7CE55`).
  - APK TV debug: `.tools/liquid-glass/dist/app-tv-debug.apk` (**25.57 MB**, SHA256 `2C4DC48F2766A68A4CBDB5C1544AC63328F792ADF952D835B61B4B151F4280BA`).
  - Pendiente: encender `haven-api` manualmente (puerto 5555), autorizar instalación con `-r` conservando datos y comprobar la conexión HTTPS por internet desde el móvil con el cable USB desconectado.

### Instalación en móvil físico y verificación HTTPS por internet — 16 de diciembre de 2026

- El usuario encendió manualmente `haven-api` en el puerto `5555` (`/health` HTTP 200 local y HTTP 200 por internet vía `https://cuisine-accountability-christopher-listed.trycloudflare.com/health`).
- Se limpiaron todas las reglas `adb reverse` (`adb reverse --remove-all`, confirmado vacío) y se instaló `.tools/liquid-glass/dist/app-mobile-debug.apk` (SHA256 `5C18927A72D830EA3B42F69432DB7A6561B9C69D07DED19744C460A823B7CE55`) en `JDY_LX3P` (`AM7XCP4A21410347`) con `adb install --no-streaming -r` conservando todos los datos.
- Logs reales en el dispositivo (`HavenProviderBootstrap`) confirmaron acceso directo por internet sin puente USB ni IP local:
  `URL efectiva de Haven API: https://cuisine-accountability-christopher-listed.trycloudflare.com` (alcanzable).
- Captura en vivo del teléfono guardada en `.tools/liquid-glass/phone-installed.png`: catálogo real cargado (Hero `Magic Knight Rayearth (2026)` y `Nuevos capítulos de anime` con `32 capítulos disponibles`). Queda al usuario desconectar el cable USB y comprobar navegación/reproducción con total independencia del cable.

### Películas/Series en haven-api, fiabilidad de TV en vivo y pulido Liquid Glass v2 — 16 de diciembre de 2026

- **Corrección de películas, series y capítulos nuevos en `haven-api`**:
  - **Causa raíz**: `www.pelisplushd.la` comenzó a responder HTTP 403 (`Just a moment...`) y `/catalog` + `/recent` solo tenían respaldo para `anime` (JKAnime), dejando vacíos los catálogos de películas y series; además `seriesflixhd.ws` redirige ahora a `seriesflixhd.homes`, que no estaba en `ownHosts` de `seriesflix.service.js`, dejando en `0` los capítulos nuevos de series.
  - **Solución**:
    - `haven-api/src/services/poseidon.service.js`: nuevos `getCatalog`, `getRecentReleases`, `getLatestEpisodes`, `parseCatalogFromNextData`, `parseLatestEpisodesFromNextData` y `extractTmdbId` (corrige slugs con números en el título como _Dune 3_ o _9-1-1_ para no corromper el TMDbId).
    - `haven-api/src/services/seriesflix.service.js`: dominio actualizado a `https://seriesflixhd.homes` e incluido en `ownHosts`.
    - `haven-api/src/services/pelisplus.service.js`: `getGenres()` protegido con `try/catch` para devolver la lista estática en español cuando PelisPlus responde 403.
    - `haven-api/src/routes/content.routes.js`: respaldo automático a `poseidonService` en `/catalog`, `/recent` (películas, series y mixto) y `/latest-episodes` (cuando `seriesflix` falla o viene vacío).
  - **Validación en vivo aislada (sin tocar el proceso del puerto 5555)**: `/catalog?type=movie` → **24 películas** (`info` con 6 servidores), `/catalog?type=series` → **24 series** (`info` con temporadas), `/recent?type=movie` → **24 estrenos**, `/recent?type=series` → **24 series recientes**, `/latest-episodes` → **44 capítulos** (**12 series + 32 anime**).
- **Fiabilidad de TV en vivo (canales caídos como ESPN)**:
  - **Causa raíz**: `ProviderBootstrap.kt` tenía fuentes públicas duplicadas (`iptv-org:mx`, `spa`, `sports`), priorizaba enlaces `ESPN` de listas públicas que apuntan a relés HTTP domésticos por IP cruda (`http://190.83.x.x:8090/...`), su sonda HLS no descartaba DRM (`SAMPLE-AES`), playlists terminadas (`#EXT-X-ENDLIST`), llaves AES-128 con HTTP 403 ni cuerpos HTML/texto, y tampoco limpiaba de Room los canales muertos cuando una fuente dejaba de devolver señales válidas.
  - **Solución**:
    - Backend (`stream-probe.js`, `iptv-discovery.js`, `tv.service.js`): sonda en modo `live: true` rechaza `#EXT-X-ENDLIST` y verifica que la URI de llave `AES-128` responda HTTP 200 con >=16 bytes binarios; `iptv-discovery.js` filtra `[Geo-blocked]`/`[Not 24/7]` y prioriza CDN HTTPS con dominio sobre relés IP crudos. Validación en vivo: `18/18` canales devueltos por `/api/v1/tv/channels` son HTTPS verificados con `0` relés HTTP por IP cruda.
    - Android (`LiveStreamHealthPolicy.kt`, `ProviderBootstrap.kt`, `IptvRepositoryImpl.kt`, `LiveTvViewModel.kt`): eliminadas fuentes duplicadas, descartados relés HTTP por IP cruda y `[Geo-blocked]` de listas públicas, sonda HLS endurecida (verifica DRM, `#EXT-X-ENDLIST`, llave `AES-128`, segmento reciente y bytes binarios TS/fMP4), purga automática de señales caídas en Room, desduplicación priorizando estabilidad HTTPS y `StreamFormat.UNKNOWN` para auto-detección Media3 en streams sin extensión explícita.
- **Pulido UI/UX Liquid Glass v2 (móvil y TV, sin blur ni animaciones decorativas, adultos/PIN intactos)**:
  - `HomeBento.kt` / `HomeContent.kt`: tarjetas Bento móviles de 2 columnas con altura igualada por medición de texto (sin `IntrinsicSize` sobre imágenes), gradiente inferior del Hero reforzado para mayor contraste sobre portadas coloridas y `HomeErrorBanner` en panel de cristal.
  - `LiveTvComponents.kt`: `SportsAgendaHeader`, `ChannelRow`, `ChannelLogoBadge` y overlays de conexión/error en cristal estático (`HavenGlassStyle.Panel` / `Overlay`).
  - `SearchContent.kt`: barra disparadora `Género | Año | Filtros` en cápsula de cristal (`HavenGlassStyle.Control`) y `SearchPill` unificado con cristal estático y objetivo accesible (`44 dp`).
  - `DetailScreen.kt` (móvil y TV), `HavenSeasonSelector.kt`, `HistoryContent.kt` y `PostPlaybackPanel.kt`: botón flotante de regreso en móvil ampliado a `48 dp` con cristal `Chrome`, aviso de reanudación interactivo en cristal, menús/diálogos (`ClearHistoryDialog`, `TvFilmographyDialog`, `HavenSeasonSelector`) y fondo post-reproducción (`havenBackdrop()`) alineados al mismo sistema visual.
- **Verificación y artefactos (NO instalados todavía en el móvil físico)**:
  - **haven-api**: **89/89 pruebas Node aprobadas, 0 fallos** (`node --test test/*.test.js`).
  - **Android**: **254 pruebas unitarias en 57 suites aprobadas, 0 fallos** (`LiveStreamHealthPolicyTest` añadido).
  - **Capturas reales revisadas** en emulador desechable `Pixel_7` (`NewApp/docs/assets/liquid-glass/pass2-home-mobile.png`, `pass2-home-mobile-130.png`, `pass2-search-mobile.png`). Emulador y ADB aislado `5041` cerrados al terminar; túnel Cloudflare (`task-6617`: `https://cuisine-accountability-christopher-listed.trycloudflare.com`) sigue activo.
  - **APK móvil debug**: `.tools/liquid-glass-v2/dist/app-mobile-debug.apk` (**25.22 MB**, `26,444,755` bytes, SHA256 `89B282E7658FD447C46C0D47D14F5B534DC34552267C492A5BDA5BA96F99DDBC`).
  - **APK TV debug**: `.tools/liquid-glass-v2/dist/app-tv-debug.apk` (**25.57 MB**, `26,807,837` bytes, SHA256 `0D391A0968BBA79964B5396B7C180FBA245C6EE0C63D321754073112E55FE797`).
  - **Pendiente al regresar el usuario**: (1) reiniciar `haven-api` (puerto `5555`) para cargar los cambios de películas, series y TV en vivo; (2) dar luz verde para instalar `.tools/liquid-glass-v2/dist/app-mobile-debug.apk` con `-r` conservando datos.

### Instalación de liquid-glass-v2 en móvil físico (`A024`) — 16 de diciembre de 2026

- El usuario reinició `haven-api` (puerto `5555`) y autorizó la instalación.
- Comprobación en vivo por internet a través del túnel público `https://cuisine-accountability-christopher-listed.trycloudflare.com`: `/health` 200, `/catalog?type=movie` 24 películas (`poseidon`), `/catalog?type=series` 24 series (`poseidon`) y `/latest-episodes` 44 capítulos (12 series + 32 anime).
- Se eliminaron todas las reglas `adb reverse` (`adb reverse --list` vacío) y se instaló `.tools/liquid-glass-v2/dist/app-mobile-debug.apk` en `A024` (`0002015CK000787`) con `adb install --no-streaming -r` (`Success`, conservando todos los datos y estado de sesión).
- SHA-256 verificado en el dispositivo: `89b282e7658fd447c46c0d47d14f5b534dc34552267c492a5bda5ba96f99ddbc`.
- Logs reales de `HavenProviderBootstrap` confirmaron conexión directa por internet sin puente USB: `URL efectiva de Haven API: https://cuisine-accountability-christopher-listed.trycloudflare.com` (`alcanzable`). Evidencia en `.tools/liquid-glass-v2/phone-installed.png`. Sustituye la instalación previa en `JDY_LX3P`.

### Correcciones tras pruebas reales (JSON, timeouts, botón Reintentar, buscador predictivo y canales deportivos/ESPN) — 16 de diciembre de 2026

- **Errores de JSON en algunos contenidos (corregido en API + Android)**:
  - Causa: `poseidon.service.js` devolvía `genres` como arreglo de strings (`["Acción", ...]`), `overview` en vez de `synopsis` y `runtime` en vez de `durationMinutes`, haciendo fallar a `InfoDto` (`genres: List<GenreDto>`) con `SerializationException`.
  - Solución: `poseidon.service.js` devuelve ahora `genres` como `[{ name, slug }]`, `synopsis` + `overview`, `durationMinutes` + `runtime` y conserva el slug canónico completo (`pelicula/<id>/<slug>` / `serie/<id>/<slug>`). Además `PeliapiDto.kt` incorpora `FlexibleGenreSerializer`, `FlexibleStringListSerializer` y `FlexibleYearSerializer` en `RelatedTitleDto` para tolerar strings u objetos en cualquier proveedor; corregido el mojibake del mensaje de error.
- **«El servidor tardó demasiado» (optimizado)**:
  - `PeliapiProvider.kt` cachea respuestas de `info` (TTL 5 min) para no repetir consultas de identidad al pulsar Reproducir; `poseidon.service.js` evita búsquedas extra por ID numérico; `content.routes.js` ajusta el presupuesto de `/preflight` a `24 s` y `/search` a `2.8 s` por proveedor; `PlayerViewModel` amplía `SOURCE_RESOLVE_TIMEOUT_MS` a `42 s` (alineado al timeout de 45 s de OkHttp).
- **Solapamiento «Reintentar» vs «Copiar diagnóstico» en móvil vertical (`PlayerContent.kt`)**:
  - Eliminado el botón flotante `Alignment.BottomCenter` que tapaba «Reintentar» dentro del cuadro 16:9 en vertical. Ahora ambos botones viven juntos en un panel de error Liquid Glass centrado con `FlowRow` (sin solaparse en vertical, horizontal, 130 % ni TV).
- **Buscador predictivo por cada letra (`SearchViewModel.kt`, `SearchContent.kt`, `SearchScreen.kt` móvil y TV)**:
  - `debounce` reducido a `250 ms`, `predictiveSuggestions` instantáneas por cada letra escrita (tira de píldoras Liquid Glass bajo la barra de búsqueda) y estado `isUpdating = true` que conserva coincidencias visibles en vez de borrar la pantalla con un spinner en cada letra.
- **Canales deportivos y ESPN verificados (`tv.service.js`, `.env`, `LiveStreamHealthPolicy.kt`, `ProviderBootstrap.kt`)**:
  - Causa de la desaparición de ESPN: la regla previa bloqueaba relés HTTP por IP antes de probarlos y el corte de 100 canales alfabéticos en `iptv-org:sports` dejaba fuera la letra `E`.
  - Solución: se mantiene la sonda binaria estricta (descarta señales caídas, DRM, `#EXT-X-ENDLIST`, llaves 403 y HTML) y la prioridad HTTPS sobre relés IP, pero se prueban canales deportivos prioritarios (ESPN, beIN, TUDN, Fox Sports, Claro, Red Bull, CBS Sports) para mostrar solo los que sí entregan video real. Además se agregaron canales deportivos HTTPS verificados en vivo a `tv.service.js` (`beIN SPORTS XTRA en Español`, `beIN SPORTS XTRA`, `ESPN8: The Ocho`, `CBS Sports HQ`, `Bellator MMA`, `Canal Showsport`) y `sports.m3u` a `IPTV_PLAYLIST_URLS`. Validación en vivo: `/api/v1/tv/channels` devuelve `24` canales verificados (6 deportivos HTTPS).
- **Verificación y artefactos (NO instalados todavía; esperando reinicio de `haven-api` y luz verde del usuario)**:
  - **haven-api**: **89/89 pruebas Node aprobadas, 0 fallos**.
  - **Android**: **256 pruebas unitarias en 58 suites aprobadas, 0 fallos** (`PeliapiDtoSerializationTest` y test predictivo en `SearchViewModelTest`).
  - **APK móvil debug**: `.tools/liquid-glass-v3/dist/app-mobile-debug.apk` (**25.41 MB**, `26,647,255` bytes, SHA256 `D52DB019E62DD1C3649AB324DE4504115C46DAB271B7ADA8C6747C0DE0E7A059`).
  - **APK TV debug**: `.tools/liquid-glass-v3/dist/app-tv-debug.apk` (**25.67 MB**, `26,918,952` bytes, SHA256 `5772AFE1FF098575775CBE07793C16CA9E0DB01C44ED8CB7C73D38BD27D993FF`).
  - **Pausa solicitada por el usuario (16 de diciembre de 2026):** no instalar ni modificar nada más hasta que indique retomar. Al volver: reiniciar `haven-api` (puerto `5555`) y, si autoriza, instalar `.tools/liquid-glass-v3/dist/app-mobile-debug.apk` con `-r` conservando datos (y actualizar el túnel Cloudflare si cambió la URL).

### Actualizaciones internas desde GitHub Releases — 17 de diciembre de 2026

- **Arquitectura de autoactualización nativa (móvil + Android TV, sin dependencias pesadas ni tokens en el APK)**:
  - **Modelo y política (`core/model/AppUpdateModels.kt`)**: comparación SemVer (soporta prefijo `v`, pre-releases y evita downgrades), selección estricta por variante (`mobile` nunca descarga un APK `tv` ni viceversa, priorizando coincidencia `debug`/`release`), lista blanca HTTPS oficial de GitHub (`github.com` / `*.githubusercontent.com`) y parseo de `SHA256SUMS.txt` o hash `sha256:` embebido en las notas.
  - **Repositorio (`core/domain/AppUpdateRepository.kt`, `core/data/GitHubAppUpdateRepository.kt`, `DataModule.kt`)**: consulta `GET https://api.github.com/repos/SCARLXRD-1/AKASHI-VERSE/releases/latest` (404 sin releases publicados se maneja limpiamente como `UpToDate`, 403 rate-limit con aviso claro), cooldown de 6 h para comprobaciones silenciosas al iniciar, descarga por streaming en bloques de 16 KB a `cacheDir/updates/` con renombrado atómico `.part`, techo de 100 MB, verificación de firma ZIP/APK (`PK\x03\x04`) y verificación criptográfica SHA-256 (borra el archivo si hay discrepancia).
  - **Instalador nativo y UI (`core/ui/update/ApkInstallLauncher.kt`, `HavenUpdateBanner.kt`, `feature/settings/.../AppUpdatesSection.kt`)**:
    - Permiso `REQUEST_INSTALL_PACKAGES` y `FileProvider` (`${applicationId}.fileprovider` con `haven_update_paths.xml`) configurados en `app-mobile` y `app-tv`. Si falta el permiso «Instalar aplicaciones desconocidas», abre directamente la pantalla del sistema para concederlo.
    - Nueva sección **«Actualizaciones»** en Ajustes (móvil y TV, estilo Liquid Glass estático y foco D-pad `#00E5FF`): muestra versión instalada y repositorio, busca manualmente, muestra notas de la versión, barra de progreso, estado de verificación SHA-256, `Instalar ahora` y `Eliminar descarga`.
    - Comprobación silenciosa al arrancar (`ShellViewModel` / `HavenMobileApp` / `HavenTvApp`) con banner discreto descartable (`Actualizar` / `Más tarde`) que no interrumpe el reproductor ni Ajustes. Adultos/PIN intactos.
- **Versionado dinámico, firma release y automatización GitHub Actions**:
  - `app-mobile/build.gradle.kts` y `app-tv/build.gradle.kts`: `buildConfig = true`, `GITHUB_UPDATES_REPO` (default `SCARLXRD-1/AKASHI-VERSE`), `-PhavenVersionName` / `-PhavenVersionCode` y soporte opcional de firma `release` mediante variables de entorno (`HAVEN_KEYSTORE_PATH`, `HAVEN_KEYSTORE_PASSWORD`, `HAVEN_KEY_ALIAS`, `HAVEN_KEY_PASSWORD`).
  - Workflow `.github/workflows/haven-release.yml` (disparo por tag `v*` o manual `workflow_dispatch`): ejecuta pruebas, compila móvil y TV (firmado `release` si existen los 4 Secrets en GitHub o `debug` en caso contrario), valida el límite `< 50 MB`, genera `SHA256SUMS.txt` y publica el GitHub Release con `haven-mobile-v<ver>-<kind>.apk`, `haven-tv-v<ver>-<kind>.apk` y `SHA256SUMS.txt`.
  - Guía completa en `NewApp/docs/ACTUALIZACIONES_GITHUB.md`.
- **Verificación y artefactos (NO instalados en el móvil físico)**:
  - **Pruebas unitarias**: **259 pruebas Android en 59 suites + 3 pruebas JVM en `:core:model` = 262 pruebas aprobadas, 0 fallos** (incluye `AppVersionComparatorTest` y `GitHubAppUpdateRepositoryTest`).
  - **APK móvil debug**: `.tools/github-updater/dist/app-mobile-debug.apk` (**26.75 MB**, `28,047,586` bytes, SHA256 `2AC02EE5D811F50E4C39127D9295D948576D084598C46B3D28E389C9D8570862`).
  - **APK TV debug**: `.tools/github-updater/dist/app-tv-debug.apk` (**26.86 MB**, `28,168,580` bytes, SHA256 `D50129257C9BEB54995D58839A34F744FAE1B642846F563D590C7EBF4DE21228`).
  - Ambos `< 50 MB`. Recordatorios al publicar: (1) el repositorio/releases en GitHub debe ser público para consultar sin token incrustado; (2) para actualizaciones `release` sin perder datos locales, configurar el keystore persistente en los 4 Secrets de GitHub indicados en `NewApp/docs/ACTUALIZACIONES_GITHUB.md`.

### Sitio web estático oficial de HAVEN (`docs/`) y eliminación de la versión React de AkashiVerse — 17 de diciembre de 2026

- **Eliminación de rastros de la versión React/Capacitor (`AkashiVerse`)**:
  - Eliminados `app/` (antigua PWA React 19 + Vite + Capacitor 8 con problemas de iframes fuera del reproductor nativo), la carpeta vacía `AKASHI/` y el `package-lock.json` raíz vacío.
  - `README.md` actualizado para documentar exclusivamente **HAVEN** (`NewApp/`, `haven-api/`, `docs/` y workflows de GitHub), conservando `AkashiVerse` solo como nombre histórico del repositorio.
  - Intactos `NewApp/`, `haven-api/`, `.github/`, `AGENTS.md` y la configuración de adultos/PIN.
- **Sitio web estático oficial de HAVEN (`docs/`, listo para GitHub Pages)**:
  - Archivos creados: `docs/index.html`, `docs/styles.css`, `docs/app.js`, `docs/robots.txt`, `docs/sitemap.xml` y assets autocontenidos en `docs/assets/` (logotipo oficial `Forward Slice` SVG/PNG, fuentes autoalojadas **Atkinson Hyperlegible** 400/700 y 6 capturas reales de HAVEN móvil y Android TV).
  - Sistema visual fiel a `NewApp/DESIGN.md` (`impeccable`, `frontend-design`, `accessibility`, `seo`): lienzo obsidiana `#080C14` con halos estáticos suaves, superficies Liquid Glass estáticas sin blur costoso, acento cian `#06B6D4`/`#00E5FF`, foco `:focus-visible`, `prefers-reduced-motion`, skip link, contraste WCAG AA+, `SoftwareApplication` + `FAQPage` JSON-LD y Open Graph.
  - Galería interactiva accesible (`role="tablist"` con navegación por teclado) con 6 pantallas reales (Inicio móvil, Android TV, Buscador predictivo, Vista previa, Ajustes Bento y Reproductor Media3).
  - Centro de descargas conectado a `GET https://api.github.com/repos/SCARLXRD-1/AKASHI-VERSE/releases/latest` (resuelve automáticamente los APK móvil/TV y `SHA256SUMS.txt` al publicarse un release, con respaldo limpio a la página de Releases si aún no hay lanzamiento).
- **Verificación visual y DOM (Chrome headless a 1440×900 y 390×844)**:
  - `Atkinson Hyperlegible` (400 y 700) cargadas localmente, `0` imágenes rotas, `0` desbordamiento horizontal en escritorio y móvil, cambio de pestañas TV/Móvil y cajón móvil verificados.
  - Se detectó y corrigió en la revisión de capturas el solapamiento del pie de foto de TV con el teléfono en escritorio, el asomo superior tras la cabecera sticky y la distribución en 3 columnas compactas de las especificaciones en móvil.

### Integracion del analisis UI/UX premium - 17 de diciembre de 2026

- Inicio movil con hero compacto, Continuar viendo prioritario y accesos de capitulos nuevos separados; TV con cabecera contextual al foco, conservando cristal estatico, Atkinson y cian.
- Busqueda visual con catalogo real y recientes; recomendaciones diversas por obra y razones basadas en relaciones disponibles. Fichas con accion T/E y metadatos opcionales de episodios. Estados de preparacion/conexion/recuperacion del reproductor y cancelacion accesible.
- Ajustes por selector Apartado y un solo grupo visible; adultos/PIN intactos. TV en vivo con Todos/Favoritos/Recientes y guia XMLTV HTTPS opcional (Ahora/Despues solo con ID y horario reales).
- Sincronizacion opcional de Mi lista VOD publica, progreso y vistos por codigo de un uso (5 minutos), aislada por perfil. Credenciales cifradas en Android Keystore, tokens hash en API, revisiones y merge con eliminaciones. No sincroniza adultos/PIN, fuentes, canales ni enlaces de video. Persistencia: haven-api/.cache/library-sync.json; ruta nueva /api/v1/library-sync requiere reiniciar manualmente la API para cargarla.
- Verificacion: 278 pruebas Android/Kotlin/JVM en 65 suites, 97 Node, cuatro comprobaciones nativas en emulador (XMLTV/DTD, Room+HTTP entre dos bibliotecas, progreso/eliminaciones, perfil y desvinculacion). Ambos debug compilan. Correspondencia exacta de 413 archivos con la copia compilada; .env y URL publica conservadas.
- APK FINAL movil: .tools/premium-ux/dist/app-mobile-debug.apk, 26,769,753 bytes; SHA256 541b21f0b77e05622e677cdb3465fe0744e7ca38e94416a6fc1043261b244be0.
- APK FINAL TV: .tools/premium-ux/dist/app-tv-debug.apk, 27,082,488 bytes; SHA256 3dbe8f85a025a65a6df7d86150f286f6f074fa1840098e1648d072dc7769d884.
- No instalados en el movil fisico. No se inicio/reinicio/detuvo la API de produccion ni el tunel. Para la siguiente prueba, el usuario inicia/reinicia su API; instalar solo cuando lo solicite, por internet para API y conservando datos.
- Informe: NewApp/docs/premium-ux-integration-2026-12-17.md. Evidencia y manifiestos: .tools/premium-ux/. UIAutomator fallo durante algunas capturas del emulador; se conserva el diagnostico y se revisan capturas directas, sin contarlo como prueba aprobada. Rendimiento y fuentes/4K en telefono viejo y TV fisica requieren prueba real posterior.

- Revision visual final: nueve capturas aprobadas en NewApp/docs/assets/premium-ux/. Hero movil visible, contador sin recorte, texto al 130%, ajustes por apartados y TV con foco cian y cambio contextual al enfocar Continuar viendo. Evidencia de composables en emulador Android; prueba en TV fisica pendiente. Logs parciales posteriores no se consideran evidencia aprobada. Servidor QA 5564 y ADB 5041 cerrados.

### Despliegue 24/7 de `haven-api` en CachyOS vía SSH + OpenCode — 17 de diciembre de 2026

- **Conexión y ejecución remota (`akashid@192.168.1.223`, llave `id_lab`, agente `opencode v2.3.2` / `build · big-pickle`)**:
  - En `/home/akashid/haven-api`: se eliminó `node_modules` copiado desde Windows y se reinstaló limpio para Linux (`npm ci --omit=dev` con `PUPPETEER_SKIP_DOWNLOAD=true`); se actualizaron `src/server.js` (`HOST=127.0.0.1`), `src/utils/browser.js` (`PUPPETEER_EXECUTABLE_PATH=/usr/bin/brave`) y `.env` (`PORT=5555`, `HOST=127.0.0.1`, `NODE_ENV=production`, `DISABLE_RATE_LIMIT=false`, listas IPTV con `sports.m3u`).
  - Pruebas en CachyOS: `node --test test/*.test.js` → **97/97 aprobadas, 0 fallos**; `yt-dlp` (`2026.07.04`) detectado como resolvedor primario.
- **Scripts operativos creados en `/home/akashid/haven-ops/` y servicios `systemd --user` habilitados y activos**:
  - `haven-api.service` (`run-haven-api.sh`): API escuchando solo en `127.0.0.1:5555` (`Restart=always`, `KillMode=control-group`, ~90 MB RSS).
  - `haven-tunnel.service` (`run-haven-tunnel.sh`): Cloudflare Quick Tunnel gratuito sin abrir puertos en el router (`Restart=always`, `StartLimitIntervalSec=0`, guarda URL activa en `/home/akashid/haven-ops/current-tunnel-url.txt`).
  - `haven-keep-awake.service` (`keep-awake.sh`): inhibición activa vía D-Bus ScreenSaver (`cookie=2512`) + `systemd-inhibit --what=idle:sleep:handle-lid-switch --mode=block` para evitar que la pantalla y la laptop entren en reposo.
  - `haven-watchdog.timer` (cada 2 min, `watchdog.sh`) y `haven-cleanup.timer` (diario, `cleanup.sh`), más `status.sh`.
  - Pendiente opcional de un solo comando en la laptop física: `sudo bash /home/akashid/haven-ops/apply-system-hardening.sh` para activar `loginctl enable-linger akashid` (arranque tras `reboot` sin login), `logind` tapa cerrada, `wifi.powersave = 2`, apagado seguro UPower al 15 % de batería y límite de `journald` a 200 MB.
- **Verificación en vivo desde Windows por internet**:
  - URL HTTPS pública activa: `https://chrome-slideshow-allowed-processes.trycloudflare.com`
  - `/health` → HTTP 200 (`status: ok`, `rssMb: 89`); `/api/v1/content/catalog?type=movie` → **24 películas** (`poseidon`); `/api/v1/content/catalog?type=series` → **24 series** (`poseidon`).

### Instalación en móvil físico (`A024`) conectado por internet a CachyOS — 17 de diciembre de 2026

- Actualizado `NewApp/.env` a `PELIAPI_URL=https://chrome-slideshow-allowed-processes.trycloudflare.com` y `GITHUB_UPDATES_REPO=SCARLXRD-1/AKASHI-VERSE`.
- Compilado `:app-mobile:assembleDebug` (`BUILD SUCCESSFUL`), archivado en `.tools/cachyos-live/dist/app-mobile-debug.apk` (**26.75 MB**, `28,047,586` bytes, SHA256 `2654A660BCD72A667C0D0234C6A517FD8058D684D24BD4388DAD30CDC2A52165`).
- Incluye: actualizador interno desde GitHub Releases (Ajustes → Actualizaciones + banner de inicio), mensajes amigables de conexión con «Haven API», correcciones JSON/timeouts/buscador predictivo/botón Reintentar/deportes y Liquid Glass estático.
- Eliminadas todas las reglas `adb reverse` (`adb reverse --list` vacío) e instalado en `A024` (`0002015CK000787`) con `adb install --no-streaming -r` (`Success`, conservando todos los datos).
- Verificación real en el dispositivo (`MainActivity` `Status: ok`, `948 ms` cold start, `0` crashes): `HavenProviderBootstrap` confirmó `URL efectiva de Haven API: https://chrome-slideshow-allowed-processes.trycloudflare.com -> alcanzable` directo por internet contra la laptop CachyOS.

### Auto-descubrimiento automático de túnel Cloudflare vía GitHub Gist (\$0) — 17 de diciembre de 2026

- **Puntero público permanente en GitHub Gist (sin tokens en el APK)**:
  - Gist creado: `fd46e3847cbcc092735113c7ccff87aa` (`https://api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa`), archivo `haven-endpoint.json` con `{ "apiUrl", "updatedAt", "host" }`.
- **Publicador automático en CachyOS (`akashid@192.168.1.223`)**:
  - Creado `/home/akashid/haven-ops/publish-tunnel-gist.sh`, enlazado automáticamente en `run-haven-tunnel.sh` (cada vez que cambia el túnel `trycloudflare.com`) y con reintento automático en `watchdog.sh` cada 2 min.
  - Usa `gh` ya autenticado en CachyOS (y admite opcionalmente `/home/akashid/haven-ops/gist.env` `chmod 600` con `HAVEN_GIST_TOKEN` para reinicios sin sesión de keyring).
  - Verificado en vivo: publicó `https://roland-implemented-metropolitan-revenues.trycloudflare.com` y se confirmó lectura pública instantánea desde `api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa`.
- **Auto-recuperación en HAVEN (móvil y Android TV, `debug` y `release`)**:
  - Nuevo `HavenEndpointDiscovery.kt` (`core:data`): valida lista blanca HTTPS (`api.github.com` / `gist.githubusercontent.com` / `raw.githubusercontent.com`), rechaza URLs no-HTTPS o locales/privadas (`ApiUrlPolicy.isPublicHttpsUrl`) y extrae `apiUrl`.
  - `core/data/build.gradle.kts`: expone `BuildConfig.ENDPOINT_DISCOVERY_URL` (por defecto `https://api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa`, sobrescribible vía `HAVEN_DISCOVERY_URL` o `-PhavenDiscoveryUrl`).
  - `ProviderBootstrap.kt` + `PeliapiConfig.kt` + `CatalogRepositoryImpl.kt`: al iniciar (si la URL guardada no responde `/health`) o en plena sesión (al fallar catálogo/búsqueda/detalle/streams, con cooldown de 20 s), consulta automáticamente el Gist, valida `/health`, actualiza el proveedor y persiste la nueva URL sin pedir intervención al usuario.
- **Verificación y artefactos preparados (aún sin instalar en el móvil físico)**:
  - `:core:data:testDebugUnitTest` (incluye 5 nuevas pruebas en `HavenEndpointDiscoveryTest.kt`), `:app-mobile:assembleDebug` y `:app-tv:assembleDebug` → **`BUILD SUCCESSFUL`** (0 errores, 0 warnings en `HavenEndpointDiscovery.kt`).
  - `.tools/auto-discovery/dist/app-mobile-debug.apk`: **26.75 MB** (`28,047,586` bytes, SHA256 `E1CA585D569EB745CF7C0BE09101EF70CC239BB1B9C0CAE93146CE9353101965`).
  - `.tools/auto-discovery/dist/app-tv-debug.apk`: **26.86 MB** (`28,168,580` bytes, SHA256 `2A11351411A241A4A15B9AB8EF61FCCF2C2A025FD999EBF9270D2DC486EBFE48`).

### Corrección de SeriesFlix (`Fuente: 1 de 0`), audio en TV en vivo y aviso de siguiente episodio (60 s / 15 s) — 18 de diciembre de 2026

- **`haven-api` (workspace local + desplegado en vivo en CachyOS sin reiniciar el túnel)**:
  - `src/services/seriesflix.service.js` y `src/services/verified-content.js`: se limpian los envoltorios SEO en español (`Seriesflix | Ver ... Online`, `PelisPlus |`, `Gratis`, `HD`, `Latino`) del `<h1>` antes de verificar la identidad del episodio, corrigiendo el falso HTTP 404 que afectaba a todos los episodios de SeriesFlix.
  - `src/routes/content.routes.js`: en `/preflight`, cuando una serie (`type === "series"`, temporada 1) sigue con `0` servidores funcionales tras el respaldo general, intenta respaldo verificado de anime por título/episodio exacto sin sortear CAPTCHAs.
  - `src/utils/stream-probe.js`: en modo `live: true` valida también pistas de audio externas `#EXT-X-MEDIA:TYPE=AUDIO` (`URI="..."`) y exige alineación real de paquetes MPEG-TS de 188 bytes (`0x47` en byte `0` y byte `188`).
  - Pruebas en CachyOS (`node --test test/*.test.js`, incluyendo `test/seriesflix-and-audio-probe.test.js`): **100/100 aprobadas, 0 fallos**.
  - Reiniciado únicamente `haven-api.service` (`haven-tunnel.service` intacto en `https://roland-implemented-metropolitan-revenues.trycloudflare.com`). Comprobación real en vivo: `a-returners-magic-should-be-special` T1 E2 pasó de HTTP 404 a **HTTP 200** con `working: 1` (stream MP4 directo en ~2.0 s).
- **HAVEN Android (`NewApp`)**:
  - **Audio en TV en vivo y VOD (`HavenPlayerController.kt`, `PublicLivePlayback.kt`, `PlayerViewModel.kt`)**: configurados `AudioAttributes(USAGE_MEDIA, AUDIO_CONTENT_TYPE_MOVIE)` con `handleAudioFocus = true`, seguimiento de `muted` con desmutado explícito al abrir VOD/TV, `setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)`, `setExceedAudioConstraintsIfNecessary(true)` y auto-selección de pista de audio compatible en `onTracksChanged` cuando el stream (p. ej. HLS con pista separada como Pluto TV/RTVE/3Cat) llega sin ninguna pista marcada.
  - **Diagnóstico (`PlaybackDiagnostic.kt`)**: muestra `Fuente: 0 de 0` cuando `sources` está vacío (antes mostraba `Fuente: 1 de 0`).
  - **Siguiente episodio (`EpisodeContinuity.kt`, `PlaybackPreferences.kt`, `PlaybackOptions.kt`, `SettingsRepositoryImpl.kt`, `PublicPlaybackPreferencesCodec.kt`, `FakeSettingsRepository.kt`, `PlayerUiState.kt`, `PlayerViewModel.kt`, `PlayerContent.kt`, `PublicSettingsSections.kt`, `SettingsViewModel.kt`)**: umbral de aparición cambiado de 85 s a **60 segundos** antes del final; cuenta regresiva por defecto cambiada de 5 s a **15 segundos** y configurable en Ajustes (`5, 10, 15, 20, 30` segundos, rango válido `3..30` s).
- **Verificación y artefactos preparados (NO instalados en el móvil físico a petición del usuario)**:
  - `.\gradlew.bat testDebugUnitTest :core:model:test :data:iptv:parser:test :app-mobile:assembleDebug :app-tv:assembleDebug --no-daemon` → **`BUILD SUCCESSFUL`** (todas las suites unitarias en verde, incluyendo `EpisodeContinuityTest`, `PlaybackDiagnosticTest` y `PublicPlaybackPreferencesCodecTest`).
  - `.tools/playback-audio-fixes/dist/haven-mobile-debug.apk`: **26.75 MB**, SHA256 `703631D08711E79F893005419089E0373336B8D94DCAA156F5F354D12CB937E7`.
  - `.tools/playback-audio-fixes/dist/haven-tv-debug.apk`: **26.86 MB**, SHA256 `F84A669F60897201035C42EEC04D340B7AF8671F951E213688ADDF28BFA8FEBF`.

### Encuadre de póster, Conexión profesional, JAV Español y sección 4K UHD verificada — 18 de diciembre de 2026

- **Póster y héroe en Detalle e Inicio (`HavenTrailerPreview.kt`, `HomeBento.kt`)**:
  - Eliminado el recorte lateral `fillMaxWidth(0.42f)` que dejaba la mitad izquierda vacía en fichas sin backdrop panorámico (p. ej. anime).
  - En móvil sin backdrop: portada a ancho completo (`ContentScale.Crop`, `Alignment.TopCenter`, relación `1.12f` en detalle) con degradados superior e inferior limpios. En TV/pantalla ancha: fondo atmosférico estático atenuado (`alpha = 0.28f`, sin blur) + póster 2:3 enmarcado a la derecha.
- **Ajustes → Conexión y datos profesional (`PublicSettingsSections.kt`, `SettingsContent.kt`, `HomeContent.kt`)**:
  - Eliminada toda exposición amateur en la interfaz (sin URLs, sin Cloudflare Tunnel, sin tipo de red/HTTPS/Local, sin «cable» ni pestaña «Avanzado» visible).
  - Mantiene controles limpios de calidad en Wi-Fi, datos móviles y TV, aviso de datos móviles y comprobación discreta «Comprobar estado del servicio» (`Servicio disponible`). La auto-detección de endpoint por Gist continúa funcionando en segundo plano.
- **Explorar: integración nativa de `JAV Español` (`javenspanish.com`) + pestaña exclusiva `4K UHD`**:
  - `ExploreIds.kt`, `ExploreHtmlParser.kt`, `ExploreProvider.kt`, `ExploreModels.kt`, `ExploreUiState.kt`, `ExploreViewModel.kt`: nuevo proveedor `JAV Español` (WP REST `_embed` + extracción directa de HLS `master.m3u8` nativo sin WebViews) y pestaña exclusiva `4K UHD` (`ExploreFeed.UHD_4K` / `ExploreSortOrder.UHD_4K`) alimentada por fuentes 4K reales (Eporner 4K 2160p + Pornhub 4K).
  - Evaluados en vivo `javxxx.me` (bloqueado por Cloudflare 403, descartado) y `javxxxporn.com` (solo iframes de terceros sin stream directo en HTML).
  - Configuración de adultos y PIN intactos.
- **Catálogo general 4K UHD verificado (`haven-api/src/routes/content.routes.js`, `PeliapiApi.kt`, `PeliapiProvider.kt`, `HomeUiState.kt`, `HomeContent.kt`)**:
  - Nuevo `GET /api/v1/content/uhd-4k` (desplegado en CachyOS, `101/101` pruebas en verde, túnel intacto) que registra y sirve únicamente contenidos cuya resolución real probada sea `>= 2160p` (nunca 1080p disfrazado de 4K). En Inicio aparece la fila `4K UHD` en cuanto existan títulos verificados.
- **Verificación y artefactos preparados (NO instalados en el móvil físico)**:
  - `.\gradlew.bat testDebugUnitTest :core:model:test :data:iptv:parser:test :app-mobile:assembleDebug :app-tv:assembleDebug --no-daemon` → **`BUILD SUCCESSFUL`** (incluye nuevas pruebas para `JAV Español` y `ExploreSortOrder.UHD_4K`).
  - `.tools/uhd4k-jav-polish/dist/haven-mobile-debug.apk`: **26.75 MB**, SHA256 `B5A92E6780B8B637BD75FC83E6756C10DA201548FC40DE4F5C0C2CB015FB67BC`.
  - `.tools/uhd4k-jav-polish/dist/haven-tv-debug.apk`: **26.86 MB**, SHA256 `98656A859AD46BE598FB29E8FFDBF4C1403AFC0F008FAE80CF972F359BC9B401`.
- **Instalación en móvil físico (`A024` / `0002015CK000787`)**: instalado `.tools/uhd4k-jav-polish/dist/haven-mobile-debug.apk` con `adb install --no-streaming -r` (`Success`, datos conservados, `adb reverse --list` vacío). `MainActivity` abrió en frío en `939 ms` sin errores y `HavenProviderBootstrap` confirmó conexión directa HTTPS por internet a `https://roland-implemented-metropolitan-revenues.trycloudflare.com` (`alcanzable`).
- **Errores anotados durante pruebas del usuario (pendientes de investigar/corregir cuando indique):**
  - `Give Me Some Sugah` (`MOVIE`): `Fuente: 0 de 0`, `Posición: 0s / 0s`, `Estado: error de reproducción` en la versión `uhd4k-jav-polish` (SHA256 `B5A92E67...`). **RESUELTO en `haven-api` (18 de diciembre de 2026).**
  - `Yo soy Rocky` (`MOVIE`): `Fuente: 0 de 0`, `Posición: 0s / 0s`, `Estado: error de reproducción` en la versión `uhd4k-jav-polish`. **RESUELTO en `haven-api` (18 de diciembre de 2026).**
  - **Pendiente — Sección 4K UHD para Películas, Series y Anime:** investigar y evaluar fuentes/proveedores que realmente entreguen streams nativos funcionales en 4K (2160p) para películas, series y anime desde `haven-api`, y conectarlos a `/api/v1/content/uhd-4k` y la sección exclusiva `4K UHD` en Inicio.

### Corrección sistémica de `Fuente: 0 de 0` en películas de Poseidon (`haven-api`) — 18 de diciembre de 2026

- **Causa raíz verificada en vivo en CachyOS (`journalctl` + traza de resolvers):**
  1. Poseidon devuelve `[voesx, doodstream, streamwish]` empatados como `"HD"`. `voe.sx` ahora redirige a `allisonargueworker.com` con gate Altcha CAPTCHA (`Confirm you're human`, `altcha-widget`). Aunque `voe.resolver.js` devolvía `null` en 0.8 s, `resolvers.js` caía después en `yt-dlp` (8.5 s sin cancelación) y `Puppeteer` (10 s) sobre esa misma URL bloqueada, mientras `doodstream` ocupaba el segundo slot de concurrencia (`concurrency: 2`). `streamwish` —que resolvía en 1.1 s vía `asnwish.com`/`cdnwish.com`— quedaba hambriento en cola hasta que el timeout de 10 s de `/preflight` lo abortaba.
  2. `streamwish.resolver.js` conservaba 2 espejos muertos (`callistanise.com`, `smoothpre.com`) con timeout de 7 s que disparaban casos como _Yo soy Rocky_ a 10.8 s.
- **Corrección aplicada en `haven-api` (sin tocar `NewApp` ni reiniciar `haven-tunnel.service`):**
  - `src/utils/resolvers/voe.resolver.js` y `src/utils/resolvers.js`: sentinel `CAPTCHA_BLOCKED` para fallar rápido ante CAPTCHA/anti-bot en VOE y Doodstream sin lanzar nunca `yt-dlp` ni `Puppeteer` sobre páginas con desafío.
  - `src/utils/resolvers/ytdlp.resolver.js` y `src/utils/http.js`: propagación de `AbortSignal` para matar procesos `yt-dlp` abortados y timeout acotado (5.5 s) en Doodstream.
  - `src/utils/resolvers/streamwish.resolver.js`: retirados espejos muertos (`callistanise.com`, `smoothpre.com`), dejando `asnwish.com` + `cdnwish.com` con timeout de 4.5 s.
  - `src/routes/content.routes.js`: desempate por fiabilidad/velocidad de resolver (`streamwish`/`vidhide`/`filelions`/`streamtape`/`mp4upload` antes que `voe`/`doodstream`), `concurrency: 3` y `TIMEOUT_MS: 14000`.
- **Verificación en vivo en CachyOS (`node --test test/*.test.js` → 103/103 aprobadas, 0 fallos; túnel intacto):**
  - `Give Me Some Sugah`: `0/9` (10 s) → **`3/9` working** (4.2 s, Latino / Español / Inglés).
  - `Yo soy Rocky`: `0/6` (10 s) → **`2/6` working** (3.2 s, Latino / Inglés).
  - `Avengers: Doomsday`: `0/3` (10 s) → **`1/3` working** (2.6 s).
  - `Os Crentes`: `0/6` (10 s) → **`2/6` working** (3.1 s, Latino / Inglés).

### Configuración de Supabase y preparación de Cuentas/Google en CachyOS (`192.168.1.223`) — 18 de diciembre de 2026

- **Arquitectura verificada en CachyOS (`akashid@192.168.1.223`)**:
  - Supabase autohospedado ya existe en `/home/akashid/supabase-local/supabase/docker/` (Postgres `17.6.1.136`, GoTrue `v2.197.0`, PostgREST `v14.18`, Kong `3.9.3`) compartiendo la **misma máquina** que `haven-api` (`127.0.0.1:5555`).
  - Se conservaron intactos todos los volúmenes, las 36 tablas previas y los 104 usuarios existentes en `auth.users` (proyecto `pestcontrolmanager`).
  - `haven-api/src/server.js`: preservado `const host = process.env.HOST || "0.0.0.0"` para mantener `HOST=127.0.0.1` en CachyOS.
  - `haven-api/src/routes/accounts.routes.js` (+ test en `test/accounts-storage-http.test.js`): permite loopback local `http://127.0.0.1:<puerto>` en `NODE_ENV=production` cuando Supabase corre en la misma máquina, manteniendo `https://` obligatorio para cualquier host remoto y dejando Studio y Postgres completamente privados (sin exponerlos por internet).
- **Migración SQL y pruebas RLS aplicadas en `supabase-db`**:
  - Aplicada `haven-api/supabase/migrations/202612180001_haven_accounts.sql` (`COMMIT`): creadas `public.haven_profiles`, `public.haven_libraries`, políticas RLS `SELECT` por `auth.uid()` y los 4 RPC `SECURITY DEFINER` (`haven_ensure_profile`, `haven_save_profile`, `haven_delete_profile`, `haven_put_library`) otorgados solo a `authenticated`.
  - Ejecutado `haven-api/supabase/tests/identity-rls.sql` (transacción con `ROLLBACK`) + prueba negativa extra para `anon`: aislamiento entre cuentas, rechazo de revisiones antiguas (`HV409`), rechazo de `explore:` (`HV400`), bloqueo de escritura directa en tablas y denegación total para `anon` (`42501 permission denied` en tabla y RPC vía Kong/PostgREST).
- **Servicios, variables privadas y pruebas en CachyOS**:
  - Sincronizados archivos de cuentas de `haven-api` a `/home/akashid/haven-api/` y ejecutada suite completa `node --test test/*.test.js` → **117/117 aprobadas, 0 fallos**.
  - Cableado el bloque `auth` en `/home/akashid/supabase-local/supabase/docker/docker-compose.yml` (backup en `docker-compose.yml.bak-pre-haven-google`) con `GOTRUE_EXTERNAL_GOOGLE_{ENABLED,CLIENT_ID,SECRET,REDIRECT_URI}` manteniendo activa la verificación de nonce (nunca `GOTRUE_EXTERNAL_SKIP_NONCE_CHECK`).
  - Levantados los contenedores base de Supabase (`supabase-db`, `supabase-auth`, `supabase-rest`, `supabase-kong`, `supabase-meta`, `supabase-studio`, todos `healthy`). Verificado `GET http://127.0.0.1:8000/auth/v1/health` → HTTP 200 (`GoTrue v2.197.0`) y `disable_signup: false`.
  - Configurado privadamente `/home/akashid/haven-api/.env` (`chmod 600`) con `HAVEN_SUPABASE_URL=http://127.0.0.1:8000`, `HAVEN_SUPABASE_ANON_KEY` (leída del `.env` de Supabase) y `HAVEN_ACCOUNT_SESSION_KEY` (32 bytes aleatorios generados una sola vez).
  - Creado script auxiliar `/home/akashid/haven-ops/enable-google-accounts.sh` (`chmod 700`) para activar Google OAuth con un solo comando en cuanto existan las credenciales de Google Cloud.
  - Reiniciado únicamente `haven-api.service` (túnel intacto en `https://chubby-strengthen-tin-maintaining.trycloudflare.com`). Verificado `GET /api/v1/accounts/config` → HTTP 200 (`Cache-Control: no-store`, `enabled: false` hasta cargar el Client ID Web de Google) y `POST /api/v1/accounts/google/challenge` → HTTP 503 seguro.
- **Pendiente (bloqueo externo — Google Cloud Console)**:
  - No hay acceso autenticado a Google Cloud Console desde el agente. El usuario debe crear en Google Cloud Console:
    1. Cliente OAuth **Web application** (obtener `Client ID` y `Client Secret`; callback opcional de proveedor: `http://localhost:8000/auth/v1/callback`).
    2. Cliente OAuth **Android** para `com.akashidevhaven.mobile` con el SHA-1 verificado del APK debug de esta máquina: `69:5A:7B:87:AE:99:CA:E1:02:EE:01:71:67:60:84:DE:F1:F3:82:8F`.
  - Luego ejecutar `/home/akashid/haven-ops/enable-google-accounts.sh "<WEB_CLIENT_ID>" "<WEB_CLIENT_SECRET>"` en CachyOS (o pasarlos aquí para aplicarlo), validar `GET /api/v1/accounts/config` con `enabled: true` y hacer la prueba real de inicio de sesión Google en móvil + vinculación QR/código en TV.
  - Decidir si activar `restart: unless-stopped` (o servicio `systemd`) en los contenedores base de Supabase para que arranquen automáticamente tras un reinicio de CachyOS (actualmente tienen `restart: "no"` como los dejó el usuario el 20 de nov).
- **Instalación en móvil físico (`A024` / `0002015CK000787`) — 18 de diciembre de 2026**:
  - Compilado y archivado `.tools/accounts-cachyos-live/dist/haven-mobile-debug.apk` (**27.61 MB**, `SHA256: 78DA0608C1E7033BB965A7F3D28FDB62434325272C5E8E29B9F464B921E978A7`), instalado con `adb install --no-streaming -r` conservando datos y con `adb reverse --list` vacío. Verificado arranque en frío (`793 ms`) y conexión HTTPS directa por internet a `https://chubby-strengthen-tin-maintaining.trycloudflare.com`.
- **Pendientes reportados por el usuario durante pruebas (anotados para revisar):**
  - **Nuevos capítulos de anime:** ~~la sección indica que no está recibiendo capítulos recientes~~ **RESUELTO en `haven-api` (18 de diciembre de 2026)**: `/api/v1/content/latest-episodes` ahora usa timeout de `7500 ms` en `jkanime`, añade respaldo real en `tioanime.service.js` (`parseLatestEpisodes`/`getLatestEpisodes`) y mantiene caché independiente por tipo (`series` y `anime`) para no cachear nunca una sección vacía. _(Comprobado en vivo en CachyOS: `animeflv.net` da timeout/bloqueo incluso con Puppeteer, mientras `tioanime` y `jkanime` responden en <1 s)._
  - **Error persistente «Contenido no disponible» en `jkanime` y `seriesflix`:** **RESUELTO en `haven-api` (18 de diciembre de 2026)**:
    - `streamwish.resolver.js` + `resolvers.js`: soporte para `hgcloud.to` (y normalización `/f/` → `/e/`), desempaquetado HTTP rápido de redirecciones `c1.jkplayers.com/d/...`, extractor HTTP directo `extractJkPlayerMedia`/`resolveJkPlayerUrl` para `jkanime.net/jkplayer/*`, fast-fail de `mediafire.com`, propagación de `AbortSignal` en `streamtape.resolver.js`, fast-fail de `voe.resolver.js` también ante timeouts/errores HTTP (evitando cascada a `yt-dlp`/`Puppeteer`) y eliminación del fallback lento de Puppeteer en `mp4upload`.
    - `content.routes.js`: `sortServersForPreflight` ordena por hostname real (no por etiquetas engañosas) en proveedor primario y en **todos** los fallbacks (`concurrency: 3`), con presupuesto acotado (`11 s`) para el proveedor primario cuando hay respaldo.
    - Verificación en vivo en CachyOS (`122/122` pruebas en verde, incluyendo `test/playback-and-anime-updates.test.js`): `cyberpunk-edgerunners-2` (`jkanime`) `0/19 → 3/19` (7.1 s), `12-12-12` (`seriesflix`) `0/3 → 1/3` (7.5 s), `Give Me Some Sugah` `3/9`, `/latest-episodes` `32 anime + 12 series` (0.79 s).
  - **Nuevo debug instalado en móvil (`A024` / `0002015CK000787`) — 18 de diciembre de 2026:** `.tools/playback-fixes-v2/dist/haven-mobile-debug.apk` (**28.10 MB**, `SHA256: E5DCF25EC24C83CD4D7E8077904228F79B0C728A875568855FCBCECBEDEB8F37`) apuntando al nuevo túnel HTTPS `https://reflects-both-cathedral-withdrawal.trycloudflare.com` (datos conservados, `adb reverse --list` vacío).
  - **Pendiente — Sección `4K UHD` visible en navegación/barra lateral (móvil y TV) + fuentes VOD 4K reales:** el usuario pide que la sección `4K UHD` exista como destino visible en la barra/menú lateral de ambas versiones alimentada con fuentes 4K (2160p) reales de películas, series y anime.
  - **Pendiente — UI en Android para registro/login con correo o nombre de usuario y contraseña:** el backend de `haven-api` + PocketBase ya tiene activos `POST /api/v1/accounts/register` y `POST /api/v1/accounts/login`; falta añadir el formulario en `NewApp` (móvil y TV).

### Migración de cuentas a PocketBase ultraligero en CachyOS (`127.0.0.1:8090`) — 19 de diciembre de 2026

- **Instalación 24/7 en CachyOS (`akashid@192.168.1.223`, sin tocar Supabase ni Coolify):**
  - Binario oficial **PocketBase v0.40.6** en `/home/akashid/haven-pocketbase/pocketbase`, servicio `systemd --user` **`haven-pocketbase.service`** habilitado y activo en `127.0.0.1:8090` (**37.6 MB de RAM** frente a ~1.8 GB de Supabase Docker).
  - Respaldo automático diario con `sqlite3.backup()` vía `haven-pocketbase-backup.timer` (`/home/akashid/haven-ops/backup-pocketbase.sh`), guardando las últimas 7 copias en `/home/akashid/haven-pocketbase/backups/`.
  - Credenciales de superusuario guardadas privadamente en `/home/akashid/haven-pocketbase/admin.env` (`chmod 600`, usuario `haven-admin@haven.local`).
- **Colecciones y seguridad configuradas en PocketBase:**
  - `users`: `identityFields: ["email", "username"]`, índices únicos en `username` (3..24), `google_sub` (oculto) y `haven_uid` (UUID v4 compatible con `AccountRepositoryImpl.kt`), escrituras bloqueadas a superusuario (`createRule/updateRule/deleteRule = null`).
  - `haven_profiles`: `profile_uid` (UUID v4 único), `owner` (cascada), `name` (1..24, único por dueño sin distinguir mayúsculas), `avatar_id` (8 avatares válidos), `position`, máx. 5 perfiles.
  - `haven_libraries`: `profile` (único, cascada), `owner`, `revision`, `state` (JSON ≤ 512 KB).
- **Backend en `haven-api` (TDD + verificación en vivo):**
  - Nuevo [pocketbase-account.service.js](file:///c:/Importante/AkashiVerse/haven-api/src/services/pocketbase-account.service.js): registro y login por correo o nombre de usuario, verificación criptográfica RS256 de Google ID Token contra JWKS oficial de Google + comprobación estricta de `nonce` (SHA-256 hex), perfiles, biblioteca con bloqueo optimista (`409`) y filtro anti-`explore:` (`400`).
  - Actualizados [accounts.service.js](file:///c:/Importante/AkashiVerse/haven-api/src/services/accounts.service.js), [accounts.routes.js](file:///c:/Importante/AkashiVerse/haven-api/src/routes/accounts.routes.js) (`POST /register`, `POST /login`, prioridad a PocketBase cuando `HAVEN_POCKETBASE_URL` está definida) y [accounts.env.example](file:///c:/Importante/AkashiVerse/haven-api/accounts.env.example).
  - Pruebas nuevas en [pocketbase-accounts.test.js](file:///c:/Importante/AkashiVerse/haven-api/test/pocketbase-accounts.test.js); suite completa en CachyOS: **126/126 pruebas aprobadas, 0 fallos**.
  - Smoke test real de punta a punta en CachyOS contra PocketBase (`127.0.0.1:8090`) + `haven-api` (`127.0.0.1:5555`) + túnel público (`https://costume-machinery-von-arabia.trycloudflare.com`): `/config` (`enabled: true, passwordAuthEnabled: true, googleAuthEnabled: false`), `/register`, `/login` (por usuario, por correo y rechazo `401`), `/profiles` (creación + rechazo duplicado), `/library` (rev `0→1`, `409`, `400` en `explore:`) y vinculación QR/código TV aprobados y usuario temporal eliminado.
  - Script `/home/akashid/haven-ops/enable-google-accounts.sh` actualizado para activar Google Sign-In en 1 comando pasando únicamente `<GOOGLE_WEB_CLIENT_ID>`.
  - **Google Sign-In activado en CachyOS (20 de diciembre de 2026):** cargado Web Client ID público `440339996946-md45mu0s1dr55d71pgjlvlhujvsojfko.apps.googleusercontent.com` en `/home/akashid/haven-api/.env` y creado cliente OAuth Android `440339996946-ieogoc1bvb38n8pi313be51ajhptmrq9.apps.googleusercontent.com` (`com.akashidevhaven.mobile`, SHA-1 `69:5A:7B:87:AE:99:CA:E1:02:EE:01:71:67:60:84:DE:F1:F3:82:8F`, mismo proyecto `440339996946`). `GET /api/v1/accounts/config` devuelve `enabled: true`, `passwordAuthEnabled: true`, `googleAuthEnabled: true` y `POST /api/v1/accounts/google/challenge` responde HTTP 200 por el túnel público. Pendiente: prueba real de inicio de sesión con Google en móvil y vinculación QR/código en TV.

### HAVEN: perfiles, avatares y cuentas nativas (implementación y QA local) — 18 de diciembre de 2026

- Selector al iniciar y entradas desde menú móvil/riel TV/Ajustes. Hasta cinco perfiles; crear, renombrar, elegir ocho avatares originales Canvas y eliminar con confirmación. Principal local y datos previos conservados. Navegación por perfil y regreso desde el selector revisados en el host real.
- Cuenta opcional con Credential Manager de Google. QR/código se autoriza DENTRO de HAVEN, sin web de activación: escanear/introducir, revisar dispositivo y confirmar. Código caduca a los cinco minutos; sesiones revocables. Cuentas, invitado y progreso no se mezclan.
- API de cuentas: nonces de un uso, sesiones por dispositivo cifradas en disco/Android Keystore, autorización por propietario, límites, cancelación/caducidad, entrega recuperable y confirmación de sesión. Biblioteca pública sincronizada por perfil con revisiones; adultos/PIN/fuentes privados excluidos.
- Se conservaron los cambios concurrentes del agente de CachyOS (HTTP loopback de Supabase en producción, exportación de app/startServer y configuración remota registrada arriba). Esta revisión no ejecutó SSH ni reinició API/túnel reales.
- Verificación: 291 pruebas JVM/68 suites, 118 Node, cero fallos; compilación móvil/TV correcta. Cuatro comprobaciones nativas Room+HTTP en emulador aislado aprobaron separación de perfiles, QR/código, minuto exacto/favoritos/vistos y autorización/revocación. QR renderizados móvil/TV decodificados por ZXing. Capturas revisadas con fuente 130 %, D-pad y editor TV en dos columnas. No se instaló nada en el móvil del usuario.
- Entrega: `.tools/identity-v1/dist/app-mobile-debug.apk` (29,73 MB) y `app-tv-debug.apk` (27,56 MB), SHA256SUMS y manifest con 432 archivos fuente/config coincidentes con la compilación. Registros de QA en `.tools/identity-v1/`; capturas y procedencia en `NewApp/docs/assets/identity-v1/`.
- Guía: `NewApp/docs/IDENTIDAD_PERFILES.md`; prompt actualizado para continuar la configuración en `NewApp/docs/PROMPT_CONFIGURAR_SUPABASE_GOOGLE.md`, huellas debug en `IDENTIDAD_CERTIFICADO_DEBUG.md`. RLS real aprobado según el registro del otro agente; Google Web/Android OAuth y acceso real siguen pendientes de Google Cloud. El scanner físico tampoco se presenta como probado.
- Las sesiones Android se fijan a la URL HTTPS de la API. Si cambia un túnel temporal hace falta volver a iniciar sesión; preferir URL estable para el uso habitual.

### UI de cuentas con correo/usuario + sección dedicada 4K UHD (móvil y TV) e instalación en móvil — 20 de diciembre de 2026

- **Registro e inicio de sesión con correo o nombre de usuario y contraseña (`NewApp`, conectado a PocketBase):**
  - `AccountModels.kt`, `AccountRepository.kt`, `AccountRepositoryImpl.kt`: soporte completo para `username`, `passwordAuthEnabled`, `googleAuthEnabled`, `registerAccount(email, username, password)` y `loginWithPassword(identifier, password)` contra `POST /api/v1/accounts/register` y `POST /api/v1/accounts/login`, conservando el cifrado de sesión y el inicio de sesión nativo con Google.
  - `IdentityViewModel.kt`, `HavenIdentityHost.kt`, `IdentityScreen.kt`: nuevo panel Liquid Glass estático (`PasswordAccountForm` con `HavenGlassTokens.PanelShape` / `HavenGlassStyle.Panel`) con selector **«Iniciar sesión» / «Crear cuenta»**, campo de correo o nombre de usuario, visibilidad de contraseña y visualización de `@username` cuando la sesión está iniciada, manteniendo intactos el botón **«Continuar con Google»** y la vinculación QR/código en TV.
- **Sección dedicada `4K UHD` visible en navegación móvil y Android TV:**
  - Nuevo vector ligero `core/designsystem/src/main/res/drawable/ic_nav_uhd_4k.xml`.
  - `HomeUiState.kt` y `HomeSectionScreen.kt`: nuevo `HomeSectionKey.UHD_4K("4K UHD")` enlazado a `state.uhd4kItems` (`GET /api/v1/content/uhd-4k`), con estado vacío explicativo y botón «Actualizar» mientras se integran fuentes VOD 2160p reales.
  - Móvil (`app-mobile/HavenRoutes.kt`, `HavenMobileApp.kt`): destino `HavenRoutes.UHD_4K` visible en el menú lateral (`HavenDrawerSheet`) justo después de «Animes».
  - Android TV (`app-tv/HavenRoutes.kt`, `HavenTvApp.kt`, `strings.xml`): destino `HavenRoutes.UHD_4K` visible en el riel lateral (`TvSideRail`) justo después de «Inicio».
- **Configuración de adultos y PIN intacta.**
- **Verificación y artefactos (`NewApp/.env` → `https://costume-machinery-von-arabia.trycloudflare.com`):**
  - Pruebas unitarias y compilación: `.\NewApp\gradlew.bat -p NewApp testDebugUnitTest :core:model:test :data:iptv:parser:test :app-mobile:assembleDebug :app-tv:assembleDebug --no-daemon` → **`BUILD SUCCESSFUL`** (0 fallos).
  - `.tools/pocketbase-4k-ui/dist/haven-mobile-debug.apk`: **29.37 MB**, SHA256 `6319A05D4F8574666086335E5359D3DC749ED72D0EFE65790F073B210FDF0443`.
  - `.tools/pocketbase-4k-ui/dist/haven-tv-debug.apk`: **25.82 MB**, SHA256 `C0F2CFD6CF9E60D619D7AD9F0F52B27DA7F96E1284AF986F8DA7FE3C790D0FE7`.
  - Certificado debug confirmado con `apksigner`: SHA-1 `69:5A:7B:87:AE:99:CA:E1:02:EE:01:71:67:60:84:DE:F1:F3:82:8F` (coincide con el cliente OAuth Android en Google Cloud).
- **Instalación y comprobación real en móvil (`A024` / `0002015CK000787`):**
  - `adb reverse --list` vacío (sin túnel USB) e instalación con `adb install --no-streaming -r` (`Success`, datos y sesión previos conservados).
  - Arranque en frío (`MainActivity` `Status: ok`, `860 ms`, PID `30599`, `0` crashes).
  - `HavenProviderBootstrap` confirmó acceso HTTPS directo por internet a `https://costume-machinery-von-arabia.trycloudflare.com`; `journalctl --user -u haven-api` en CachyOS registró respuestas `200` en vivo desde el teléfono para `/api/v1/accounts/config`, `/accounts/me`, `/accounts/profiles/.../library`, `/content/uhd-4k`, `/content/latest-episodes` y `/content/recent`.
- **Pendientes diferidos:**
  - Investigar e integrar proveedores VOD reales que entreguen streams nativos 4K (2160p) para películas, series y anime (alimentando `/api/v1/content/uhd-4k` y la nueva sección `4K UHD`).
  - Evaluar nuevos proveedores de `proveedores_nuevas_opciones.txt` para reducir títulos sin copia viva en los servidores actuales.
  - Pruebas físicas del usuario en móvil/TV: alta/login con correo o usuario + contraseña, inicio de sesión real con Google y vinculación de Android TV por QR/código.

### Catálogo 4K UHD real (12 títulos >= 2160p), `pelisflix1.golf` (`nupload.my`) y respaldo multiproveedor en `haven-api` — 20 de diciembre de 2026

- **Análisis técnico de `https://openplayer.sbs/`:** descartado como proveedor para HAVEN porque no entrega enlaces directos `.m3u8`/`.mp4`, restringe todos sus embeds a `<iframe>` con `data-lock-inspect="1"` + flujo anti-bot (`/api/cha` → `/api/play`), bloquea `/api/search` con `403` y no expone catálogo 4K.
- **Sección `4K UHD` ahora poblada y 100 % reproducible (`haven-api/src/services/uhd4k.service.js` + `/api/v1/content/uhd-4k`):**
  - 12 obras verificadas en vivo con stream HTTPS MP4 nativo `>= 2160p` (entre `2160p` y `2560p`, audio y video multiplexados, 0 NSFW, 0 contenido 1080p disfrazado de 4K): _La noche de los muertos vivientes_, _La mansión de los horrores_, _Metrópolis_, _El fantasma de la ópera_, _Superman: Colección Clásica Fleischer_, _El gabinete del Dr. Caligari_, _Plan 9 del espacio exterior_, _La sal de la tierra_, _El hombre de la cámara_, _Popeye y Simbad el Marino_, _Europa desde el Espacio (NASA ISS)_ y _The King Kong Show (1966)_.
  - Registro dinámico persistente en `haven-api/.cache/uhd4k-verified.json` para incorporar automáticamente cualquier título `>= 2160p` detectado desde cualquier proveedor.
  - Verificación en vivo sobre el túnel público: `GET /api/v1/content/uhd-4k` → `12` títulos; `/info` + `/preflight` aprobados en `1.1–1.7 s` (`working: 1`, `2160p`/`2560p`).
- **Prevención sistémica de «servidor o fuente que no responden» (`Fuente: 0 de 0`) en películas, series y anime:**
  - Nuevo proveedor [pelisflix.service.js](file:///c:/Importante/AkashiVerse/haven-api/src/services/pelisflix.service.js) (`https://pelisflix1.golf`, películas y series, cero Cloudflare, soporte de búsqueda directa por episodio `supportsDirectEpisodeLookup: true`) + nuevo extractor [nupload.resolver.js](file:///c:/Importante/AkashiVerse/haven-api/src/utils/resolvers/nupload.resolver.js) (decodificación pura en HTTP de `nupload.my` con cabeceras `Origin` + `Referer`).
  - [stream-probe.js](file:///c:/Importante/AkashiVerse/haven-api/src/utils/stream-probe.js): ahora detecta y verifica playlists HLS `#EXTM3U` sin extensión `.m3u8` (como `ibra.lat/?s=...`) comprobando segmentos MPEG-TS reales (`0x47`/`0x47`) y devuelve `maxWidth`, `maxHeight` y `format`.
  - [content.routes.js](file:///c:/Importante/AkashiVerse/haven-api/src/routes/content.routes.js): nuevo endpoint ligero solo-manifiesto `GET /api/v1/content/hls-manifest/:token/master.m3u8` (~3 KB de texto `#EXTM3U`; los segmentos `.ts` van directo del CDN a Media3/ExoPlayer sin pasar video por `haven-api`), compatible inmediatamente con el APK ya instalado en el celular sin reinstalar.
  - [verified-content.js](file:///c:/Importante/AkashiVerse/haven-api/src/services/verified-content.js): nuevo `findAllVerifiedServers()` que consulta en paralelo **todos** los proveedores HTTP alternativos (`pelisflix`, `poseidon`, `seriesflix`, `cinecalidad`, `repelishd`, `pelisplus`) en lugar de detenerse en el primer respaldo con embeds caídos; [resolvers.js](file:///c:/Importante/AkashiVerse/haven-api/src/utils/resolvers.js) descarta en rápido `byse*` para no quemar 9 s en Puppeteer.
- **Verificación en CachyOS (desplegado en vivo sin reiniciar túnel ni PocketBase):**
  - Suite completa: **133/133 pruebas Node aprobadas, 0 fallos** (incluye [uhd4k-and-pelisflix.test.js](file:///c:/Importante/AkashiVerse/haven-api/test/uhd4k-and-pelisflix.test.js)).
  - Rescate real en vivo de _Tulsa King_ T1 E1 (antes fallaba `0/6`): ahora **`working: 6`** vía `preflight+pelisflix,seriesflix` (`nupload` → manifiesto `200` + segmento `206 video/mp2t`).
  - Spot check en vivo: `8/8` películas, `4/4` series (_Tulsa King_, _Dexter: Resurrección_, _Frisco King_, _Yellowjackets_), _Black Clover_ T2 E12 (`3/21`) y `12/12` títulos `4K UHD`.

### Pendientes futuros solicitados por el usuario (backlog) — 20 de diciembre de 2026

1. **Integración opcional de Real-Debrid (inspirado en Stremio):** permitir configurar la cuenta/token propio de Real-Debrid del usuario en Ajustes para cargar películas, series y 4K UHD de forma instantánea y en la máxima calidad real (incluyendo 4K HDR) sin depender de semillas ni servidores lentos.
2. **Subtítulos universales + traducción automática al español en tiempo real:** integrar una fuente de subtítulos (en inglés/idioma original para cualquier película o serie que no cuente con doblaje al español) con traducción automática al español en vivo dentro del reproductor nativo.
3. **Filtro `4K` en el Buscador (móvil y TV):** añadir filtro explícito `4K` en la pantalla de búsqueda para localizar rápido todo el contenido 4K disponible.
4. **Investigación de nuevos proveedores VOD/4K en internet:** buscar, evaluar (usando las skills de scraping del proyecto) e integrar nuevos proveedores funcionales que amplíen el catálogo 4K UHD y las opciones de películas, series, anime y canales en vivo compatibles con reproducción nativa sin WebViews.
5. **Modo híbrido opcional para TV en vivo (`openplayer.sbs` vía `<iframe>` en `WebView` controlado):** mantener Media3/ExoPlayer 100 % nativo para todos los canales directos (`.m3u8`/`.mp4`) y todo el catálogo VOD/4K/Explorar, y añadir como opción la parrilla de canales embed de `https://openplayer.sbs/api/channels` (ESPN, DAZN, etc.) reproducidos mediante su `<iframe>` oficial dentro de un `WebView` aislado con bloqueo de ventanas emergentes y redirecciones externas — enfocado principalmente en móvil, evaluando soporte opcional en Android TV (respetando la memoria de Xiaomi MiTV-MOOR6 y actualizando la regla en `AGENTS.md` cuando se apruebe su implementación).

---

### Real-Debrid opcional, subtítulos universales traducidos al español, 4K UHD ampliado, filtro 4K en búsqueda y TV en vivo híbrida — 20 de diciembre de 2026

El usuario autorizó iniciar las 5 implementaciones del backlog y ampliar el catálogo/interfaz de `4K UHD`. Se completó todo el ciclo en `haven-api` (desplegado en vivo en CachyOS) y en `NewApp` (móvil + Android TV), sin tocar configuración de adultos ni PIN.

- **Backend `haven-api` (desplegado en vivo en CachyOS, `139/139` pruebas Node aprobadas, túnel HTTPS vigente `https://newbie-cat-bennett-approve.trycloudflare.com`, `rssMb: 96`):**
  - **Real-Debrid opcional (`services/realdebrid.service.js`, `routes/debrid.routes.js`, `routes/content.routes.js`):**
    - `POST /api/v1/debrid/verify` con `Cache-Control: no-store` valida el token del usuario contra la API oficial de Real-Debrid sin persistirlo en disco ni en PocketBase ni en logs.
    - Cuando el cliente envía `X-Real-Debrid-Token` por HTTPS, `/preflight` consulta en paralelo Torrentio + respaldo YTS 4K (`movies-api.accel.li`), resuelve enlaces cacheados instantáneos de Real-Debrid en 4K HDR / 1080p HTTPS y los antepone a las fuentes gratuitas.
    - `GET /api/v1/content/uhd-4k` añade automáticamente hasta **36 películas modernas en 2160p** (`rd4k/*`) cuando hay token activo de Real-Debrid.
  - **Subtítulos universales + traducción automática al español (`services/subtitles.service.js`):**
    - Resolución de IMDb vía Cinemeta + OpenSubtitles v3 + conversión SRT→WebVTT + traducción por lotes en tiempo real inglés→español (`client=gtx`, preservando marcas de tiempo) con caché en disco `haven-api/.cache/subtitles-vtt/`.
    - Adjuntados automáticamente en `/preflight` y expuestos en `GET /api/v1/content/subtitles` y `GET /api/v1/content/subtitles/vtt/:token.vtt?translateTo=es`.
    - Comprobado en vivo sobre HTTPS: _Tulsa King_ T1 E1 devolvió pistas Español, Español (Traducido) e Inglés en `1030 ms`, y el `.vtt` traducido al español devolvió `200 text/vtt` con diálogos reales en español.
  - **Catálogo `4K UHD` gratuito duplicado (`12 → 24` títulos verificados `>= 2160p` en `services/uhd4k.service.js`):**
    - Se añadieron 12 obras HTTPS verificadas en vivo (`< 1.5 s` en CachyOS) incluyendo NASA 4K Expedition 65, Apollo 11 4K, Earth Day 4K, How We Are Going to the Moon 4K, _The Last Man on Earth_, _McLintock!_, _Scarlet Street_, _The Little Shop of Horrors_, _D.O.A._, _Not of This Earth_, _Teenagers from Outer Space_ y _Mr. Magoo Frankenstein 4K_, más soporte de búsqueda `?q=...`.
  - **TV en vivo híbrida opcional (`services/openplayer-live.service.js`, `routes/tv.routes.js`):**
    - Consulta la lista pública `https://openplayer.sbs/api/channels` (caché 10 min) y devuelve **25 canales deportivos/TV** (`ESPN 1–7`, `DAZN 1–3`, etc.) marcados con `type: "embed"`, `hybrid: true` y cabecera `X-Haven-Playback: embed` en `GET /api/v1/tv/channels?includeHybrid=1` y `GET /api/v1/tv/hybrid-channels`. Sin evadir protecciones anti-bot. Excepción documentada en `AGENTS.md` únicamente para TV en vivo híbrida.
- **Cliente Android `NewApp` (móvil y Android TV, Liquid Glass estático, sin dependencias pesadas):**
  - **Almacenamiento cifrado y red (`SettingsRepositoryImpl.kt`, `PeliapiApiFactory.kt`, `ProviderBootstrap.kt`, `PeliapiProvider.kt`, `CatalogRepositoryImpl.kt`):**
    - Token de Real-Debrid cifrado localmente con Android Keystore AES/GCM (`LibrarySyncVault`), inyectado solo por HTTPS (`X-Real-Debrid-Token`).
    - Preferencia `hybridLiveTvEnabled` (activa por defecto) recarga canales híbridos sin migración de Room (`headers["X-Haven-Playback"] = "embed"`).
  - **Buscador con filtro `4K UHD` (`SearchUiState.kt`, `SearchViewModel.kt`, `SearchExploreContent.kt`, `SearchContent.kt`, móvil y TV):**
    - Chip `4K UHD` en pantalla inicial del buscador y botón `4K` directo en la barra de filtros, consultando `/api/v1/content/uhd-4k?q=...` y marcando resultados con badge `4K UHD`.
  - **Hub `4K UHD` mejorado (`HomeSectionScreen.kt`):**
    - Encabezado Liquid Glass con contador real y botón «Actualizar» visible también desde navegación lateral (móvil y TV), chips de categoría (`Todo · Películas · Documentales · Animación`) y badge `4K UHD` en cada póster.
  - **Reproductor híbrido aislado en TV en vivo (`HavenHybridChannelWebView.kt`, `LiveTvViewModel.kt`, `LiveTvComponents.kt`):**
    - Canales híbridos detienen Media3 y se reproducen en un `WebView` aislado con el `<iframe>` oficial de `openplayer.sbs`, bloqueando ventanas emergentes, redirecciones externas y esquemas no HTTPS, y destruyéndose al salir. Badge `Híbrido` en filas y barra superior. Todo VOD, 4K, Explorar e IPTV directo permanece 100 % Media3 nativo.
  - **Ajustes → Fuentes (`ApiConnectionProbe.kt`, `SettingsUiState.kt`, `SettingsViewModel.kt`, `SettingsContent.kt`, móvil y TV):**
    - Panel **Real-Debrid (4K HDR opcional)** con verificación en vivo (`POST /api/v1/debrid/verify`), estado de cuenta Premium/días restantes y botón «Desconectar».
    - Interruptor **TV en vivo híbrida** para activar/desactivar canales deportivos `ESPN / DAZN`.
- **Verificación y artefactos compilados (`NewApp/.env` → `https://newbie-cat-bennett-approve.trycloudflare.com`):**
  - Todas las pruebas unitarias Kotlin (`testDebugUnitTest :core:model:test :data:iptv:parser:test`, incluyendo nuevos tests de `ApiConnectionProbeTest` para Real-Debrid y `LiveTvViewModelTest` para canales híbridos) + compilación de ambos APK: **`BUILD SUCCESSFUL`**.
  - `.tools/stremio-4k-hybrid/dist/haven-mobile-debug.apk`: **29.37 MB** (`<= 50 MB`), SHA256 `4D595CB31670A6FE455A6D2A41A64A5B4471534F17FD1585F90DD9582BA897C6`.
  - `.tools/stremio-4k-hybrid/dist/haven-tv-debug.apk`: **26.06 MB** (`<= 50 MB`), SHA256 `7C35D2670A533F12CC66970DCE2CDF80E6849AFCD426D90C28399ADA8F65EF37`.
  - Certificado debug confirmado con `apksigner`: SHA-1 `69:5A:7B:87:AE:99:CA:E1:02:EE:01:71:67:60:84:DE:F1:F3:82:8F` (sin cambios).
- **Instalación física pendiente:** `adb devices -l` no detectó el móvil conectado en este momento; ambos APK quedaron listos y archivados para instalar con `-r` (conservando datos y sin `adb reverse`) en cuanto reconectes el teléfono.

### Pruebas físicas en Xiaomi MiTV-MOOR6 (`192.168.1.241:5555`) — 20 de diciembre de 2026

- **Instalación y arranque en vivo:** `haven-tv-debug.apk` (26.06 MB) instalado con `-r` conservando datos (`Success` en 2.7 s, sin `adb reverse`). `HavenProviderBootstrap` conectó por HTTPS a `https://newbie-cat-bennett-approve.trycloudflare.com` (`0` crashes, `TOTAL PSS: 143.2 MB`, `ESPN VIVO` reproduciendo en HD en Deportes).
- **Lista de bugs / detalles a corregir en TV (anotados durante la revisión del usuario):**
  1. **Pantalla completa en Deportes (y revisar TV en vivo):** el riel lateral (`TvSideRail`) no se oculta al activar pantalla completa y queda encima del video/marcador (incluso expandido). Debe ocultarse completamente en modo pantalla completa (ocultar riel y quitar su margen izquierdo) y restaurarse al salir con Atrás.
  2. **Deportes TV directo a pantalla completa (sin vista miniatura) + «Conectando señal»:** al seleccionar un partido y su señal, abrir directo en pantalla completa inmersiva (sin recuadro miniatura lateral) manejando bien el indicador «Conectando señal…» hasta el primer fotograma.
  3. **Navegación general en TV y riel lateral (`TvSideRail`):** corregir bugs de expansión/foco del riel lateral y mejorar la fluidez de navegación D-Pad entre contenido y menú lateral.
  4. **Reproductor VOD en TV — línea de tiempo (seekbar) y flechas D-Pad:** al avanzar/retroceder en la línea de tiempo se buguea: ←/→ no responden de forma consistente y ↑/↓ actúan como ←/→ sobre la barra de progreso (en vez de mover el foco verticalmente entre la línea de tiempo y las filas de controles/botones).
  5. **Encabezado y chips de Deportes en TV:** en vista dividida/agenda, `"Agenda - 20 de diciem..."` se trunca por el botón «Actualizar» y el primer chip de liga se corta al desplazarse junto al borde izquierdo.

---

### Unificación de Pluto TV Latam + TDTChannels + 4K UHD (35 títulos), Mejora de imagen (Nitidez GPU CAS/FSR) y correcciones profundas en Android TV — 20 de diciembre de 2026

- **Backend `haven-api` desplegado en vivo en CachyOS (`16/16` pruebas de suites nuevas aprobadas, túnel HTTPS `https://newbie-cat-bennett-approve.trycloudflare.com`):**
  - **Pluto TV Latam (`services/plutotv.service.js`, `routes/tv.routes.js`, `routes/content.routes.js`):**
    - Sesión anónima auto-renovada (`boot.pluto.tv/v4/start`) y endpoint de redirección `GET /api/v1/tv/pluto/:channelId/master.m3u8` → `302` a HLS oficial con JWT siempre fresco (sin pasar tráfico de video por CachyOS).
    - **203 canales en vivo** en español latino + **TDTChannels** (`tdtchannels.com/lists/tv.m3u8` en `iptv-discovery.js`) + canales nativos MX + 25 canales híbridos `openplayer.sbs` = **258 canales totales** verificados en vivo sobre HTTPS (`302` → `#EXTM3U` `m3u8Ok: true`).
    - **VOD español latino (1,859 películas + 1,546 series con temporadas/episodios):** integrado en `/search`, `/recent`, `/info`, `/servers` y `/preflight` (`pluto/movie/*`, `pluto/series/*`, verificado en vivo `working: 1`).
  - **Catálogo `4K UHD` gratuito ampliado (`24 → 35` títulos verificados `>= 2160p` 60fps HTTPS en `services/uhd4k.service.js`):**
    - Sumadas 11 películas 4K 60fps verificadas en vivo (`El jorobado de Notre Dame`, `Fausto`, `El terror`, `El ángel y el pistolero`, `El capitán Kidd`, `La marcha de los soldados de madera`, `El regreso de Topper`, `Las colinas pintadas`, `La viuda alegre`, `Check and Double Check`, `Reefer Madness`), más hasta 36 estrenos 2160p con Real-Debrid.
- **Mejora de imagen (Nitidez GPU CAS/FSR) en Media3 (`NewApp` móvil y TV):**
  - `libs.versions.toml` + `core/player/build.gradle.kts`: `androidx.media3:media3-effect:1.11.1` (+10 KB netos en APK).
  - `ImageEnhancementMode` (`OFF` / `BALANCED` «Suave» / `HIGH` «Alto») en `PlaybackPreferences.kt` y `PublicPlaybackPreferencesCodec.kt`.
  - `HavenCasSharpeningEffect.kt` (`core/player`): shader ligero OpenGL ES 2.0 Contrast Adaptive Sharpening (CAS, 5 muestras) en GPU sin copias a CPU; se pausa automáticamente en streams 4K nativos (`>= 2160p`) y falla seguro a `emptyList()` si el driver no lo soporta.
  - Selector visible en **Ajustes → Reproducción** (`PublicSettingsSections.kt`) y en vivo dentro del reproductor en **Ajustes → Calidad** (`PlayerContent.kt`, `PlayerViewModel.kt`, móvil y TV).
- **Correcciones profundas en Android TV (`HavenTvApp.kt`, `SportsEventsScreen.kt`, `LiveTvScreen.kt`, `PlayerTimeline.kt`, `PlayerContent.kt`):**
  - **Barra lateral (`TvSideRail`) y navegación D-Pad:** `TvSideRail` usa `.focusGroup()`, `.focusProperties`, `onPreviewKeyEvent(DirectionRight)` para salir limpio hacia `contentFocusRequester`, y `onSelect` navega y enfoca el contenido sin rebotar al riel. `hideRail = isPlayer || embeddedFullscreen` oculta completamente el riel y quita su margen izquierdo en pantalla completa de Deportes, TV en vivo y VOD.
  - **Deportes TV directo a pantalla completa (sin miniatura):** agenda a ancho completo (corrige recorte de título y margen de chips de ligas); al seleccionar una señal abre directo a pantalla completa inmersiva con estado Liquid Glass **«Conectando señal…»** hasta el primer fotograma y regresa con Atrás.
  - **TV en vivo en TV:** soporte de pantalla completa con ocultación total del riel lateral.
  - **Reproductor VOD en TV (línea de tiempo y flechas ↑↓←→):** `PlayerTimeline.kt` intercepta `DirectionUp`/`DirectionDown` en el `Slider` para mover el foco verticalmente (nunca como seek) y `DirectionLeft`/`DirectionRight` para saltar limpio según `seekIncrementSeconds`; con controles ocultos, ←/→ adelantan/retroceden directo con overlay de salto y ↑/↓ muestran los controles.
- **Verificación y artefactos compilados (`BUILD SUCCESSFUL`, todas las pruebas Kotlin aprobadas):**
  - `.tools/tv-polish-gpu-pluto/dist/haven-mobile-debug.apk`: **27.89 MB** (`<= 50 MB`), SHA256 `4654BEADBA2C5430B337F8F7587B436571EE9371E0BB00BC746CB0562F960715`.
  - `.tools/tv-polish-gpu-pluto/dist/haven-tv-debug.apk`: **26.07 MB** (`<= 50 MB`), SHA256 `4469A58CB98B80D265B543C968FB7F6622642F205CAFF2792C55648E367C2044`.
  - **Instalado y verificado en vivo en Xiaomi MiTV-MOOR6 (`192.168.1.241:5555`):** `adb install --no-streaming -r` (`Success`, datos conservados, sin `adb reverse`), PID `9140`, `0` crashes, `HavenProviderBootstrap` conectado por HTTPS directo a `https://newbie-cat-bennett-approve.trycloudflare.com`.
  - **Instalado y verificado en vivo en móvil `A024` (`0002015CK000787`):** `adb reverse --list` vacío, `adb install --no-streaming -r` (`Success` en 0.87 s, datos y sesión conservados), arranque frío `916 ms`, PID `5322`, `0` crashes, `HavenProviderBootstrap` conectado por HTTPS directo a `https://newbie-cat-bennett-approve.trycloudflare.com`.

---

### Rediseño minimalista de ultra bajo consumo en TV (R8), corrección de ANR de 25 s, teclado Netflix integrado, iframe `openplayer.sbs` y vinculación TV (QR/código) — 20 de diciembre de 2026

- **Eliminación del ANR real en Xiaomi TV (`MiTV_MOOR6`, 1.8 GB RAM):**
  - El volcado de dropbox (`anr-dropbox.txt`) deobfuscado con `mapping.txt` mostró **25.4 s de bloqueo en el hilo principal** dentro de `HomeViewModel.combine` llamando a `discoveryFamilyKey()` / `recommendationKey()` en un bucle $O(N^2)$ que compilaba ~40,000 `java.util.regex.Pattern` por emisión.
  - **Solución:** `HomeViewModel.combine` ahora corre en `Dispatchers.Default`, las exclusiones usan `HashSet` ($O(N)$), y todas las `Regex(...)` de `RecommendationIdentity.kt`, `DiscoveryRanking.kt`, `HomeViewModel.kt`, `HavenPosterImage.kt`, `HomeContent.kt`, `LiveTvViewModel.kt`, `SearchViewModel.kt` y `SportsEventsViewModel.kt` quedaron precompiladas como constantes.
  - **Optimización adicional TV:** `ProviderBootstrap.kt` ya no ejecuta `syncPublicIptvSources()` al arrancar si `haven-api` devuelve canales; `HavenPosterImage.kt` pide `w500`/`w1280` en TMDB + `Precision.INEXACT`; `HavenTvApplication` limita `MemoryCache` de Coil al `12%`; `app-tv` compila `release` con R8 + shrinkResources + firma debug para actualización in-place conservando datos.
- **Rediseño minimalista plano para Android TV (`minimalistTv = true`):**
  - Nuevo token `LocalHavenMinimalistTv` / `HavenTheme.minimalistTv` activado únicamente en `app-tv/MainActivity.kt` (móvil conserva intacto Liquid Glass).
  - `HavenGlass.kt`: `ModifierNodeElement` (`CompositionLocalConsumerModifierNode`) que en TV reemplaza los 3 gradientes radiales de pantalla completa de `havenBackdrop()` por 1 solo `drawRect(BgPrimary)` opaco y cada `havenGlass()` por 1 relleno sólido plano + 1 borde nítido (`1 dp` reposo / `2 dp` `#00E5FF` en foco).
  - `HavenTvApp.kt`: riel lateral plano minimalista a ras de borde (`64 dp` colapsado / `216 dp` expandido, divisor `1 dp`, scroll seguro) que muestra los 8 destinos incluido **Explorar (+18)** sin recortes.
  - `HomeBento.kt`: en TV minimalista elimina las tarjetas bento laterales para mostrar un Hero limpio a ancho completo (`220 dp`) y dar foco directo a las filas.
- **Teclado compacto estilo Netflix integrado en TV (`HavenTvKeyboard.kt`):**
  - Rejilla 6×6 (`A–Z`, `0–9`) + `Espacio`, `Ñ`, `⌫`, `Limpiar` para Buscar (`feature/search/tv/SearchScreen.kt`) y TV en vivo (`feature/livetv/tv/LiveTvScreen.kt`) sin disparar Gboard IME del televisor.
- **Corrección de canales híbridos `openplayer.sbs` (`HavenHybridChannelWebView.kt`):**
  - Confirmado en vivo que `openplayer.sbs/e/channel/...` bloquea acceso directo (`#frameOnly`: _"This content can only be played inside an iframe"_) y publica `CSP: frame-ancestors *` + `X-Frame-Options: SAMEORIGIN`.
  - Se volvió a alojar el `<iframe>` oficial dentro de `loadDataWithBaseURL("https://openplayer.sbs/", ...)` con `allow="autoplay; fullscreen; encrypted-media; picture-in-picture"`, `referrerpolicy="no-referrer"`, cookies de terceros habilitadas, bloqueo estricto de popups/redirecciones externas y auto-click de `#playBtn` en el iframe same-origin.
- **Corrección de vinculación de TV por QR y código (`AccountRepositoryImpl.kt`, `IdentityScreen.kt`, `IdentityViewModel.kt`, `AccountModels.kt`):**
  - Confirmado en logs de `haven-api` que el móvil no enviaba `device/preview` porque `AccountRepositoryImpl.current()` rechazaba sesiones guardadas cuando rotaba la URL dinámica `*.trycloudflare.com` del túnel.
  - Ahora `adoptSessionBaseIfNeeded()` valida el token contra `/api/v1/accounts/me` en el túnel HTTPS actual y migra la base automáticamente si el `owner` coincide.
  - `IdentityScreen.kt` prioriza **«Entrar con código o QR desde tu móvil»** en TV, mejora el contraste del QR (`Color.Black` sobre blanco puro sin huecos subpíxel + cuenta regresiva en vivo), tolera pegar `HAVEN:LINK:...` en `LinkCodeEntry` y avisa si se escriben caracteres excluidos (`0, 1, I, L, O, U`).
  - `HavenEndpointDiscovery.kt`: corregido el bug de auto-descubrimiento en GitHub Gist (`root["files"]` antes de `root["url"]`).
- **Verificación real en Xiaomi MiTV-MOOR6 (`192.168.1.241:5555`) — solo versión TV instalada a petición del usuario:**
  - Todas las pruebas unitarias aprobadas (`:core:model:test`, `:core:data:testDebugUnitTest`, `:core:ui:testDebugUnitTest`, `:feature:home:testDebugUnitTest`, `:feature:livetv:testDebugUnitTest`, `:feature:search:testDebugUnitTest`).
  - `.tools/tv-r8-netflix-kb/dist/haven-tv-minimalist-r8.apk`: **7.36 MB** (vs 26.07 MB debug — **3.5× menor**), SHA256 `51252193C22DECEDC20D82C67DC6EA4479EEA50A7BA07AF4EF05C758E839027D`.
  - Instalado con `adb install --no-streaming -r` (`Success` en 0.58 s, datos conservados, `adb reverse --list` vacío).
  - **Métricas medidas en la TV real:** arranque en frío **`1.42 s`** (vs `12.4 s` antes — **8.7× más rápido**), RAM **`52.1 MB` PSS** en selector / **`85.6 MB` PSS** en Inicio con catálogo cargado (vs `162 MB` antes), `Native Heap` `8.9–16.5 MB`, **`0` ANRs, `0` crashes**, conectado por HTTPS a `https://newbie-cat-bennett-approve.trycloudflare.com`.
  - **Nota pendiente para móvil:** los fixes de `openplayer.sbs` y de vinculación QR/código tras rotación de túnel ya están en el código del repositorio; cuando quieras actualizar el móvil, bastará compilar e instalar `app-mobile-debug.apk` (en esta vuelta solo se instaló TV como pediste).
- **Correcciones completadas y verificadas (20 dic 2026 — 2.ª ronda TV + API + móvil compilado):**
  - **Haven API restaurada (`rate-limit.js` en CachyOS):** el «corte» era un límite diario heredado de `100` peticiones/día que devolvía `403`. Se subió el valor por defecto a `50,000`/día manteniendo `express-rate-limit` por minuto; desplegado en CachyOS y verificado `200 OK`.
  - **Unificación de temporadas en anime (`anime-detail.js` en CachyOS):** `seasonFamily` / `seasonNumber` ahora normalizan `(TV)`, `(Latino)`, numeración romana al final (`II`, `III`, `IV`, `V`), dígitos finales (`2..9`), `S2/T2`, `Part/Cour` y `Final Season`, con timeouts ampliados (`4.5 s` búsqueda / `5 s` ficha). Verificado en vivo con `black-clover-2nd-season`: ahora devuelve **2 temporadas** (`Temporada 1` · 170 caps + `Temporada 2` · 12 caps).
  - **TV en vivo pantalla completa (`LiveTvComponents.kt`):** los controles superpuestos ahora se auto-ocultan automáticamente tras `controlsTimeoutSeconds` tanto en canales nativos como en canales **híbridos (`openplayer.sbs`)**, y reaparecen al pulsar cualquier tecla del D-Pad.
  - **«Similares» en TV (`PlayerContent.kt`):** `SimilarTitlesOverlay` ahora corre dentro de un `Dialog` con `FocusRequester` en la primera tarjeta y `focusGroup()`, permitiendo navegar con `←/→/↑/↓`, abrir/reproducir con `OK` y cerrar con Atrás.
  - **Películas, Series y Anime separados en la barra lateral de TV (`HavenTvApp.kt`, `HavenRoutes.kt`, `HomeSectionScreen.kt`, `strings.xml`):** el riel minimalista usa `LazyColumn` con scroll automático al foco e incluye **Inicio · Buscar · Películas · Series · Anime · 4K UHD · TV en vivo · Deportes · Mi lista · Ajustes · [Explorar]**.
  - **Verificación y artefactos (`BUILD SUCCESSFUL`, pruebas de `:feature:home`, `:feature:livetv` y `:feature:player` aprobadas):**
    - TV R8 release: `.tools/tv-r8-netflix-kb/dist/haven-tv-minimalist-r8.apk` (**7.36 MB**, SHA256 `CF7A3081E67DEB12A938D76CE0463CFBA4A6338C8292935043313863CA4F49B4`) — **instalado y verificado en vivo en Xiaomi MiTV-MOOR6 (`192.168.1.241:5555`)**: `Success` con `-r` (datos conservados, sin `adb reverse`), arranque frío `2.00 s`, RAM `50.0 MB` PSS (`8.4 MB` Native / `5.3 MB` Graphics), `0` crashes, HTTPS activo (`https://newbie-cat-bennett-approve.trycloudflare.com`).
    - Móvil debug: `.tools/tv-r8-netflix-kb/dist/haven-mobile-debug.apk` (**28.44 MB**, SHA256 `B7130C08E8A80B2B8FD70F89B8DAED0CA1353C3AB514940FC3734E230E07F54A`) — compilado y listo para instalar en cuanto el usuario reconecte el teléfono por USB (`adb devices -l` solo mostró la TV en esta vuelta).
- **Prioridades anotadas para la siguiente iteración (20 dic 2026):**
  - **«Contenido no disponible en este momento» en películas / series / anime (llamado y resolución multi-proveedor):** pese a tener varios proveedores integrados (`poseidon`, `pelisplus`, `cuevana`, `cinecalidad`, `pelisflix`, `repelishd`, `seriesflix`, `plutotv`, `jkanime`, `tioanime`, `animegratis`, etc.), demasiados títulos siguen fallando con «contenido no disponible en este momento». Pendiente hacer una auditoría profunda del pipeline de llamado/fallback entre proveedores, tiempos de respuesta, resolvers de hosts y verificación de streams para que en producción prácticamente ningún título quede sin fuente reproducible.
  - **Paginación / carga infinita («Cargar más» al llegar al final) en Películas, Series, Anime y secciones (`HomeSectionScreen` + `CatalogRepository`):** actualmente solo se cargan ~20–30 títulos (página 1 del catálogo de Inicio). Implementar carga progresiva automática al acercarse al final de la cuadrícula (más botón «Cargar más» accesible con D-Pad en TV) pidiendo `page=2, 3, 4...` a `/api/v1/content/recent?type=...&page=N` y deduplicando resultados.
  - **Botones del reproductor / navegación en TV que no responden al mando (`PlayerContent.kt`, `DetailScreen.kt`, `ContentPreviewScreen.kt`):** «Saltar intro» (y aviso de siguiente episodio) no permite enfocar ni pulsar OK manualmente ni cuando aparece solo; el botón de «Regresar / Atrás» en pantalla no ejecuta el retroceso al hacer clic con D-Pad.
  - **Portadas partidas a la mitad en TV (y vista previa):** cuando solo hay póster vertical (sin backdrop 16:9), `ContentPreviewScreen` muestra el póster pegado a la mitad derecha con un bloque vacío/azul a la izquierda (confirmado con captura de *Cardfight!! Vanguard*). Rediseñar a composición limpia de 2 columnas con póster 2:3 entero (o backdrop panorámico real cuando exista).
  - **Diseño minimalista unificado y paleta menos pesada en TV Y Móvil (`core/designsystem`, `core/ui`):** unificar estilo minimalista plano en ambas plataformas con paleta más neutra (carbón/grafito oscuro en superficies, eliminando el tinte azul intenso en paneles grandes y reservando el cian únicamente a foco D-Pad, estado activo y CTA principal).
  - **Prompt de relevo generado para otro agente:** `NewApp/docs/PROMPT_REVISAR_HAVEN_MINIMALISTA_Y_VOD.md`.
