# :feature:livetv

Parrilla unificada de TV en vivo.

- `LiveTvViewModel`: grupos y canales vía `IptvRepository`, filtro por categoría y zapping
  (`nextChannel`/`previousChannel`) sobre el player compartido.
- `LiveTvUiState`: grupos, filtro activo, canales visibles, canal actual y `PlayerState`.
- `LiveTvComponents` (common): pestañas de categoría, tarjeta de canal y caja de reproducción.
  `mobile` y `tv` cambian la disposición; la variante TV deja el foco en el primer canal y usa los
  botones de zapping desde el D-Pad.
- Sin lista configurada, la pantalla ofrece ir a Ajustes a añadir una fuente M3U.
- **Depende de:** `core:model`, `core:domain`, `core:player`, Media3 Compose.
- **No depende de:** otras features, `core:data` ni `data:iptv/*`.
