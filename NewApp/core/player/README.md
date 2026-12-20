# :core:player

Motor Media3/ExoPlayer: VOD y HLS/TS en directo, `PlayerSurface` para TV, reconexión, buffer y
cambio rápido de fuente (zapping).

- `PlayerState`: estado inmutable (`isPlaying`, `isBuffering`, `positionMs`, `durationMs`,
  `error`, `currentSource`, `isLive`).
- `HavenPlayerController`: ExoPlayer con `OkHttpDataSource` (inyecta `StreamSource.headers`),
  `HlsMediaSource` / `DashMediaSource` / `ProgressiveMediaSource`, buffer ligero para TV y
  `reconnect()` para directos.
- `HavenPlayerSurface`: composable sobre `androidx.media3.ui.compose.PlayerSurface`.
- `PlayerModule`: binding Hilt singleton de `HavenPlayerController` (`@ApplicationContext`).

- **Depende de:** `core:model`, `core:common`, `core:network`, Media3, Compose.
- **Usado por:** `feature:player`, `feature:livetv`, `app-*`.
- **Regla:** reproduce solo URLs directas con decodificación por hardware; sin WebView.
