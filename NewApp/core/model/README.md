# :core:model

Modelos inmutables de dominio, sin Android ni formatos externos.

- VOD: `MediaType`, `MediaItem`, `MediaDetail`, `Season`, `Episode`.
- Reproducción: `StreamSource` / `StreamFormat` (URL directa para Media3).
- Proveedores: `CatalogSection`, `ProviderInfo`, `ProviderCapabilities`.
- IPTV: `Channel`, `ChannelGroup`, `PlaylistSource`, `PlaylistSourceKind`.

- **Depende de:** nada (Kotlin/JVM puro).
- **Usado por:** `core:*`, `data:*`, `feature:*`.
