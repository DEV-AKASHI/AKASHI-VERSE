# HAVEN — Guía Completa de Funcionalidades y Arquitectura

> **Slogan**: *YOUR WORLD OF ENTERTAINMENT*  
> **Aplicación móvil**: `com.akashidevhaven.mobile` (`app-mobile`)  
> **Aplicación TV**: `com.akashidevhaven.tv` (`app-tv`)  
> **Backend unificado**: `haven-api` (Node.js / Express, puerto `5555`)

---

## 1. Identidad Visual y Diseño
- **Estilo**: Flat 2.0 minimalista, sin sombras ni blur en tiempo real para máximo rendimiento y bajo consumo de RAM.
- **Paleta oficial (`core/designsystem`)**:
  - Fondo principal: `#1E2E60`
  - Superficies: `#004456`, `#003A2D`, `#3F2B6E`
  - Acento principal y brillo: `#683478` / `#9D5BB0`
  - Texto principal y secundario: `#F9FAFB` / `#CBD5E1`
- **Tipografía**: **Atkinson Hyperlegible** empaquetada localmente.
- **Cards uniformes (`HavenPosterContent`)**: todas las tarjetas reservan exactamente 2 líneas de título y 1 línea de subtítulo para mantener la misma altura en filas y cuadrículas.

---

## 2. Navegación y Pantallas Principales (Móvil)
Menú lateral desplegable con botón hamburguesa (`☰`):
1. **Inicio (`HomeScreen`)**:
   - **Hero Carousel**: Top 5 estrenos más recientes (`2026`), pausa automática al interactuar.
   - **Continuar viendo**: retoma películas, series y animes desde el minuto exacto guardado en Room.
   - **Estrenos 2026 · Películas**, **Nuevos capítulos · Series** y **Nuevos capítulos · Anime** (tocar un capítulo nuevo abre directo el reproductor).
   - **Top 10 hoy**, **Lo más visto** y **Recomendado para ti** (calculado con base en historial y favoritos locales).
   - Botones **"Ver más ›"** en cada carril que abren su vista dedicada (`MOVIES`, `SERIES`, `ANIME` o `HomeSectionScreen` para *Top 10*, *Lo más visto* y *Recomendados*), sin redirigir al Buscador.
2. **Películas / Series / Animes (`CategoryCatalogScreen`)**:
   - Cuadrícula por categoría con carga progresiva desde `haven-api`.
3. **TV en vivo (`LiveTvScreen`)**:
   - Parrilla unificada y deduplicada por categorías (*General*, *Noticias*, *Deportes*, *Películas*, *Infantil*, *Música*).
   - Reproductor nativo embebido arriba, zapping (*Anterior / Siguiente*), búsqueda sin acentos, botón **Ocultar caído** para canales sin señal y modo **pantalla completa** real (oculta barra superior y bloquea gestos del cajón).
4. **Deportes (`SportsEventsScreen`)**:
   - Agenda deportiva del día independiente de TV en vivo (*Liga MX*, *NFL*, *NBA*, *Fútbol Internacional*) con hora, estado en vivo y **acordeón desplegable** por partido para elegir entre las distintas señales/canales disponibles (`▶ ...`).
5. **Buscar y Filtros (`SearchScreen`)**:
   - Sugerencias rápidas, búsqueda reactiva sin acentos, paginación con **Cargar más** y hoja modal de **Filtros completos**:
     - **Tipo**: Todos, Películas, Series, Anime.
     - **Género**: 18 géneros reales sincronizados con `haven-api`.
     - **Año**: 2026 hasta 1995.
     - **Idioma**: Todos, Latino, Subtitulado / Japonés, Castellano.
     - **Orden**: Relevancia, Más recientes, Mejor calificados, A - Z.
6. **Mi lista e Historial (`HavenLibraryScreen`)**:
   - Pestañas **Mi lista** (con filtros `Todos`, `VOD`, `Canales`) e **Historial**.
7. **Detalle (`DetailScreen`)**:
   - Póster, metadatos, aviso **"Te quedaste en ..."** con botón **Continuar (MM:SS)**, selector de temporadas, resumen de episodios vistos (`X/Y vistos`), **check circular llamativo (`✓`)** para marcar/desmarcar episodios o películas manualmente (además del marcado automático al ≥ 90%), y carril **"También te puede gustar"** con recomendaciones del mismo género.
8. **Explorar +18 (`ExploreScreen`)**:
   - **Oculta por defecto** y protegida por **PIN** configurable en Ajustes.
   - Incluye buscador interno y filtros por **Categorías** y **Actores / Actrices**, reproduciendo streams directos `.mp4` / `.m3u8` sin WebViews.

