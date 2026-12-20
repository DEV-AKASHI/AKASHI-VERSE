# :feature:detail

Detalle de obra: temporadas, favorito y resolución de fuentes directas.

- `DetailViewModel`: `SavedStateHandle` (`mediaId`), temporada seleccionada, favorito y
  `play(episodeId)` que resuelve `StreamSource` sin WebView.
- `DetailUiState.playbackRequest` se consume una vez al navegar al reproductor.
- `presentation/mobile/DetailScreen` y `presentation/tv/DetailScreen`: póster, metadatos, CTA
  «Reproducir» en acento, «Mi lista», selector de temporada y episodios. La variante TV coloca el
  foco inicial en «Reproducir» y navega el resto por D-Pad.
- En series, «Reproducir» envía al player el primer episodio de la temporada seleccionada.
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.
