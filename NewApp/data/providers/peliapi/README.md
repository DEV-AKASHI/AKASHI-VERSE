# :data:providers:peliapi

Proveedor inicial de pruebas sobre la API local `peliapi/`.

- `PeliapiApi`: rutas mapeadas (`catalog`, `search`, `info`, `servers`, `preflight`, `resolve`).
- `PeliapiDto` / `PeliapiMapper`: DTOs y conversión a `core:model`.
- `PeliapiIds`: ids compuestos `tipo:slug` y `tipo:slug:sX:eY`.
- `PeliapiProvider`: implementación de `ContentProvider`.
- `PeliapiApiFactory`: construcción del cliente con la config HTTP de `core:network`.

- **Depende de:** `data:providers:api`, `core:network`, `core:common`.
- **Usado por:** `core:data` (registro Hilt).
- **Regla:** URLs directas (`.m3u8`/`.mp4`/`.mpd`) para Media3; sin WebView.
- **Pendiente:** URL base y credenciales; se inyectan, nunca se hardcodean.
