# :feature:history

Historial y «Continuar viendo».

- `HistoryViewModel`: observa `LibraryRepository.observeHistory()`, elimina una entrada o limpia todo.
- `HistoryContent` (common): filas con progreso (`HavenFormat`), acción de quitar y «Limpiar todo».
- Tocar una entrada reanuda la reproducción en el player con el episodio guardado.
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.
