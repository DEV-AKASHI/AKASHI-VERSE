# HAVEN — Análisis de brechas para una aplicación de streaming de nivel comercial

**Fecha del análisis:** 18 de noviembre de 2026  
**Alcance:** `NewApp` — aplicaciones nativas Android móvil y Android TV  
**Estado:** diagnóstico y hoja de ruta; no modifica código de producción

## 1. Conclusión ejecutiva

`NewApp` ya tiene una base técnica válida para continuar: dos aplicaciones nativas, arquitectura por capas y módulos, navegación separada para móvil y TV, Media3/ExoPlayer, Room, Retrofit, Coil, catálogo de proveedores, IPTV, ajustes de usuario, historial, favoritos y pruebas unitarias.

Sin embargo, todavía debe considerarse una **base funcional de primera versión**, no una aplicación con el nivel de madurez de Netflix, Max, Disney+ o servicios equivalentes. La diferencia principal no está en agregar más pantallas, sino en resolver de forma consistente:

1. descubrimiento de contenido con catálogos profundos, deduplicación y metadatos confiables;
2. reproducción resistente a fallos y validada en el hardware TV objetivo;
3. navegación D-Pad con memoria de foco y comportamiento nativo de Android TV;
4. Live TV con identidad de canales, guía, actualización y recuperación de errores;
5. calidad de release, observabilidad, localización y pruebas automatizadas de UI/performance.

La referencia visual y de producto para las próximas iteraciones debe ser:

```text
C:\Importante\AkashiVerse\.agents\DESIGN
```

Actualmente contiene `netflix-DESIGN.md`, `netflix.DESIGN2.md` y `hbo-max-design-md.md`. Estos documentos deben consultarse para estudiar jerarquía de contenido, composición de home, hero, filas, navegación, densidad, estados y patrones de interacción. **No deben copiarse literalmente sus colores, sombras, blur, tipografías ni decisiones de marca.** Las decisiones de HAVEN en `AGENTS.md`, los ADR de `NewApp` y `core:designsystem` tienen precedencia: Flat/Flat 2.0, fondo oscuro, acento cian, sin sombras ni blur, foco TV visible y rendimiento prioritario en el dispositivo objetivo.

## 2. Evidencia revisada

- `NewApp/README.md`.
- `NewApp/docs/arquitectura.md`.
- `NewApp/docs/convenciones.md`.
- `NewApp/docs/decisiones-pendientes.md`.
- `NewApp/docs/plan-mejoras-fase6.md`.
- `NewApp/docs/adr/0001-multimodulo-y-dos-apps.md`.
- `NewApp/docs/adr/0003-proveedores-e-iptv-aislados.md`.
- `NewApp/docs/adr/0004-estilo-visual-y-navegacion.md`.
- `NewApp/docs/adr/0005-haven-identidad-y-reproduccion-nativa.md`.
- Rutas y shells de `app-mobile` y `app-tv`.
- Módulos `core`, `data` y `feature`.
- Workflow `.github/workflows/newapp-ci.yml`.
- Componentes compartidos de `core:ui`, `core:player` y `core:designsystem`.
- Referencias visuales en `.agents/DESIGN`.

La documentación existente afirma que anteriormente se obtuvieron builds debug, builds release unsigned y 39 pruebas exitosas. En esta sesión se intentó repetir `testDebugUnitTest test`, pero el wrapper no pudo descargar Gradle 9.5 por una restricción de red del entorno. Por tanto, ese resultado anterior debe mantenerse como antecedente documentado, no como una verificación nueva de esta sesión.

## 3. Decisiones que deben conservarse

Estas decisiones están respaldadas por `AGENTS.md`, los ADR y la implementación existente:

### Producto y arquitectura

- El nombre visible es **HAVEN** y el repositorio conserva el nombre `AkashiVerse`.
- Deben existir aplicaciones nativas separadas para móvil y Android TV.
- La navegación de TV usa un riel lateral overlay; la de móvil usa barra inferior.
- Los proveedores deben estar aislados de las features y detrás de contratos de dominio.
- IPTV debe aceptar fuentes configurables por el usuario; no se deben incluir listas privadas ni credenciales en el repositorio.
- `Wiwi Xuper` permanece descartada y no debe recuperarse mediante ingeniería inversa.

### UI y rendimiento

