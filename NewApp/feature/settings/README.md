# :feature:settings

Ajustes: fuentes IPTV, control parental y URL de `peliapi`.

- `SettingsViewModel`: alta/baja/refresco de fuentes M3U, catálogo de listas públicas recomendadas
  (`core:model.RecommendedPlaylists`), activación de «Explorar» y edición de `peliapiBaseUrl` con
  validación de URL.
- Las listas recomendadas solo se descargan cuando el usuario pulsa «Agregar»; usan un id estable
  (`iptv-org:mx`, `freecasthub:news`…) para poder refrescarlas o quitarlas como cualquier fuente.
- «Explorar» inicia desactivado; si hay PIN configurado, activarlo exige verificarlo.
- El PIN se escribe en `SettingsRepository` (hash + salt); el estado nunca lo expone.
- `SettingsContent` (common): secciones de listas M3U (recomendadas + alta manual), «Explorar» + PIN
  (diálogo de Compose) y la URL del proveedor. Cambiar la URL vuelve a registrar `PeliapiProvider`
  sin recompilar.
- **Depende de:** `core:model`, `core:domain`, `core:ui`, `core:designsystem`.
- **No depende de:** otras features ni `core:data`.

La navegación por General, Reproducción, Almacenamiento, Contenido, Fuentes y API permanece
fuera del área desplazable. Cada acceso lleva a su sección sin ocultar los demás accesos.
En móvil el título lo aporta el shell para evitar duplicarlo; TV conserva su cabecera propia.
Las secciones tienen encabezados claros y separación visual, manteniendo las mismas acciones
y preferencias existentes.
