# :feature:search

Búsqueda con debounce sobre el proveedor activo.

- `SearchViewModel`: 350 ms de espera, `distinctUntilChanged` y `flatMapLatest`.
- `SearchUiState`: `Idle`, `Loading`, `Empty`, `Success`, `Error`; `retry()` reemite la consulta.
- `SearchContent` (common): campo de texto + rejilla de resultados; móvil muestra el teclado y TV
  usa el mismo campo con entrada por D-Pad, sin teclado en pantalla.
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.
