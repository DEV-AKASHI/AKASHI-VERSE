# Prompt de relevo para continuar mejoras en HAVEN (TV + Móvil + Haven API)

Trabaja dentro del repositorio `c:\Importante\AkashiVerse` (app Android nativa **HAVEN** en `NewApp/` + backend Node **Haven API** en `haven-api/`, desplegado 24/7 en CachyOS `akashid@192.168.1.223` con llave `C:\Users\jobat\.ssh\id_lab`).

**Reglas obligatorias del proyecto (lee `AGENTS.md` y el final de `memoria.md` antes de tocar código):**
- Usa las skills obligatorias según el área: `impeccable` (UI/UX y paleta minimalista), `mobile-design-android`, `leanback-to-compose-tv-migration`, `android-tv-skill`, `claude-android-ninja`, `android-coil-compose`, y las skills de scraping (`scrape-plan`, `scrape`, `scrapy-extra`) antes de tocar/añadir proveedores.
- Sigue el flujo `superpowers`: diagnóstico con evidencia → plan → pruebas → verificación real.
- Mantén ambos APK `<= 50 MB` (`app-tv` en `release` con R8 + firma debug pesa ~7.36 MB; `app-mobile` debug ~28.4 MB).
- Nunca uses `adb reverse` como requisito de conexión ni hardcodees credenciales/secretos; conserva siempre los datos del usuario al instalar (`adb install --no-streaming -r`).
- Nunca evadas CAPTCHAs, protecciones anti-bot ni DRM. Reproducción VOD 100% nativa en Media3/ExoPlayer (única excepción autorizada: canales híbridos `openplayer.sbs` en TV en vivo dentro de `HavenHybridChannelWebView`).
- **Contexto actual vivo:**
  - CachyOS (`192.168.1.223`) corre `haven-api`, `haven-tunnel` (auto-descubierto vía GitHub Gist `fd46e3847cbcc092735113c7ccff87aa`) y `haven-pocketbase`.
  - Xiaomi TV de pruebas: `192.168.1.241:5555` (`MiTV_MOOR6` / `venom`, Android TV 11, 1.8 GB RAM, Mali GPU).
  - Móvil de pruebas: `0002015CK000787` (`A024`).

---

## Tareas a investigar, diseñar, implementar y verificar

### 1. Botones y foco D-Pad rotos en Android TV (reproductor y navegación)
- **«Saltar intro» (y aviso de «Siguiente episodio»):** actualmente en TV no se puede enfocar ni hacer clic manualmente con el mando (tampoco cuando aparece automáticamente durante la reproducción).
  - Audita `NewApp/feature/player/src/main/kotlin/com/akashiverse/feature/player/presentation/common/PlayerContent.kt` y `PlayerTimeline.kt`.
  - Cuando «Saltar intro» o «Siguiente episodio» aparezca en TV, debe poder recibir foco D-Pad de forma fiable (accesible con flechas y/o foco directo explícito cuando el overlay esté visible sin robar el control de Back/pausa), y ejecutar el salto/cambio inmediato al pulsar `OK`/`Enter`.
- **Botón «Regresar / Atrás» en pantalla (TV):** al hacer clic con el mando en el botón de regresar/cerrar de la barra superior del reproductor y de las pantallas de detalle/vista previa, no regresa a la pantalla anterior.
  - Verifica `PlayerContent.kt` (botón Atrás en `topBarFocus`), `ContentPreviewScreen.kt` (botón `X` y `BackHandler`), `DetailScreen.kt` (TV) y `HavenTvApp.kt`. Garantiza que tanto el botón en pantalla como la tecla física `Back` funcionen en todos los estados.

### 2. Rediseño minimalista unificado + paleta más ligera y sobria (TV y Móvil)
El usuario decidió llevar el **estilo minimalista y limpio a AMBAS versiones (TV y Móvil)** y cambiar a una **paleta menos pesada visualmente**:
- **Problema actual observado en TV:** superficies y paneles grandes todavía se perciben demasiado azulados/saturados (por ejemplo, el fondo azul brillante del panel de vista previa) y con cajas anidadas innecesarias.
- **Dirección visual requerida (aplica `impeccable` + `core/designsystem`):**
  - Fondo principal negro carbón / grafito profundo neutro (ej. `#0B0D11` / `#101318`) y superficies neutras limpias (`#151921`, `#1D232E`) con bordes muy sutiles (`#272E3B`), eliminando el tinte azul pesado de paneles grandes y el aspecto recargado de cristal líquido tanto en **TV** como en **Móvil**.
  - Reservar el acento cian HAVEN (`#06B6D4` / `#00E5FF`) **exclusivamente** para el CTA principal, el ítem activo y el borde de foco D-Pad (`2 dp`), manteniendo contraste WCAG ≥ 4.5:1 (`#F8FAFC` texto principal, `#9CA3AF` secundario) y cero gradientes pesados que consuman GPU en la Xiaomi TV de 1.8 GB RAM.
  - Hacer la versión TV todavía más minimalista y directa (menos elementos simultáneos, jerarquía tipográfica clara con Atkinson Hyperlegible, transiciones mínimas).
  - Todos los colores deben vivir como tokens en `NewApp/core/designsystem/src/main/kotlin/com/akashiverse/core/designsystem/theme/HavenColors.kt` (nunca literales en pantallas).

