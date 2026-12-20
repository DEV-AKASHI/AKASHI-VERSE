# Arquitectura de HAVEN (NewApp)

Reescritura nativa de AkashiVerse en **Kotlin + Jetpack Compose** para móvil y Android TV.
`AkashiVerse` es el nombre del repositorio; de cara al usuario la app es **HAVEN**
(«YOUR WORLD OF ENTERTAINMENT»). La app React de `app/` es la referencia funcional y visual.

## Principios

1. **Un solo repositorio de verdad por capa:** la UI no conoce red, disco ni formatos externos.
2. **Dependencias unidireccionales:** `app → feature → core:domain`; `core:data` implementa el dominio
   y es el único que conoce proveedores e IPTV. Ninguna feature depende de otra ni de `core:data`.
3. **Proveedores aislados:** añadir o quitar una fuente VOD no toca features ni otros proveedores.
4. **IPTV es nativo:** las listas M3U/M3U8 se descargan, parsean y reproducen dentro de la app.
5. **Reproducción 100% nativa:** todo enlace se resuelve a la URL directa del stream (`.m3u8`/`.mp4`)
   y se reproduce con Media3/ExoPlayer. **Prohibido WebView para reproducir.**
6. **Sin datos sensibles en el repo:** ni listas privadas, ni credenciales. Solo se versionan URLs
   públicas del catálogo de sugerencias y la app no importa ninguna lista sin acción del usuario.

## Hardware objetivo

Dispositivo de referencia: **Xiaomi MiTV-MOOR6 (venom), Android TV 11 / API 30**, CPU MediaTek/Amlogic
quad-core básica y 1.5–2 GB de RAM. `minSdk = 26`. Prioridad: cero overdraw, sin blur ni sombras,
animaciones cortas de `alpha`/`transform`.

## Diagrama de módulos

```mermaid
graph TD
    subgraph Apps
        mobile["app-mobile"]
        tv["app-tv"]
    end

    subgraph Features
        home["feature/home"]
        search["feature/search"]
        detail["feature/detail"]
        playerF["feature/player"]
        favorites["feature/favorites"]
        history["feature/history"]
        settings["feature/settings"]
        livetv["feature/livetv"]
    end

    subgraph UI
        ds["core/designsystem"]
        ui["core/ui"]
    end

    subgraph Dominio
        domain["core/domain"]
        model["core/model"]
        common["core/common"]
    end

    subgraph Datos["Datos compartidos"]
        dataM["core/data"]
        network["core/network"]
        database["core/database"]
        player["core/player"]
    end

    subgraph ProveedoresVOD["Proveedores VOD"]
        pApi["data/providers/api"]
        pReg["data/providers/registry"]
        pPeli["data/providers/peliapi"]
    end

    subgraph IPTV
        parser["data/iptv/parser"]
        source["data/iptv/source"]
    end

    testing["core/testing"]

    mobile --> home
    mobile --> search
    mobile --> detail
    mobile --> playerF
    mobile --> favorites
    mobile --> history
    mobile --> settings
    mobile --> livetv

    tv --> home
    tv --> search
    tv --> detail
    tv --> playerF
    tv --> favorites
    tv --> history
    tv --> settings
    tv --> livetv

    home --> domain
    search --> domain
    detail --> domain
    playerF --> domain
    favorites --> domain
    history --> domain
    settings --> domain
    livetv --> domain

    home --> ui
    search --> ui
    detail --> ui
    playerF --> ui
    favorites --> ui
    history --> ui
    settings --> ui
    livetv --> ui

    ui --> ds
    ui --> model
    ds --> model
    domain --> model
    domain --> common

    playerF --> player
    livetv --> player

    dataM --> domain
    dataM --> network
    dataM --> database
    dataM --> pApi
    dataM --> pReg
    dataM --> pPeli
    dataM --> parser
    dataM --> source

    network --> model
    network --> common
    database --> model
    player --> model
    player --> common

    pReg --> pApi
    pPeli --> pApi
    pPeli --> network

    parser --> model
    source --> database
    source --> network
    source --> parser

    testing -.-> domain
    testing -.-> model
```

Lectura del flujo: las apps componen features; las features consumen contratos de `core:domain` y
UI compartida; `core:data` implementa esos contratos y conecta red, base de datos, proveedores e IPTV.
Las líneas discontinuas son módulos de test que no entran en producción.

## Reglas de dependencia

