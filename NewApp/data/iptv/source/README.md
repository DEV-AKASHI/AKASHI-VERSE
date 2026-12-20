# :data:iptv:source

Gestión de fuentes de listas IPTV: URL remota, archivo local o texto pegado.

- `PlaylistSourceRepository`: contrato `load(source) -> Result<List<Channel>>`.
- `PlaylistLoader`: OkHttp para remoto, `BufferedReader` para archivo, `lineSequence()` para texto.
- `PlaylistCache` + `CachingPlaylistSourceRepository`: caché en memoria por fuente con TTL.
- `PlaylistSource` solo guarda la ubicación que aporta el usuario; sin credenciales ni listas.

- **Depende de:** `core:model`, `core:network`, `core:database`, `data:iptv:parser`.
- **Usado por:** `core:data`, `feature:livetv`.
- **Pendiente:** refrescado periódico y persistencia Room (ver `docs/decisiones-pendientes.md`).