- La identidad visual de HAVEN prevalece sobre cualquier referencia externa.
- No introducir sombras, glow, blur en tiempo real ni capas visuales costosas.
- El foco de TV debe comunicarse con borde sólido de acento y escala leve, sin depender del color como única señal.
- Las animaciones deben ser breves y limitarse principalmente a alpha y transform.
- Los colores, tipografía, espaciado, formas y estados deben centralizarse en `core:designsystem`.
- Atkinson Hyperlegible continúa siendo la familia tipográfica de móvil y TV, con sus pesos aprobados.
- El objetivo de tamaño del APK, R8 y `shrinkResources` sigue siendo una restricción de release.

### Reproducción

- La reproducción debe ser nativa con Media3/ExoPlayer.
- Los proveedores deben resolver una URL directa de stream cuando sea posible.
- No se deben usar WebViews para reproducir contenido ni ventanas emergentes de anuncios.
- Un fallback nunca debe reproducir un título distinto solo porque la búsqueda fue parecida.

## 4. Clasificación de las brechas

- **P0 — Bloqueante:** impide considerar la aplicación estable o publicable.
- **P1 — Crítica:** necesaria para una experiencia comparable a un producto comercial.
- **P2 — Importante:** eleva calidad, mantenimiento, accesibilidad o escalabilidad.
- **P3 — Evolutiva:** mejora posterior o dependiente de una decisión de producto.

La prioridad no indica que deba implementarse todo junto. Cada elemento requiere cambios pequeños, pruebas y verificación en la plataforma correspondiente.

## 5. Brechas prioritarias

### P0 — Validación real de reproducción y dispositivos

**Situación observada:** existe `core:player` con Media3, HLS, DASH, controles, calidades, audio, subtítulos, reanudación y cambio de fuente. La documentación todavía marca como pendiente la prueba en dispositivo/emulador real y la conexión con el `peliapi` local.

**Qué falta para nivel comercial:** comprobar que el mismo flujo funciona con red inestable, streams vencidos, redirecciones, codecs diferentes, audio alternativo, subtítulos, rotación/salida, suspensión de la app, reconexión y errores HTTP.

**Criterios de aceptación:**

- Un stream inválido muestra un error entendible y acciones de reintento/cambio de fuente.
- El reproductor no queda en pantalla negra ni bloquea el foco después de un error.
- Reanudar, pausar, buscar, cambiar audio/subtítulos y salir funcionan en móvil y con D-Pad.
- La reproducción se valida en el Xiaomi MiTV-MOOR6/API 30 o en un emulador equivalente antes de cerrar una fase.
- Nunca se reproduce contenido de otro título por un fallback ambiguo.
- Cada proveedor informa errores normalizados, sin filtrar excepciones internas ni URLs sensibles a la UI.

### P1 — TV realmente nativa y navegación D-Pad robusta

**Evidencia:** `app-tv` declara `androidx.tv:tv-material`, pero el shell y componentes revisados importan `androidx.compose.material3`. `HavenContentRow` usa `LazyRow` pero no declara `Modifier.focusRestorer()`. El riel colapsado tiene iconos cuyo `contentDescription` es `null`; la etiqueta solo aparece cuando el riel está expandido.

**Riesgo:** la app puede verse correcta con ratón o touch, pero perder el foco al volver desde detalle/reproductor, desplazarse a una fila incorrecta o ser poco comprensible para TalkBack cuando el riel está colapsado.

**Qué debe hacerse:**

- Auditar cada pantalla TV con foco inicial explícito, orden D-Pad, salida del foco, retorno y memoria de la última tarjeta.
- Añadir `focusRestorer()` a cada fila horizontal y claves estables a todos los elementos dinámicos.
- Definir un contrato de foco para home, búsqueda, detalle, Live TV, ajustes, diálogos y reproductor.
- Decidir y documentar si se adopta `androidx.tv.material3` en los componentes TV o si se mantiene el sistema compartido por razones de peso/consistencia. No dejar la dependencia declarada y sin uso por accidente.
- Dar nombres accesibles a los iconos del riel colapsado y a los controles del reproductor.
- Probar Back, Escape, teclado en búsqueda, diálogos, controles de reproducción y cambio de pantalla con un mando real.
- Mantener los objetivos táctiles de móvil y las áreas de foco TV con tamaño suficiente, incluso cuando la geometría Flat sea compacta.

**Criterios de aceptación:** desde cada pantalla raíz se puede llegar a todos los destinos con D-Pad; al volver se recupera el último elemento razonable; ningún foco queda atrapado; todos los controles tienen estado visual y nombre accesible.

