# :core:domain

Contratos de repositorio y casos de uso. Kotlin/JVM puro: sin Android, red ni Room.

- Repositorios: `CatalogRepository`, `LibraryRepository`, `IptvRepository`, `SettingsRepository`.
- Casos de uso: `GetHomeCatalogUseCase`, `SearchMediaUseCase`, `ResolveStreamUseCase`,
  `ToggleFavoriteUseCase`, `SaveWatchProgressUseCase`.

- **Depende de:** `core:model`, `core:common`, coroutines.
- **Implementado por:** `core:data`.
- **Consumido por:** `feature:*` (nunca `core:data`).
