# :feature:player

Reproductor VOD sobre Media3, a pantalla completa.

- `PlayerViewModel`: resuelve fuentes (`ResolveStreamUseCase`), usa el `HavenPlayerController`
  compartido, guarda progreso cada 5 s y permite cambiar de fuente conservando la posición.
- `PlayerUiState`: fuentes, índice activo, `PlayerState` de `core:player` y el override del título.
- `PlayerContent` (common): superficie de `core:player` + controles propios (play/pausa, seek,
  selector de calidad y Atrás). **Cero WebView y cero ventanas emergentes.**
- **Detección real de pistas:** `PlayerState.audioLanguageCount` avisa cuando hay más de un idioma
  (`N idiomas`) y `maxVideoHeightPx` marca `4K` cuando el stream publica 2160p. Los selectores solo
  aparecen con variantes reales de Media3.
- **Cambio con aviso:** al elegir resolución o idioma, `PlayerState.isReconfiguring` muestra
  «Cargando nueva configuración» hasta que Media3 vuelve a `READY` (con timeout de seguridad).
- **Preferencia por título:** el usuario puede fijar resolución e idioma para «esta película»,
  «toda la serie» o «todo el anime». Se guarda en `SettingsRepository` contra el `mediaId` del
  contenedor y se reaplica en cada episodio; las preferencias globales quedan como fallback.
- Móvil: los controles se ocultan a los 4 s y se alternan con un toque. TV: controles siempre
  visibles y foco inicial en «Reproducir».
- **Depende de:** `core:model`, `core:domain`, `core:player`, Media3 Compose.
- **No depende de:** otras features ni `core:data`.

## Recuperación y controles adaptables

- El monitor distingue falta de avance (20 s) y ausencia de cuadros de video (15 s)
  durante reproducción activa. Pausa, cambio de episodio y búsqueda reinician su seguimiento.
  El ViewModel intenta otra fuente verificada, conservando la posición; un reintento vuelve a
  resolver las URLs firmadas en vez de repetir indefinidamente una dirección vencida.
- Media3 adapta la resolución a la red dentro de la preferencia máxima disponible. El buffer
  objetivo es de 10–30 s, con objetivo de memoria de 16 MiB. Un límite de 2160p no convierte una
  fuente de resolución única en 4K.
- Los subtítulos respetan activación e idioma globales, de sesión y por título. Se admiten texto
  e imagen y se explica cuando los subtítulos forman parte de la propia imagen del video.
- En móvil vertical, las acciones de introducción/siguiente episodio salen del área pequeña de
  video. En pantalla completa se integran con los controles visibles para evitar solapamientos.
  El panel de episodios filtra por temporada y sigue el episodio activo.
- El proveedor conserva Referer/Origin/User-Agent específicos y verifica de nuevo la identidad
  original cuando recupera fuentes de otro proveedor. Una fuente no disponible no justifica
  sustituir la película o el episodio por otro contenido.