### P1 — Catálogo, búsqueda y descubrimiento

**Evidencia:** `NewApp/docs/plan-mejoras-fase6.md` identifica duplicados entre proveedores, filtros insuficientes, ausencia de búsqueda por filtros sin texto y catálogo de home limitado a una página/proveedor. `HavenRoutes` solo expone las rutas raíz actuales y no tiene un destino específico para Deportes.

**Qué falta:** una experiencia de descubrimiento que permita encontrar contenido sin conocer el título exacto y que conserve una identidad única por obra.

**Implementación esperada:**

- Normalizar título, tipo, año, temporada, episodio, idioma, género e identificadores de proveedor.
- Deduplicar antes de renderizar; conservar proveedores y fuentes como datos secundarios de una obra, no como tarjetas duplicadas.
- Aplicar coincidencia estricta para seleccionar el contenido que se va a reproducir: título normalizado + tipo y, cuando exista, año/temporada.
- Incorporar filtros de tipo, género, año y orden; permitir ejecutarlos sin una consulta textual.
- Añadir paginación o carga incremental con estados de carga, vacío, error y reintento.
- Mostrar “Ver todo” por sección y conservar la posición de desplazamiento.
- Mantener la búsqueda rápida en TV con teclado/foco y la experiencia táctil en móvil.

**Criterios de aceptación:** la misma obra aparece una sola vez aunque la proporcionen varios proveedores; un resultado no puede abrir aleatoriamente otra obra; los filtros producen resultados reproducibles; el usuario siempre sabe si el catálogo está cargando, vacío o fallando.

### P1 — Home con profundidad y personalización controlada

**Evidencia:** ya existen hero, filas y continuidad de reproducción, pero la documentación señala que home todavía es superficial y depende de un catálogo reducido.

**Qué falta para acercarse a las grandes apps:** composición dinámica, más de una fuente de catálogo, prioridades claras y recuperación del contexto del usuario.

**Criterios de aceptación:**

- Hero limitado a cinco elementos, con pausa al recibir foco, transición ligera y CTA accesible.
- Filas diferenciadas: continuar viendo, favoritos, novedades, tendencias o categorías reales disponibles.
- Cada fila tiene regla de orden, fuente, deduplicación, TTL y comportamiento cuando la fuente falla.
- El contenido parcialmente visto muestra progreso y permite reanudar el episodio correcto.
- Home no muestra filas vacías ni placeholders indefinidos; cada estado tiene una respuesta clara.
- La carga inicial no bloquea toda la pantalla por un proveedor lento.

No se deben inventar categorías, tendencias ni puntuaciones si el backend no entrega datos para sustentarlas.

### P1 — Live TV utilizable diariamente

**Evidencia:** ya existe `feature:livetv`, parser de listas y cambio de canal. La documentación marca como pendientes EPG/XMLTV, health-check, refresco programado y precarga de canales vecinos. El plan de Fase 6 también identifica problemas de categorías, IDs duplicados/vacíos y riesgo de ocultar canales por límites de paginación.

**Qué falta:** convertir una lista IPTV en una guía confiable y navegable, no solo en una colección de streams.

**Implementación esperada:**

- Crear un identificador canónico estable aun cuando `tvg-id` falte o se repita.
- Normalizar grupos y categorías para que no aparezcan subdivisiones equivalentes por diferencias de texto.
- No ocultar canales válidos por aplicar `take(N)` antes de paginar o agrupar correctamente.
- Separar canales visibles, favoritos, recientes y fuentes fallidas.
- Definir refresco manual y periódico con WorkManager, respetando batería, red y límites de cada fuente.
- Diseñar timeout, reintento, health-check y estado “fuera de línea” sin bloquear el resto de la guía.
- Evaluar EPG/XMLTV solo después de confirmar una fuente y su modelo de datos; sigue pospuesto, no es una obligación inmediata.
- Optimizar zapping sin recrear innecesariamente ExoPlayer y evaluar precarga de canales vecinos solo con mediciones de memoria/red.

### P1 — Deportes en directo

**Evidencia:** `AGENTS.md` define Deportes como un destino independiente, pero no existía `feature:sports` ni ruta `sports` en los shells iniciales. `docs/decisiones-pendientes.md` dejaba pendiente la fuente de agenda y enlaces.

