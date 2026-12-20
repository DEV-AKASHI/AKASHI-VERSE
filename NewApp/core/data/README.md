# :core:data

Implementaciones de repositorio, mappers y wiring Hilt. Único módulo que conoce a la vez
repositorios, proveedores e IPTV.

- Repositorios: `CatalogRepositoryImpl`, `LibraryRepositoryImpl`, `IptvRepositoryImpl`,
  `SettingsRepositoryImpl`.
- DI: `NetworkModule`, `ProvidersModule`, `DataModule`.
- `PeliapiConfig.baseUrl` se lee de sistema/entorno; si está vacía el registro arranca vacío.
- «Explorar» se guarda desactivado por defecto; el PIN se almacena como salt + hash SHA-256.

- **Depende de:** `core:domain`, `core:network`, `core:database`, `data:providers:*`, `data:iptv:*`.
- **Usado por:** `app-mobile`, `app-tv` (wiring).
- **Regla:** las features no dependen de este módulo.
