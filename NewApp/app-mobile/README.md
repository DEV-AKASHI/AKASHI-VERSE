# :app-mobile

Punto de entrada de la app móvil de **HAVEN**: `MainActivity`, navegación raíz, tema y grafo Hilt.

- **Depende de:** todas las `feature/*`, `core/*` y módulos `data/*` necesarios para el wiring.
- **Usado por:** nadie.
- **Entrada:** `HavenMobileApplication` (`@HiltAndroidApp`) arranca `ProviderBootstrap` y
  `MainActivity` (`@AndroidEntryPoint`) aplica edge-to-edge, fondo oscuro y `HavenTheme`.
- **Navegación:** `HavenMobileApp` con `Scaffold` + `NavigationBar` (Inicio · Buscar · TV en vivo ·
  Mi lista · Ajustes) y `NavHost` con las rutas de `HavenRoutes`:
  - `home`, `search`, `livetv`, `library`, `settings`, `explore`
  - `detail/{mediaId}`
  - `player/{mediaId}?episodeId={episodeId}&title={title}`
- **Shell:** `ShellViewModel` observa `exploreEnabled`; «Explorar» solo aparece en la barra inferior
  cuando el usuario lo activa en Ajustes.
- **Mi lista:** `HavenLibraryScreen` alterna entre `FavoritesScreen` e `HistoryScreen`.
- **Debug:** `src/debug/AndroidManifest.xml` permite tráfico en claro y la URL de `peliapi` arranca
  en `http://10.0.2.2:3000` (host desde el emulador).

## Ejecutar

```bash
./gradlew :app-mobile:installDebug
```

Requiere un emulador o dispositivo con API 26+ y `peliapi` escuchando en el puerto 3000 del host.