**Fuentes confirmadas (`proveedores_nuevas_opciones.txt`):**
- `https://futbolvivo.tv/`: Agenda diaria de partidos y eventos internacionales.
- `https://futbollibre.wtf/`: Señales de respaldo en directo para alta demanda.
- `https://www.youtube.com/@Layvtime`: Transmisiones oficiales en vivo con extracción directa HLS.

**Regla de producto:** no crear una pantalla de deportes con datos ficticios o enlaces genéricos para aparentar completitud.

**Antes de implementar:** definir modelo de evento, zonas horarias, estado en vivo, evento finalizado, enlace directo HLS, fallback y comportamiento sin agenda.

**Criterios de aceptación posteriores:** un evento muestra hora local, estado, competición, equipos, disponibilidad del stream y error de fuente; no se confunde un evento terminado con uno en vivo; la pantalla funciona con agenda vacía.

### P1 — Providers, contenido y cumplimiento operativo

**Evidencia:** la arquitectura de proveedores está separada y `peliapi` es el proveedor inicial. La lista definitiva de proveedores, autenticación, secretos, scraping frente a APIs, TTL, términos de uso y fuentes de Explorar permanecen pendientes.

**Qué falta:** un contrato operativo por proveedor antes de ampliar el catálogo.

Cada proveedor nuevo debe documentar:

- método de descubrimiento y resolución de stream;
- campos que garantiza y campos que pueden faltar;
- límites de tasa, términos y restricciones aplicables;
- timeout, reintentos y política de cache;
- formato de errores y métricas de salud;
- ausencia de credenciales o URLs privadas en el código;
- pruebas con fixtures y casos de título ambiguo;
- skill de scraping aplicable, si corresponde, antes de integrar el proveedor.

La sección `Explorar` (adultos) permanecerá desactivada y oculta por defecto en Ajustes, protegida por PIN seguro (salt SHA-256), integrando todos los proveedores funcionales listados en `proveedores_nuevas_opciones.txt` (`pornhub`, `xvideos`, `javxxxporn`, `superporn`, `javxxx.me`, `javenspanish`) bajo la misma regla crítica: **resolución a stream directo (.mp4/.m3u8) sin WebViews ni anuncios emergentes**.

Asimismo, la ampliación de proveedores VOD de Cine, Series y Anime (`seriesflixhd`, `pelisplushd`, `poseidonhd2`, `cinefiliamalversaminiseries`, `lamovie`, `sololatino`, `fuegocine`, `pelisgo`, `pelisflix1`, `kissanime`, `animegratis`, `veranimes`, `animeflv`, `animeyt`, `tioanime`, `animed23`) se regirá por la directiva de **usar todos los funcionales** con scraping aislado en `peliapi` / `data:providers` y deduplicación por clave canónica, tal como se especifica en las Secciones 7, 8 y 9 de `docs/plan-mejoras-fase6.md`.

### P1 — Preparación de release y calidad automatizada

**Evidencia:** `.github/workflows/newapp-ci.yml` ejecuta pruebas unitarias y builds debug. `docs/decisiones-pendientes.md` marca Detekt/ktlint/Spotless, firma, secretos, target SDK, localización y analítica/crash reporting como pendientes.

**Qué falta:** un pipeline que detecte regresiones visuales, de navegación, tamaño y rendimiento, no solo errores de compilación.

**Criterios mínimos de pipeline:**

- compilación de móvil y TV en debug y release según corresponda;
- tests unitarios de todos los ViewModel y casos de dominio críticos;
- lint de Android y reglas de formato/estilo elegidas por el proyecto;
- tests Compose/UI para navegación, estados de error, foco TV y accesibilidad;
- pruebas instrumentadas en emulador para los flujos que no pueden validarse con JVM;
- verificación de tamaño APK/AAB y recursos;
- Baseline Profile/Macrobenchmark para arranque, home, scroll, búsqueda y apertura del player;
- validación de R8, `shrinkResources`, firma y configuración segura en release;
- reporte de fallos y artefactos de test.

No agregar herramientas duplicadas sin elegir primero una estrategia oficial de calidad para el repositorio.

### P1 — Accesibilidad y localización

**Evidencia:** el diseño ya define contraste y tipografía legible, pero el riel TV tiene iconos sin descripción cuando está colapsado y existe texto visible directamente en Kotlin. `docs/decisiones-pendientes.md` aún deja pendiente es/en.