| Desde | Puede depender de | Prohibido |
|---|---|---|
| `app-mobile`, `app-tv` | `feature:*`, `core:*`, `data:*` (solo wiring/DI) | lógica de negocio propia |
| `feature:*` | `core:model`, `core:domain`, `core:ui`, `core:designsystem`, `core:player` | otra `feature`, `core:data` |
| `core:data` | `core:domain`, `core:network`, `core:database`, `data:providers:*`, `data:iptv:*` | `feature:*`, `app-*` |
| `core:domain`, `core:model`, `core:common` | Kotlin/JVM puro, sin Android | Retrofit, Room, Media3, Compose |
| `data:providers:*`, `data:iptv:*` | `core:model`, `core:common`, `core:network`, `core:database` | `feature:*`, `core:data` |
| `core:ui` | `core:designsystem`, Coil | datos, red, repositorios |
| `core:designsystem` | solo Compose | datos, red, repositorios, otros `core:*` |
| `core:player` | `core:model`, `core:common`, Media3 | UI de pantallas |

**Ciclos:** prohibidos. `core:data` es el único punto que conoce a la vez repositorios y proveedores.

### Fin de la excepción de `feature:livetv`

`IptvRepository` ya existe en `core:domain` e `IptvRepositoryImpl` vive en `core:data`, así que
`feature:livetv` solo consume el contrato. La dependencia directa de `data:iptv/*` quedó eliminada.

### TV en vivo y listas abiertas

El flujo es: Ajustes → catálogo `core:model.RecommendedPlaylists` (o URL manual) → `PlaylistSource`
en Room → `IptvRepository.refresh()` descarga y parsea en streaming → canales en Room →
`LiveTvViewModel` agrupa por `group-title` y reproduce con `core:player`. Nada se importa sin pulsar
«Agregar». Al primer arranque, `ProviderBootstrap` siembra `iptv-org:mx` (máximo 120 señales HLS)
solo si esa fuente no existe todavía, para que TV en vivo tenga contenido sin configuración.

## Capa de presentación

Cada feature expone un `UiState` inmutable y un `@HiltViewModel` en `presentation/common`, con
`StateFlow` y `SharingStarted.WhileSubscribed(5_000)`:

| Feature | ViewModel | Estado |
|---|---|---|
| `home` | `HomeViewModel` | catálogo, hero (≤5), continuar viendo |
| `search` | `SearchViewModel` | `Idle`/`Loading`/`Empty`/`Success`/`Error` con debounce 350 ms |
| `detail` | `DetailViewModel` | detalle, temporada, favorito, resolución de fuentes |
| `player` | `PlayerViewModel` | progreso periódico y cambio de fuente |
| `livetv` | `LiveTvViewModel` | grupos, filtro y zapping |
| `favorites` | `FavoritesViewModel` | «Mi lista» en tiempo real |
| `history` | `HistoryViewModel` | historial y limpieza |
| `settings` | `SettingsViewModel` | fuentes M3U, PIN de «Explorar» y URL de `peliapi` |

Cada feature separa cuerpo y variante: `presentation/common` contiene el `UiState`, el ViewModel y
los composables de contenido compartidos; `presentation/mobile` y `presentation/tv` solo aportan la
pantalla, el espaciado y el foco inicial. `detail`, `player` y `livetv` tienen dos layouts
distintos; `home`, `search`, `favorites`, `history` y `settings` reutilizan el mismo cuerpo.

## Pantallas y rutas de navegación

Las dos apps mantienen su propio `NavHost` (no hay grafo compartido) pero usan los mismos patrones
de ruta en `HavenRoutes`, definidos una vez por app porque no existe un módulo de navegación común.

| Ruta | Pantalla | Argumentos |
|---|---|---|
| `home` | Inicio: hero (≤5) + filas + continuar viendo | — |
| `search` | Buscador con rejilla de resultados | — |
| `livetv` | TV en vivo: pestañas de categoría, canales y zapping | — |
| `library` | «Mi lista» + historial (conmutador en la app) | — |
| `settings` | Ajustes: fuentes M3U recomendadas o propias, «Explorar» + PIN, URL de `peliapi` | — |
| `explore` | Reservado para contenido para adultos (oculto por defecto) | — |
| `detail/{mediaId}` | Detalle: póster, metadatos, Play, temporadas y episodios | `mediaId` |
| `player/{mediaId}?episodeId={episodeId}&title={title}` | Reproductor nativo Media3 | `mediaId`, `episodeId?`, `title?` |

- **Identificadores de medios:** `tipo:slug` para una obra y `tipo:slug:sX:eY` para un episodio.
  Los argumentos se codifican con `Uri.encode` al navegar y el player omite `episodeId`/`title`
  vacíos, de modo que `SavedStateHandle` los recibe como `null`.
