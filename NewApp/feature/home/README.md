# :feature:home

Inicio: destacados, carruseles por categoría y continuar viendo.

- `HomeViewModel`: combina catálogo (`GetHomeCatalogUseCase`) e historial; hero limitado a 5.
- `HomeUiState`: `isLoading`, `isRefreshing`, `heroItems`, `sections`, `continueWatching`, `error`.
- `refresh()` conserva la caché si falla la red; tests en `src/test`.
- `HomeContent` (common) compone hero + filas + «Continuar viendo»; `mobile`/`tv` solo ajustan
  proporciones y márgenes (el hero de TV es más ancho y los pósters miden 168 dp).
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.
# Actualizaciones de episodios

«Nuevos capítulos · Series» y «Nuevos capítulos · Anime» reciben un feed separado de
`/api/v1/content/latest-episodes`. Conservan el orden publicado por cada proveedor y muestran
temporada/episodio; el año de estreno de una serie no elimina sus capítulos nuevos.

Los identificadores de episodio se conservan en la caché existente, sin migración destructiva.
Al seleccionar una tarjeta se abre la ficha de su propia serie. «Ver más» muestra los episodios
recibidos y conserva sus etiquetas. Los episodios no entran en el hero, rankings ni filtros del
catálogo general. Si no se reciben actualizaciones, Inicio ofrece una acción para reintentarlo.

El inicio comprueba su antigüedad al volver a primer plano y cada cinco minutos mientras está
visible. La API comparte peticiones concurrentes y mantiene el feed durante dos minutos.

## Composición móvil y TV

Se evita repetir las filas del catálogo y el Top 10 en varias posiciones. Continúan disponibles
Continuar viendo, Nuevos capítulos, películas recientes, series, anime y recomendaciones.
Los filtros comparten controles accesibles con TV en vivo y búsqueda.

El hero usa una composición vertical de 0,9:1 en móvil y panorámica de 2,8:1 en TV, dejando
más catálogo visible. Cuando solo existe un póster, TV conserva su proporción a la derecha
y lo integra con una capa ambiental atenuada. Si falla la imagen, el hero se compacta para
evitar una gran superficie vacía. No se usan desenfoques en tiempo real.

Los indicadores del carrusel quedan debajo de la imagen, con un área interactiva de 48 dp y
etiquetas para accesibilidad. El foco del mando pausa el relevo del hero. «Quitar de Continuar
viendo» también dispone de un área de 48 dp y un nombre accesible.

