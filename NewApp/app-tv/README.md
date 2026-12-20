# :app-tv

Punto de entrada de la app Android TV de **HAVEN**: navegación con D-pad, tema TV y grafo Hilt.

- **Depende de:** todas las `feature/*`, `core/*` y módulos `data/*` necesarios para el wiring.
- **Usado por:** nadie.
- **Entrada:** `HavenTvApplication` (`@HiltAndroidApp`) arranca `ProviderBootstrap` y `MainActivity`
  (`@AndroidEntryPoint`) aplica `HavenTheme(spacing = HavenSpacing.Tv)` (48 dp de gutter).
- **TV:** riel lateral **overlay** siempre visible y colapsado a 72 dp (232 dp expandido), foco por
  borde + escala ~1.05×. Se expande al recibir foco, sin animar el ancho.
- **Navegación:** `NavHost` con las mismas rutas que móvil (`home`, `search`, `livetv`, `library`,
  `settings`, `explore`, `detail/{mediaId}`,
  `player/{mediaId}?episodeId={episodeId}&title={title}`).
- **Atrás:** player → anterior; riel enfocado en destino raíz → diálogo de salida; riel enfocado en
  pantalla profunda → anterior; contenido en destino raíz → foco al riel; si no, anterior.
- **Sin riel en el reproductor:** el player ocupa la pantalla completa (excepción documentada en
  `HavenTvApp`).
- **Debug:** `src/debug/AndroidManifest.xml` permite tráfico en claro y la URL de `peliapi` arranca
  en `http://10.0.2.2:3000`.
- **Manifiesto:** requiere Leanback, no requiere touchscreen y declara `LEANBACK_LAUNCHER` + banner.

## Ejecutar

```bash
./gradlew :app-tv:installDebug
```

Usa un emulador de Android TV o un dispositivo con API 26+ y `peliapi` en el puerto 3000 del host.
