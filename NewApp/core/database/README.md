# :core:database

Room 3 (KSP + `BundledSQLiteDriver`): fuente local de verdad para catálogo, biblioteca e IPTV.

- Entidades: `FavoriteEntity`, `WatchHistoryEntity`, `PlaylistSourceEntity`, `ChannelEntity`,
  `CatalogCacheEntity`.
- DAOs reactivos (`Flow` + `suspend`): `FavoriteDao`, `WatchHistoryDao`, `IptvDao`, `CatalogDao`.
- `HavenDatabase` y `DatabaseModule` (Hilt) exponen la instancia y los DAOs.

- **Depende de:** `core:model`, coroutines.
- **Usado por:** `core:data`.
- **Nota:** esquemas versionados en `schemas/`. Cero listas IPTV incluidas.