- **Reproducir desde detalle:** navega directo al player; el player vuelve a resolver la fuente. En
  series se pasa el primer episodio de la temporada seleccionada.
- **«Mi lista» e historial:** son dos features independientes; la app las agrupa bajo `library` con
  un conmutador. Las acciones (quitar, borrar historial) viven fuera de la tarjeta enfocable.
- **`explore`:** el destino solo se añade al menú cuando `SettingsRepository.exploreEnabled` es
  `true`; si se desactiva, la ruta deja de ofrecerse y no aparece en recomendaciones.

## Reproductor

`feature:player` no depende de Hilt más allá de su ViewModel: obtiene el controlador compartido con
`rememberHavenPlayerController()`, un `@EntryPoint` de `core:player` (`HavenPlayerEntryPoint`). Por
eso la feature no necesita `core:data` ni conoce ExoPlayer directamente.

- Controles propios en Compose; cero WebView y cero ventanas emergentes.
- Móvil: los controles se ocultan a los 4 s y se alternan con un toque.
- TV: controles siempre visibles, foco inicial en «Reproducir», navegación por D-Pad.
- Selector de calidad basado en `StreamSource.quality`; al cambiar de fuente se conserva la posición.
- El progreso se guarda periódicamente para «Continuar viendo».
- **Pistas reales:** `HavenTrackSelector` lee `Tracks` de Media3 y expone resoluciones hasta 2160p
  (4K), idiomas de audio y subtítulos solo cuando existen variantes reales. Además calcula
  `audioLanguageCount` y `maxVideoHeightPx`, que la UI usa para avisar «N idiomas» y «4K».
- **Reconfiguración visible:** cambiar resolución o idioma activa `PlayerState.isReconfiguring`
  durante ~1 s (900 ms audio / 1.4 s video) o hasta que el player vuelve a `READY`; la UI muestra
  «Cargando nueva configuración» y lo repite dentro del panel de ajustes.
- **Preferencia por título:** `TitlePlaybackOverride` (`core:model`) guarda idioma y calidad máxima
  contra el `mediaId` del contenedor (película/serie/anime), no del episodio. Se persiste en
  `SettingsRepository.titlePlaybackOverrides` (SharedPreferences con prefijo `title_playback:`)
  y `PlaybackPreferences.withTitleOverride()` la aplica al abrir cualquier episodio; el override
  siempre gana sobre el idioma global por tipo y la calidad global.
- El aviso de configuración solo ofrece guardar cuando el usuario cambió algo manualmente en la
  sesión; si no, no se escribe nada y se conservan las preferencias globales.

## Inventario de módulos

| Módulo | Tipo | Responsabilidad |
|---|---|---|
| `app-mobile` | App Android | Entrada móvil, navegación, tema y Hilt |
| `app-tv` | App Android TV | Entrada TV, navegación D-pad, tema y Hilt |
| `core:common` | JVM | Dispatchers, `Result`, utilidades |
| `core:model` | JVM | Modelos de dominio |
| `core:domain` | JVM | Repositorios (interfaces) y casos de uso |
| `core:network` | Android | OkHttp/Retrofit, DTOs, errores |
| `core:database` | Android | Room 3: catálogo, IPTV, favoritos |
| `core:data` | Android | Implementaciones, mappers y DI |
| `core:designsystem` | Android + Compose | Tokens, tema, tipografía y primitivas |
| `core:ui` | Android + Compose | Componentes y scaffolds compartidos |
| `core:player` | Android | Media3, HLS/TS, `PlayerSurface`, reconexión |
| `core:testing` | JVM | Fakes, fixtures y reglas de test |
| `data:providers:api` | JVM | Contrato `ContentProvider` y errores |
| `data:providers:registry` | JVM | Prioridad, activación y fallback |
| `data:providers:peliapi` | Android | Proveedor inicial de pruebas sobre `peliapi/` |
| `data:iptv:parser` | JVM | Parser M3U/M3U8 por streaming |
| `data:iptv:source` | Android | Fuentes, refresco y caché |
| `feature:*` | Android + Compose | Presentación por caso de uso |

## Cómo se añade un proveedor VOD

1. Analizar la fuente con las skills de scraping antes de integrarla.
2. Crear `data/providers/<nombre>` y registrarlo en `settings.gradle.kts`.
3. Implementar `ContentProvider` de `data:providers:api`.
4. Resolver cada enlace a la URL directa del stream; nunca WebView.
5. Añadir su binding Hilt en `core:data`.
6. Declarar prioridad por defecto en `data:providers:registry`.
7. No modificar features: consumen `core:domain`.

