# :data:iptv:parser

Parser M3U/M3U8 por streaming: `#EXTINF`, `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`.

- `M3uParser.parse(Sequence<String>)` / `parse(BufferedReader)`: emite `Channel` sin cargar la lista
  completa en memoria.
- Ignora comentarios, líneas corruptas, `#EXTINF` sin URL y textos que no parecen streams.
- Tests unitarios en `src/test`: listas válidas, atributos faltantes, líneas corruptas y pereza
  de la secuencia.

- **Depende de:** `core:model`, `core:common`.
- **Usado por:** `data:iptv:source`.
- **Regla:** sin listas ni URLs en el repositorio.