### 3. Corregir portadas partidas a la mitad en TV (y vista previa)
- **Problema observado en captura real (`ContentPreviewScreen` en Xiaomi TV):** cuando un título solo trae póster vertical (sin backdrop 16:9), el póster se dibuja pegado a la mitad derecha dejando un bloque azul/vacío en la mitad izquierda y cortando visualmente la tarjeta a la mitad.
- **Solución requerida:**
  - Audita `NewApp/feature/detail/src/main/kotlin/com/akashiverse/feature/detail/presentation/common/ContentPreviewScreen.kt`, `DetailScreen.kt` (TV y móvil), `HomeContent.kt` (`HeroSlide`) y `HavenPosterImage.kt`.
  - Cuando exista un **backdrop panorámico 16:9 real** (`backdropUrl` distinto al póster y horizontal), muéstralo a ancho completo con degradado oscuro limpio hacia la zona de texto.
  - Cuando **solo exista póster vertical** (`2:3`), NO lo estires ni lo pegues a media pantalla como fondo roto: usa una **composición minimalista limpia de 2 columnas** (póster vertical completo sin recortar en un marco 2:3 bien proporcionado a la izquierda o derecha + título, metadatos, sinopsis y botones con aire en la otra columna, sobre superficie neutra oscura).
  - Verifica también que las tarjetas de las cuadrículas (Películas, Series, Anime, 4K) muestren sus pósters completos con relación de aspecto coherente (`2:3`), sin deformaciones ni recortes raros.

### 4. Paginación / carga progresiva («Cargar más» + scroll infinito) en Películas, Series, Anime y secciones
- **Problema actual:** al abrir **Películas**, **Series**, **Anime** o cualquier **«Ver más ›»** (`HomeSectionScreen.kt`), solo se cargan ~20–30 títulos (página 1 en caché de Inicio) y no hay forma de seguir cargando más catálogo.
- **Solución requerida:**
  - Conecta `HomeSectionScreen` (o un `SectionCatalogViewModel` dedicado) con `CatalogRepository` / `PeliapiProvider` para solicitar páginas sucesivas (`page=1, 2, 3…`) a `GET /api/v1/content/recent?type=movie|series|anime&page=N` (y endpoints paginados correspondientes en `haven-api`, verificando que cada página realmente devuelva títulos nuevos y deduplicados).
  - Implementa **carga automática progresiva** al acercarse al final de la cuadrícula (`LazyVerticalGrid`) **más un botón «Cargar más»** al pie (enfocable con D-Pad en TV) con indicador discreto de carga y estado «No hay más resultados» cuando se agote la paginación.

### 5. Auditoría a fondo de «Contenido no disponible en este momento» (prioridad de producción)
- **Problema reportado:** pese a tener múltiples proveedores integrados (`poseidon`, `pelisplus`, `cuevana`, `cinecalidad`, `pelisflix`, `repelishd`, `seriesflix`, `plutotv`, `jkanime`, `tioanime`, `animegratis`, etc.), muchos títulos de películas, series y anime siguen fallando con *«Contenido no disponible en este momento»*.
- **Auditoría e intervención requerida (en `haven-api` y `NewApp`):**
  1. Toma una muestra real de al menos 15 títulos (5 películas, 5 series, 5 animes) del catálogo actual de `haven-api` y registra cuáles fallan en `/info`, `/servers` y `/preflight`, identificando la causa exacta (timeout, fallo de búsqueda por título/año en proveedor alternativo, host sin resolver, cabeceras `Referer`/`Origin`/`User-Agent`, o verificación demasiado estricta).
  2. Refuerza la orquestación de **fallback entre proveedores** en `haven-api/src/routes/content.routes.js` y `haven-api/src/services/` (p. ej. si el proveedor origen del slug devuelve 0 streams utilizables, buscar automáticamente por título limpio + tipo + año en el resto de proveedores sanos en paralelo con presupuesto controlado, sin mezclar títulos distintos ni remakes de otro año).
  3. Revisa y repara los resolvers de hosts que más estén fallando hoy (sin evadir CAPTCHAs/DRM), verificando con `stream-probe` que los enlaces devueltos reproducen realmente en Media3.
  4. Despliega los cambios probados en CachyOS (`haven-api`) con pruebas automatizadas (`node --test`) y mide la tasa de éxito real antes y después.

---

## Criterios de entrega y verificación
1. Ejecutar pruebas unitarias de `haven-api` (`node --test`) y de Android (`./gradlew :core:model:test :core:data:testDebugUnitTest :core:ui:testDebugUnitTest :feature:home:testDebugUnitTest :feature:detail:testDebugUnitTest :feature:livetv:testDebugUnitTest :feature:player:testDebugUnitTest`).
2. Compilar `:app-tv:assembleRelease` (R8, `<= 50 MB`) y `:app-mobile:assembleDebug` (`<= 50 MB`).
3. Verificar visualmente con capturas en la Xiaomi TV (`192.168.1.241:5555`) y móvil (si están conectados):
   - Nueva paleta minimalista neutra (sin paneles azulados pesados) en TV y móvil.
   - Portada completa en vista previa/detalle (sin partirse a la mitad).
   - Paginación cargando >60 títulos en Películas/Series/Anime.
   - Foco y clic funcional en **Saltar intro** y **Regresar/Atrás** en TV.
   - Tasa de éxito real en reproducción VOD medida sobre la muestra de 15 títulos.
4. Actualizar `memoria.md` al terminar con los resultados reales y limitaciones pendientes.
