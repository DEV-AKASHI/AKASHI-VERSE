# :feature:favorites

«Mi lista»: VOD y canales guardados.

- `FavoritesViewModel`: observa `LibraryRepository.observeFavorites()` y permite quitar o alternar.
- `FavoritesContent` (common): filas con póster, tipo y acción de quitar. El botón de acción vive
  fuera de la tarjeta enfocable para que el D-Pad no anide focos.
- Un canal guardado abre `livetv`; una obra abre `detail`.
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.