---

## 3. Reproductor Nativo Media3 (`core/player` + `feature/player`)
- Reproducción 100% nativa (cero WebViews, cero popups).
- **Indicador de capítulo**: muestra título y episodio (`T1 · Cap. 51`) en la barra superior.
- **Aviso de reanudación**: banner *"Reanudando en MM:SS · Desde el inicio"* al retomar contenido avanzado.
- **Gestos y controles**: doble toque izquierdo/derecho configurable (`5s`–`30s`), temporizador de apagado (*Sleep Timer*), **Picture-in-Picture (PiP)** en Android 12+, modo de escala (*Ajustar / Llenar*) y ajuste por título (*Dejar esta configuración para toda la serie/anime*).
- **Calidad, Audio y Subtítulos**: selección de resolución (`Auto` hasta `4K`), cambio rápido de **Idioma / Servidor** cuando un stream tiene una sola pista, soporte de subtítulos externos (`.vtt`/`.srt`) e incrustados con escala de fuente y fondo configurables.

---

## 4. Ajustes y Configuraciones Generales (`SettingsScreen`)
Organizado en tarjetas Flat 2.0:
- **General**: Pantalla al abrir HAVEN, Región del catálogo (`México / Latam`, `España`, `Global`), Recordar progreso al salir.
- **Reproducción**: Calidad máxima global, Idioma por categoría (*Películas*, *Series*, *Anime*), Subtítulos (activar, idioma, tamaño, fondo), Velocidad por defecto, Salto rápido, Siguiente episodio automático, Alta calidad solo por Wi-Fi y Aviso con datos móviles.
- **Contenido**: Activar/desactivar Explorar +18 y configurar/quitar PIN parental.
- **Almacenamiento y privacidad**: Ver tamaño de caché, Limpiar caché de imágenes, Borrar historial de reproducción.
- **Lista M3U privada**: Agregar y administrar listas M3U propias (las listas públicas se sincronizan en segundo plano sin saturar Ajustes).
- **Opciones avanzadas**: URL de `haven-api` configurable en caliente y botón **Probar conexión** (`/health`).

---

## 5. Backend Unificado (`haven-api`)
- Consolida `pelisplus`, `cuevana`, `poseidon`, `seriesflix`, `repelishd`, `cinecalidad` y los servicios migrados de anime (`animeflv`, `jkanime`, `tioanime`, `monoschinos`, `animeav1`, `hentaila`).
- Incluye decodificación UTF-8 segura (`http.js`), caché de catálogo/recientes, extractores directos (`.m3u8` / `.mp4`) y `/api/v1/sports/events` para la agenda deportiva del día.


---

## 6. Evolución HAVEN Mobile (Experiencia Cinematográfica, Reproducción Avanzada y Fidelización)
- **Fichas enriquecidas (`DetailScreen` móvil)**:
  - Metadatos reales de duración (`durationMinutes`), clasificación (`certification`) y estudio/productora (`studio`) extraídos desde `haven-api` cuando la fuente los provee.
  - Chips interactivos de **Director** y **Reparto** que abren un panel modal (`PersonFilmographySheet`) con la filmografía real disponible en el catálogo.
  - Sección **Saga y Universo** (`MediaDetail.relatedTitles`) con selector entre **Orden de estreno** y **Orden cronológico** basado en relaciones verificables del backend.
- **Reproducción avanzada (`PlayerScreen` móvil + `PlayerViewModel`)**:
  - **Reintentos inteligentes**: recuperación automática cambiando hasta a 2 servidores alternativos antes de mostrar error al usuario.
  - **Transición entre episodios**: aviso con cuenta regresiva configurable (`3s`, `5s`, `8s`, `10s`) y botones **Reproducir ahora** / **Cancelar**.
  - **Saltar intro contextual**: botón rápido **Saltar intro (+85s)** activable desde Ajustes para contenido episódico sin inventar marcas temporales falsas.
- **Fidelización (`FavoritesContent` + `HavenLibraryScreen`)**:
  - **Colecciones personales** reutilizando `Favorite.group` en Room (`Favoritos`, `Pendientes`, `Viendo`, `Volver a ver`) con filtros y selector por título.
  - **Estadísticas reales (`LibraryStatsViewModel`)**: pestaña **Estadísticas** en *Mi biblioteca* con películas vistas, episodios completados/en progreso, tiempo total reproducido, actividad reciente (7 y 30 días), géneros más vistos y seguimiento de series/anime.
