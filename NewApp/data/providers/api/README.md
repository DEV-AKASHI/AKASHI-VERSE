# :data:providers:api

Contrato común de proveedores web de catálogo VOD.

- `ContentProvider`: `info`, `getHomeCatalog`, `search`, `getDetail`, `getStreamSources`.
- `ProviderException` / `ProviderErrorCode`: errores normalizados.

- **Depende de:** `core:model`, coroutines.
- **Usado por:** `data:providers:registry`, `data:providers:<nombre>`, `core:data`.
- **Regla:** aquí no hay HTTP, HTML ni nombres de sitios concretos.
