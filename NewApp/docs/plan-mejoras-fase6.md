# Plan de Mejoras Fase 6 — TV en Vivo, Pantalla Completa en Vivo, Buscador sin Duplicados con Filtros Avanzados y Precisión de Contenido (`NewApp` + `peliapi`)

> **Propósito de este documento**: Quedar guardado dentro de la carpeta del proyecto (`NewApp/docs/plan-mejoras-fase6.md`) para continuar la implementación en cualquier máquina sin perder el diagnóstico ni la arquitectura.

---

## 1. TV en Vivo: Categorías Limpias, Recuperación de Canales y Pantalla Completa

### 1.1 Problema actual
1. **Subdivisiones repetidas de categorías**: Las listas M3U externas (`iptv-org`, `FreeCastHub`, `LegalFreeIPTV`) traen `group-title` en distintos idiomas o combinados (`Entertainment`, `Entretenimiento`, `General`, `Entertainment;News`, `Movies`, `Cine`), generando múltiples pestañas para lo mismo.
2. **Canales que antes salían y dejaron de aparecer**:
   - En `M3uParser.kt`, el ID se genera como `tvgId ?: "$name-${url.hashCode()}"`. Muchos canales comparten el mismo `tvg-id` (o `tvg-id=""`), provocando que al hacer `upsert` en Room unos canales sobrescriban a otros de la misma fuente.
   - En `ProviderBootstrap.kt`, el filtro o recorte `.take(N)` por lista y la falta de prioridad a los canales verificados pueden ocultar canales estables.
3. **Falta de Pantalla Completa en TV en Vivo**: En móvil, `LivePlayerSurface` está fijo en `16:9` vertical sin botón de expandir a pantalla completa horizontal (`⛶`) como ya tienen Películas, Series y Anime.

### 1.2 Solución técnica a implementar
- **`ChannelCategoryNormalizer.kt` (`core/data` o `data/iptv/parser`)**:
  - Mapear cualquier `group-title` crudo a **8 categorías canónicas únicas**:
    1. `México / TV Abierta`
    2. `Entretenimiento`
    3. `Cine y Series`
    4. `Deportes`
    5. `Noticias`
    6. `Anime`
    7. `Infantil`
    8. `Música`
  - Ninguna lista externa podrá crear subdivisiones duplicadas (`Entertainment`, `General`, `Variedades` → todas convergen en `Entretenimiento`).
- **Preservación de todos los canales sin colisiones (`M3uParser.kt` & `EntityMappers.kt`)**:
  - Cambiar la clave primaria de `ChannelEntity` en `EntityMappers.channel()` a `"$sourceId:${url.trim().hashCode()}"` para que dos canales con el mismo `tvg-id` pero distinto stream jamás se sobrescriban.
  - Garantizar que los canales base de `peliapi:tv` (Pluto TV Anime, RTVE 24h, Red Bull TV, Milenio TV, France 24, etc.) se mantengan siempre al inicio de su categoría y nunca sean reemplazados por listas remotas.