El registro recibe `Set<ContentProvider>`; un proveedor ausente del build no se registra.
Desactivar un proveedor es configuración, no borrado de código.

## Mobile y TV

Cada feature concentra su presentación en `presentation/{common,mobile,tv}`:

- `common`: estado, acciones y lógica de presentación compartida, más el cuerpo de pantalla cuando
  móvil y TV solo cambian medidas.
- `mobile`: pantallas con `androidx.compose.material3`.
- `tv`: pantallas con los mismos componentes de `core:ui`, `HavenSpacing.Tv`, foco inicial
  explícito y restauración de foco tras cada navegación.

Las apps eligen qué variante componer. Ver `docs/adr/0002-mobile-tv-en-la-misma-feature.md`.

### Shell móvil

`HavenMobileApp` usa `Scaffold` + `NavigationBar` con Inicio · Buscar · TV en vivo · Mi lista ·
Ajustes, más «Explorar» solo cuando está habilitado. La actividad es `@AndroidEntryPoint`, aplica
edge-to-edge y fija fondo `HavenColors.BgPrimary`. `MainActivity` no contiene lógica de negocio: solo
compone el tema y el shell.

### Shell de TV

`HavenTvApp` dibuja el contenido a pantalla completa y encima un **riel lateral overlay** de 72 dp
colapsado (232 dp expandido) con los mismos destinos. El contenido reserva solo el ancho colapsado,
así que el riel nunca empuja la composición ni provoca recargas.

- El riel se expande cuando recibe foco y se colapsa cuando lo pierde; **no se anima el ancho**
  (solo `alpha`/`transform` están permitidos), cambia de medida en un frame.
- Al elegir un destino se limpia el foco del riel y se mueve el foco a la derecha, hacia la primera
  pieza enfocable del contenido, tras dos frames (el riel debe medirse primero).
- El reproductor es la única excepción: ocupa la pantalla completa y el riel se oculta.

**Reglas de Atrás**, en este orden:

1. En el reproductor → vuelve al contenido anterior.
2. Riel enfocado en un destino raíz → diálogo de confirmación para salir.
3. Riel enfocado en una pantalla profunda → vuelve al contenido anterior.
4. Contenido en un destino raíz → lleva el foco al riel (abre el menú sin robarlo).
5. Cualquier otra pantalla → vuelve atrás.

El diálogo de salida y el PIN de «Explorar» usan `Dialog` de Compose (con trampa de foco y cierre
con Atrás), para no añadir `activity-compose` a las features.

## Diseño y navegación

- Estilo flat: superficies sólidas, sin sombras ni blur; animaciones solo de `alpha` y `transform`.
- Foco D-Pad: borde de color + escala ~1.05×.
- Tipografía única: **Atkinson Hyperlegible** (400/700), declarada como token en `core:designsystem`.
- Paleta y reglas en `core/designsystem/README.md`; decisión en `docs/adr/0004-estilo-visual-y-navegacion.md`.
- TV: `HavenTheme(spacing = HavenSpacing.Tv)` aporta 48 dp de margen lateral contra overscan.
- Los colores viven como tokens en `core:designsystem`; las pantallas no usan literales.

## Configuración en tiempo de ejecución

- `SettingsRepository.peliapiBaseUrl` guarda la URL de `peliapi`; `PeliapiConfig` la expone como
  `Flow` y `ProviderBootstrap` vuelve a registrar el proveedor cuando cambia, sin recompilar.
- En `debug` el valor por defecto es `http://10.0.2.2:3000` (el host visto desde el emulador) y los
  manifiestos `src/debug/AndroidManifest.xml` permiten tráfico en claro. En `release` no hay URL por
  defecto ni tráfico en claro.
- Ambas apps llaman a `providerBootstrap.start()` en `Application.onCreate()`; sin URL el registro
  queda vacío y la app arranca igual, mostrando el error en las pantallas.

## Tamaño del APK

Regla del proyecto: la app no debe superar los **50 MB** (máximo absoluto 100 MB).

- `release` activa `isMinifyEnabled = true` y `isShrinkResources = true` (R8) desde
  `AndroidApplicationConventionPlugin`; cada app tiene su `proguard-rules.pro` para reglas extra.
- Solo VectorDrawables, dos pesos tipográficos y ninguna librería nativa pesada (FFmpeg, Chromium,
  Python) — Media3 y Coil cubren reproducción e imágenes.
- El tamaño se mide con `./gradlew :app-mobile:assembleRelease` y
  `:app-tv:assembleRelease` antes de cada entrega.