**Qué falta:** que los mismos flujos sean comprensibles con TalkBack, D-Pad, texto grande y distintos idiomas.

- Mover todo texto de usuario a recursos `strings.xml` con pluralización y formatos.
- Añadir descripciones semánticas a iconos, posters, botones, estados y errores.
- No comunicar estados solo con color; combinar borde, texto, icono o posición.
- Probar escalado de fuente, contraste, foco, TalkBack y navegación sin touch.
- Elegir es/en como alcance inicial y definir el idioma por defecto antes de cerrar la publicación.

### P2 — Mantenibilidad y límites de responsabilidad

**Evidencia:** `feature/player/.../PlayerContent.kt` tiene aproximadamente 909 líneas y `feature/settings/.../SettingsContent.kt` aproximadamente 665. El tamaño no es un límite automático, pero sí una señal para revisar responsabilidades.

**Qué debe evaluarse antes de seguir agregando código:**

- separar controles, hoja de pistas, selección de fuente, episodios, metadata y estados de error del reproductor;
- separar secciones de ajustes por dominio sin duplicar estado ni lógica;
- conservar un único flujo de estado y eventos por pantalla;
- evitar que una extracción cree más abstracciones que valor;
- no dividir archivos solo para cumplir un número: dividir cuando exista una responsabilidad clara, una prueba independiente o una frontera de feature.

Cada modificación nueva debe preguntarse si la complejidad añadida está justificada por la funcionalidad y si existe una ubicación más cohesionada.

### P2 — Caché, red y resiliencia

**Evidencia:** Room ya se usa para datos locales, pero el TTL de catálogo, detalle y streams sigue parcial o pendiente.

**Qué falta:** comportamiento predecible con red lenta, pérdida de conexión y fuentes intermitentes.

- Definir TTL por tipo de dato, no un TTL global.
- Aplicar stale-while-revalidate cuando sea seguro para catálogo.
- No cachear URLs de stream más tiempo del que permita su expiración.
- Mostrar datos locales con una indicación clara cuando estén desactualizados.
- Diferenciar error de red, respuesta vacía, contenido no disponible y configuración inválida.
- Evitar I/O en el hilo principal y controlar concurrencia de refrescos.

### P2 — Observabilidad, privacidad y soporte

`docs/decisiones-pendientes.md` deja pendiente analítica y crash reporting. Para una app de streaming, el soporte necesita saber al menos qué pantalla, proveedor, tipo de stream, versión de app y estado de red falló, sin capturar URLs privadas, credenciales, PIN, historial sensible ni contenido innecesario.

Definir antes de integrar una herramienta:

- eventos permitidos y datos prohibidos;
- opt-in/opt-out y política de privacidad;
- agrupación de errores por proveedor y plataforma;
- métricas de arranque, fallo de reproducción, tiempo hasta primer frame y abandono;
- retención y acceso a los datos.

### P3 — Capacidades de producto que requieren decisión

Estas capacidades son comunes en grandes plataformas, pero **no deben convertirse automáticamente en requisitos de HAVEN**:

- cuentas, perfiles y sincronización entre dispositivos;
- descargas offline;
- control parental por perfil además del PIN de Explorar;
- notificaciones de nuevos episodios;
- casting, PiP y reproducción en segundo plano;
- suscripciones, pagos, DRM o contenido exclusivo;
- recomendaciones personalizadas basadas en comportamiento.

Cada una requiere una decisión de producto, legal, backend, privacidad y soporte. No implementarlas solo para imitar a otra plataforma.

## 6. Contraste visual con `.agents/DESIGN`

Los documentos de `.agents/DESIGN` son referencias de análisis de productos maduros. Deben usarse para revisar:

- jerarquía entre hero, filas, detalle y reproducción;
- cantidad de información visible sin saturar;
- reglas de espaciado, alineación y ritmo vertical;
- prioridad de CTA y acciones secundarias;
- estados de carga, vacío, error y contenido bloqueado;
- consistencia de tarjetas, navegación y formularios;
- comportamiento responsive entre móvil y TV;
- claridad de foco y estados interactivos.

Al trasladar una referencia a HAVEN, aplicar esta secuencia:

1. extraer el problema de experiencia que resuelve el patrón;
2. comprobar si el patrón es necesario para HAVEN;
3. adaptar el patrón a los tokens de `core:designsystem`;
4. comprobar rendimiento en API 30 y dispositivos de baja memoria;
5. validar foco, TalkBack, teclado y touch según la plataforma;
6. documentar la decisión si se aparta de la referencia.