- **Pantalla Completa en `LiveTvScreen.kt` (Móvil)**:
  - Agregar estado `isFullscreen` en `mobile/LiveTvScreen.kt` con el mismo comportamiento que `PlayerScreen`:
    - Botón `⛶` / `⤢` (`ic_haven_fullscreen` / `ic_haven_fullscreen_exit`) sobre `LivePlayerSurface`.
    - Al expandir: rotación a `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, ocultación de barras del sistema (`WindowInsetsCompat.Type.systemBars()`), ocultación de la barra inferior de navegación y controles flotantes para cambiar de canal (`Anterior` / `Siguiente`) sin salir de pantalla completa.

---

## 2. Buscador: Cero Resultados Duplicados y Sección Completa de Filtros

### 2.1 Problema actual
1. **Resultados repetidos**: `/api/v1/search` en `peliapi` consulta 6 proveedores en paralelo (`repelishd`, `pelisplus`, `poseidon`, `seriesflix`, `cuevana3`, `animeyt`) y devuelve todas las coincidencias crudas. Por eso un mismo título aparece repetido 3 a 5 veces en la cuadrícula.
2. **Filtros limitados**: Actualmente los chips solo filtran sobre los resultados ya devueltos por texto, pero falta una **sección/panel de filtros** que permita filtrar por **Género completo, Año/Fecha, Tipo y Orden** e incluso explorar por filtro sin escribir texto.

### 2.2 Solución técnica a implementar
- **Deduplicación inteligente en `PeliapiProvider.search()` y `getHomeCatalog()`**:
  - Normalizar cada resultado por clave canónica: `canonicalKey = "${type}:${normalizeTitle(cleanTitle)}"` (quitando acentos, signos, años entre paréntesis y etiquetas de idioma).
  - Si un título aparece en varios proveedores, **mostrar una sola tarjeta en la UI** (eligiendo la que tenga mejor póster, año y calificación) y guardar los IDs de los demás proveedores como fuentes secundarias automáticas.
- **Panel de Filtros dedicados en `SearchScreen` / `SearchContent.kt`**:
  - Botón **`Filtros`** junto a la barra de búsqueda que despliega una sección estructurada:
    - **Tipo**: `Todos`, `Películas`, `Series`, `Anime`.
    - **Género**: `Acción`, `Aventura`, `Animación`, `Comedia`, `Crimen`, `Documental`, `Drama`, `Fantasía`, `Misterio`, `Romance`, `Ciencia Ficción`, `Terror`, `Thriller` (conectado también a `/api/v1/catalog?type=...&genre=...` cuando el usuario filtra sin texto).
    - **Año / Época**: `2026`, `2025`, `2024`, `2023`, `2020-2022`, `2010-2019`, `Clásicos`.
    - **Ordenar por**: `Relevancia`, `Mejor calificación`, `Más recientes`.

---

## 3. Precisión de Reproducción: Garantizar que Cargue el Contenido Real

### 3.1 Problema actual
Al reproducir ciertos títulos, el reproductor carga una película o serie distinta a la seleccionada.
- **Causa raíz 1 (`peliapi` — `content.routes.js` y scrapers)**:
  - En `/api/v1/info/*` y `/api/v1/preflight`, cuando el proveedor primario falla, la cascada (`cascadeProviders`) o `findCuevanaEpisodeServers` busca en otro proveedor y toma el primer resultado cuyo título "se parezca" (`includes`), o mezcla slugs de `movie` con `series`.
- **Causa raíz 2 (`NewApp` — `PeliapiProvider.crossProviderFallbackStreams`)**:
  - El fallback tomaba los primeros 3 resultados de `api.search(queryTitle)` sin validar que el título normalizado, el tipo (`MOVIE` vs `SERIES`/`ANIME`) y el año coincidieran exactamente con la obra original.

### 3.2 Solución técnica a implementar
- **En `NewApp` (`PeliapiProvider.kt`)**:
  - Añadir `isStrictMatch(targetTitle, targetType, targetYear, candidate)`:
    1. `candidate.type.toMediaType() == targetType` (nunca cruzar una película con una serie o anime).
    2. `normalizeForMatch(cleanTitle(candidate.title)) == normalizeForMatch(targetTitle)` (coincidencia exacta del título limpio; o si incluye año, que el año coincida).
  - Si ningún candidato de otro proveedor cumple `isStrictMatch`, **no reproducir un video aleatorio**; intentar el siguiente servidor del proveedor original o mostrar error claro de servidor caído.
- **En `peliapi` (`src/routes/content.routes.js`, `pelisplus.service.js`, `cuevana.service.js`, `poseidon.service.js`, `seriesflix.service.js`)**:
  - Validar en `/api/v1/preflight` y `/api/v1/info/*` que el `type` solicitado (`movie`, `series`, `anime`) se respete en cada proveedor de la cascada.
  - En `findCuevanaEpisodeServers` y cascadas de `/preflight`: exigir coincidencia exacta de `normalizedTitle` y de `type` antes de devolver servidores de respaldo.

---

## 4. Pantalla de Inicio: Contenidos Más Recientes, «Más Series / Películas / Anime» Funcional y Catálogo Profundo

### 4.1 Problema actual
1. **Inicio estático o con pocos elementos**: `/api/v1/catalog` en `peliapi` solo consulta la página 1 de un único proveedor (`pelisplus`), por lo que:
   - No siempre prioriza los **estrenos y contenidos más recientes** de todos los proveedores.
   - Al separar el `Top 10`, la fila **«Más en Series» / «Más en Películas» / «Más en Anime»** queda con muy pocos ítems (o vacía si la página 1 solo trajo ~10–15 elementos) y no carga más páginas.
2. **Falta de profundidad de catálogo (etapa prematura)**: No hay paginación continua (*infinite scroll* o botón *"Ver todo"*) ni agregación multi-proveedor en el catálogo de Inicio.

### 4.2 Solución técnica a implementar
- **Agregación Multi-Proveedor y Prioridad a Contenidos Más Recientes (`peliapi` + `PeliapiProvider`)**:
  - En `peliapi` (`GET /api/v1/catalog`): combinar en paralelo los estrenos / recientes de `pelisplus`, `poseidon`, `seriesflix`, `repelishd`, `cuevana3` y `animeyt`, ordenando primero los **más recientes (año actual / últimos episodios agregados)**.
  - En `NewApp` (`PeliapiProvider.getHomeCatalog`): consultar páginas `1` y `2` por tipo y construir secciones dedicadas:
    1. **Hero**: los 5 estrenos más recientes con mejor portada/backdrop.
    2. **Recién agregados / Estrenos** (Películas, Series y Anime nuevos).
    3. **Top 10 Películas / Top 10 Series / Top 10 Anime**.
    4. **Más en Series / Más en Películas / Más en Anime** con **catálogo amplio (30–50+ títulos deduplicados)** y carga de más páginas al desplazarse (*paginación real*) o pantalla **"Ver todo"** por categoría.

---

## 5. Guía Rápida para Correr en Otra Máquina

Ningún archivo de `NewApp` ni `peliapi` depende de rutas absolutas de esta PC:
1. **Iniciar el backend (`peliapi`)**:
   ```bash
   cd c:\Importante\AkashiVerse\peliapi
   npm install
   node src/server.js
   ```
2. **Conectar dispositivo Android y redirigir puerto de red**:
   ```bash
   adb reverse tcp:5555 tcp:5555
   ```
3. **Compilar y desplegar `NewApp`**:
   ```bash
   cd c:\Importante\AkashiVerse\NewApp
   .\gradlew.bat assembleDebug
   adb install -r app-mobile\build\outputs\apk\debug\app-mobile-debug.apk
   ```

---

## 6. Estado de Implementación y Verificación (Fase 6 Completada)

| Área / Requerimiento | Archivos Modificados | Estado |
|---|---|---|
| **TV en Vivo: Categorías canónicas** | `ChannelCategoryNormalizer.kt`, `IptvDao.kt`, `IptvRepositoryImpl.kt` | ✅ **Completado**: 8 categorías canónicas limpias (`GENERAL`, `NOTICIAS`, `DEPORTES`, `PELICULAS`, `SERIES`, `ANIME`, `INFANTIL`, `MUSICA`). Cero duplicación/fragmentación de pestañas. |
| **TV en Vivo: Preservación de canales** | `EntityMappers.kt`, `IptvDao.kt` | ✅ **Completado**: ID único con hash de URL (`$sourceId:${baseId}_$urlHash`) para que ningún canal se sobrescriba. Prioridad `peliapi:tv`. |
| **TV en Vivo: Pantalla completa móvil** | `mobile/LiveTvScreen.kt`, `LiveTvComponents.kt` | ✅ **Completado**: Botón `⛶`, rotación horizontal, insets inmersivos, cambio de canal directo y BackHandler. |
| **Reproductor Móvil: Pantalla completa sin cortes** | `mobile/PlayerScreen.kt` | ✅ **Completado**: Se corrigió el DisposableEffect para que al rotar a horizontal y activar pantalla completa el reproductor no se reinicie a `0:00` ni detenga la reproducción. |
| **Reproductor: Indicador visible de cambio de resolución** | `HavenPlayerController.kt`, `PlayerContent.kt` | ✅ **Completado**: Enforce de `isReconfiguring = true` durante el settle del cambio de calidad, mostrando el banner `"Cargando nueva resolución..."` de forma clara. |
| **Detalle/Sinopsis: Portadas y backdrops completos** | `mobile/DetailScreen.kt`, `tv/DetailScreen.kt` | ✅ **Completado**: Fallback dual `posterUrl ?: backdropUrl` para que las portadas siempre carguen y nunca queden vacías. |
| **Buscador: Cero duplicados** | `content.routes.js`, `PeliapiProvider.kt` | ✅ **Completado**: Deduplicación por clave canónica `${type}:${normalizedTitle}` tanto en backend como en cliente. |
| **Buscador: Panel de Filtros estructurado** | `SearchContent.kt`, `SearchViewModel.kt` | ✅ **Completado**: Barra de filtros en 3 filas (Tipo, Género y Año + Reset) disponible en estados Idle y Success. |
| **Precisión de contenido en reproducción** | `PeliapiProvider.kt`, `content.routes.js` | ✅ **Completado**: Validación estricta de `MediaType` y coincidencia exacta de título normalizado en fallbacks entre proveedores. |
| **Inicio: Estrenos y Catálogo Profundo** | `PeliapiProvider.kt`, `HomeViewModel.kt`, `HomeContent.kt` | ✅ **Completado**: Consulta multi-página (págs 1 + 2), hero con estrenos más recientes, carril *"Recién agregados · Estrenos"* y catálogo profundo de 30-40+ ítems en *"Más en Series / Películas / Anime"*. |
| **Compilación y Tests Unitarios** | Suite completa `:NewApp` | ✅ **Completado**: `BUILD SUCCESSFUL`, `testDebugUnitTest` 100% pasando sin regresiones. |


1. **Requisitos en la otra máquina**:
   - **Node.js 18+** (para `peliapi`).
   - **Android Studio / JDK 17+** y **Android SDK (API 35)** (Gradle Wrapper `9.5.0` ya va incluido en `NewApp/gradle/wrapper`).
2. **Encender `peliapi`**:
   ```powershell
   cd peliapi
   npm install
   npm start
   ```
   *(Escucha en `http://127.0.0.1:5555` según `peliapi/.env`).*
3. **Compilar e instalar `NewApp` en móvil por USB**:
   ```powershell
   cd NewApp
   adb reverse tcp:5555 tcp:5555
   .\gradlew.bat :app-mobile:installDebug
   ```
   *(O si se usa por Wi-Fi sin cable USB, poner `PELIAPI_URL=http://<IP_LOCAL_DE_LA_OTRA_PC>:5555` en `NewApp/.env`).*

---

## 7. Expansión Masiva de Canales en Vivo (Fuentes de `proveedores_nuevas_opciones.txt`)

Siguiendo la instrucción explícita del usuario de **usar todos los proveedores y fuentes funcionales**, se programa la integración de la totalidad de fuentes de canales en vivo especificadas:

### 7.1 Fuentes de Televisión Abierta y Cable (México / Latam)
1. **`https://www.cxtvenvivo.com/` (CX TV en Vivo)**:
   - Agrupa canales de TV abierta y cable de México, Colombia, Argentina, Chile y España.
   - Extracción de enlaces directos `.m3u8` a nivel de scraper/backend en `peliapi/src/services/tv-scrapers/cxtv.service.js`.
   - Incorpora canales nacionales y locales con logos y clasificación automática en la categoría `México / TV Abierta`.
2. **`https://mxplus.tv/` y `https://mxplus.tv/television` (MX Plus TV Pública)**:
   - Plataforma oficial de transmisión digital de los medios públicos de México (Canal Once, Canal 22, TV UNAM, Canal Catorce, Aprende TV, etc.).
   - Canales 100% legales, estables, en alta definición HLS directa sin geo-bloqueo severo para territorio nacional.
3. **`https://www.canalesdemexicoenvivo.com/`**:
   - Agregador especializado de la televisión mexicana en tiempo real (Las Estrellas, Azteca Uno, Azteca 7, Canal 5, Imagen TV, Foro TV, ADN 40, Multimedios).
   - Extracción y mapeo a streams HLS limpios en `core:data` / `peliapi:tv`.
4. **`https://envivo.tvazteca.com/` (TV Azteca Oficial)**:
   - Señales en vivo oficiales de Azteca Uno, Azteca 7, ADN 40 y Azteca Deportes.
5. **Listas comunitarias validadas (IPTV-Org, FreeCastHub, Nexonic, Legal Free IPTV)**:
   - Mantener las listas ya conectadas filtradas por `ChannelCategoryNormalizer` para complementar con canales temáticos internacionales.

### 7.2 Fuentes de Deportes en Vivo (Fútbol y Eventos)
1. **`https://futbolvivo.tv/`**:
   - Agenda diaria de transmisiones de fútbol latinoamericano e internacional (Liga MX, Conmebol, UEFA, Concacaf).
   - Generación de agenda dinámica en la sección **Deportes**.
2. **`https://futbollibre.wtf/`**:
   - Señales de respaldo para eventos deportivos de alta demanda cuando una señal sature o falle.
3. **`https://rojadirectago.org/`**:
   - Sección dedicada de **canales deportivos en vivo 24/7** (ESPN, Fox Sports, TUDN, TyC Sports, DSports, etc.) y eventos de fútbol en tiempo real.
   - Extracción de enlaces directos a stream nativo para reproducir sin popups ni WebViews.
4. **`https://www.youtube.com/@Layvtime`**:
   - Canal oficial con transmisiones en vivo licenciadas de eventos deportivos; extracción de stream HLS nativo sin incrustar el reproductor web de YouTube.

### 7.3 Canales FAST Temáticos (24/7)
1. **`https://watch.plex.tv/es/live-tv` (Plex Live TV)**:
   - Canales FAST temáticos en español (cine de acción, terror, documentales, anime, series retro, noticias).
2. **`https://pluto.tv/latam/home/` (Pluto TV Latam)**:
   - Canales temáticos lineales 24/7 (Pluto TV Anime, Pluto TV Cine, South Park, Naruto, Curiosidad, etc.) con streams directos estables en HLS.

---

## 8. Estrategia Multi-Proveedor Total (Películas, Series, Anime y Sección Adultos)

Tal como se definió: **no limitarse a un solo proveedor; implementar y agregar todos los que sean funcionales**, resolviendo siempre a stream nativo (.m3u8 / .mp4 / DASH) sin WebViews ni anuncios emergentes.

### 8.1 Proveedores de Cine y Series
- `https://seriesflixhd.ws/` (Series y temporadas completas en audio latino/castellano/subtitulado).
- `https://www.pelisplushd.la/` (Catálogo general de películas y estrenos).
- `https://www.poseidonhd2.co/` (Películas en calidad HD/Full HD con reproductores rápidos).
- `https://cinefiliamalversaminiseries.blogspot.com/` (Miniseries de nicho, cine clásico y de autor).
- `https://lamovie.org/` (Cine latino y europeo).
- `https://sololatino.net/` (Series y películas exclusivamente en español latino neutro).
- `https://fuegocine.com/` (Estrenos taquilleros y sagas completas).
- `https://pelisgo.online/` (Películas ligeras con servidores rápidos).
- `https://pelisflix1.guru/` (Catálogo alternativo de series y películas).

### 8.2 Proveedores de Anime
- `https://kissanime.com.cv/` (Opciones subtituladas y temporadas completas).
- `https://animegratis.net/` (Anime en audio latino y subtitulado).
- `https://wwv.veranimes.net/` (Estrenos de temporada de emisión semanal).
- `https://animeflv.or.at/` (Catálogo histórico y episodios recientes).
- `https://animeyt.cc/` (Reproducción fluida con servidores Fembed/Streamwish/Doodstream).
- `https://tioanime.com/` (Estrenos en alta velocidad).
- `https://animed23.com/` (Películas y OVAs de anime).

### 8.3 Proveedores para Sección Adultos («Explorar» — Opcional y con PIN)
- `https://es.pornhub.com/`
- `https://www.xvideos.es/`
- `https://www.javxxxporn.com/`
- `https://www.superporn.com/es`
- `https://www.javxxx.me/`
- `https://javenspanish.com/`
*(Aislados en el módulo `feature:explore` y `data:providers:explore`, ocultos por defecto y desbloqueados únicamente en Ajustes mediante PIN seguro con salt SHA-256).*

---

## 9. Alineación Estratégica con `analisis-brechas-streaming.md` para Nivel Comercial

Para que HAVEN alcance el nivel comercial y de madurez planteado en `analisis-brechas-streaming.md`, la integración de estos nuevos proveedores y canales se ejecutará bajo los siguientes pilares:

### 9.1 P0 — Resiliencia de Reproducción en Hardware Objetivo (Xiaomi MiTV-MOOR6 / API 30)
- **100% Nativo Media3**: Ningún proveedor nuevo usará WebView. Se utilizarán scrapers en `peliapi` o extractores Kotlin que extraigan la URL `.m3u8` / `.mp4` directa.
- **Techo de memoria RAM**: Mantener el `DefaultLoadControl` con buffer de 2s a 10s y límite de 8 MB para evitar OOM (Out Of Memory) en televisores con 1.5–2 GB de RAM.
- **Manejo de Streams Caídos**: Fallback automático a los servidores secundarios del mismo título sin reproducir obras ajenas.

### 9.2 P1 — Experiencia de Navegación Android TV y Guía EPG
- **Foco D-Pad con Memoria**: Guardar la posición de scroll y el último elemento enfocado al navegar entre filas y volver del reproductor.
- **Guía de TV (EPG)**: Enriquecer los canales de `cxtvenvivo`, `mxplus.tv` y `canalesdemexicoenvivo` con información del programa actual y siguiente (*Now & Next*).
- **Catálogo Profundo y Paginación**: Pantalla dedicada *"Ver todo"* para cada categoría con scroll infinito que cargue páginas consecutivas sin truncar.

### 9.3 P2 — Calidad Adaptativa y Ajustes de Audio/Subtítulos por Perfil
- Detección automática de pistas de audio (Latino, Castellano, Japonés, Inglés) y subtítulos embebidos en streams multi-audio.
- Persistencia de preferencias independientes para Películas, Series y Anime como se definió en el menú de ajustes.