No trasladar automáticamente:

- el rojo o branding de Netflix/Max;
- sombras, blur, glow o fondos con vídeo permanente;
- animaciones largas o decorativas;
- densidades pensadas para otro producto;
- funcionalidades que no tengan proveedor, contrato o necesidad confirmada.

## 7. Hoja de ruta recomendada

### Fase A — Estabilidad de plataforma

1. Ejecutar builds y pruebas con una distribución Gradle disponible en CI/local.
2. Validar reproducción y navegación en API 30 real o emulada.
3. Corregir coincidencia estricta y fallback de proveedores.
4. Completar foco TV, `focusRestorer`, foco inicial, Back y accesibilidad del riel.
5. Registrar una matriz de dispositivos, resoluciones, codecs y escenarios de red.

**Salida:** ningún flujo crítico queda sin respuesta, sin foco o reproduciendo contenido incorrecto.

### Fase B — Descubrimiento y catálogo

1. Normalizar/deduplicar catálogo.
2. Completar búsqueda, filtros y paginación.
3. Profundizar home con múltiples fuentes, TTL y estados parciales.
4. Verificar detalle, episodios, historial y continuar viendo con datos ambiguos.

**Salida:** un usuario puede descubrir, identificar y reanudar contenido sin duplicados ni resultados engañosos.

### Fase C — Live TV y deportes

1. Corregir IDs, grupos y paginación de canales.
2. Añadir refresco y salud de fuentes con límites controlados.
3. Decidir fuente y modelo para Deportes antes de crear `feature:sports`.
4. Decidir EPG/XMLTV, Xtream y precarga de vecinos por separado.

**Salida:** Live TV es utilizable con listas imperfectas y Deportes solo aparece cuando tiene datos reales.

### Fase D — Calidad y publicación

1. Elegir y activar lint/formato en CI.
2. Añadir UI tests, instrumentación, screenshot tests o una alternativa justificada.
3. Añadir baseline profile/macrobenchmark donde las mediciones lo justifiquen.
4. Cerrar firma, secretos, target SDK, nombre legal, privacidad, localización y crash reporting.
5. Revalidar tamaño, rendimiento, accesibilidad y release build.

**Salida:** una build reproducible, observable y verificable para distribución.

## 8. Instrucciones para futuros agentes

Antes de modificar `NewApp`:

1. Leer `AGENTS.md`, esta documentación y `NewApp/docs/decisiones-pendientes.md`.
2. Consultar el código actual; no asumir que una tarea pendiente sigue sin resolver ni que una mención histórica es una orden nueva.
3. Revisar `C:\Importante\AkashiVerse\.agents\DESIGN` cuando la tarea afecte UI, UX, layout, navegación, foco, estados o interacción.
4. Aplicar solo las skills instaladas que correspondan al área: Android/Compose/TV, UI, accesibilidad, Coil, scraping o backend según el caso.
5. Mantener la separación de capas y proveedores; no colocar scraping ni reglas de proveedor dentro de las features.
6. No usar WebView para reproducción, no agregar credenciales/listas privadas y no recuperar `Wiwi Xuper`.
7. Antes de agregar código, buscar contratos y componentes existentes en `core`, `feature` y `data`.
8. Si un archivo ya es grande, analizar responsabilidades y acoplamiento antes de dividirlo o seguir ampliándolo; 500 líneas es una señal de revisión, no un límite mecánico.
9. Añadir pruebas para estados de éxito, vacío, error, reintento, foco y cambios de configuración afectados.
10. Reportar explícitamente qué decisión se conserva, qué comportamiento es nuevo, qué pendiente queda abierto y qué verificación no pudo ejecutarse.

## 9. Decisiones que no deben inferirse de este documento

Este informe no autoriza por sí solo:

- recuperar una ruta de calendario;
- crear Deportes sin una fuente definida;
- integrar proveedores no aprobados;
- activar Explorar por defecto;
- añadir cuentas, suscripciones, DRM, descargas o analítica invasiva;
- copiar el diseño de Netflix o Max;
- sustituir la reproducción nativa por WebView;
- cambiar la paleta, tipografía o navegación decididas para HAVEN.

Cuando falte información, el agente debe señalar la decisión concreta que falta y continuar solo con las partes que no dependan de ella.

