# Convenciones de HAVEN (NewApp)

## Nombres

- Producto: **HAVEN** (visible en `strings.xml`). `AkashiVerse` es solo el repositorio.
- Paquete base provisional: `com.akashiverse` (pendiente de confirmar).
- Paquete de módulo: `com.akashiverse.<capa>.<nombre>` (p. ej. `com.akashiverse.core.model`).
- Módulos Gradle en kebab-case: `:feature:livetv`, `:core:designsystem`, `:data:providers:peliapi`.
- Namespace Android = paquete del módulo.
- Prefijo de recursos: lo calcula el convention plugin a partir de la ruta (`core:ui` → `core_ui_`).

## Estructura de una feature

```
feature/<nombre>/src/main/kotlin/com/akashiverse/feature/<nombre>/
└── presentation/
    ├── common/     # estado, acciones, ViewModel y cuerpo compartido
    ├── mobile/     # pantallas Material 3
    └── tv/         # pantallas para TV (core:ui + HavenSpacing.Tv)
```

La navegación vive en `app-mobile` y `app-tv` (`HavenRoutes` + `NavHost`); las features solo exponen
callbacks (`onOpenMedia`, `onPlay`, `onBack`) y no conocen rutas ni otras features.

## Dependencias

- `feature` no depende de otra `feature` ni de `core:data`.
- Solo `app-*` conoce todas las features.
- Los modelos que cruzan módulos viven en `core:model`.
- Los DTOs de red se quedan en `core:network` y se mapean antes de salir.
- `data/providers/*` y `data/iptv/*` no conocen features.

## Código

- Kotlin oficial, 4 espacios, máximo 120 columnas (`.editorconfig`).
- Sin wildcard imports.
- Comentarios solo para decisiones no evidentes; el nombre debe explicar el resto.
- `StateFlow` para estado; `Channel` para eventos de una sola vez.
- Errores explícitos: no se propaga `Throwable` crudo a la UI.
- Prohibido hardcodear URLs privadas, listas IPTV, tokens o credenciales.
- Navegación: **Navigation Compose**.
- Reproducción: **Media3/ExoPlayer** con URL directa; **prohibido WebView**.
- Color y tipografía solo como tokens de `core:designsystem`.
- `tv-material` se declara en `app-tv`; hoy no se usa (las pantallas TV se apoyan en Material 3 y
  `core:ui`). Retirarlo o adoptarlo es una decisión pendiente por el coste en el APK.
- Regla de tamaño: el APK no debe superar 50 MB (máximo 100 MB); `release` mantiene R8 y
  `shrinkResources` activos.

## Tests

- Unitarios en `src/test`, instrumentados en `src/androidTest`.
- Fakes y reglas compartidas en `core:testing`.
- Cada repositorio nuevo debe tener al menos un test de mapeo o de contrato.

## Git

- Commits en imperativo y con alcance: `feat(newapp): ...`, `fix(newapp): ...`, `docs(newapp): ...`.
- No mezclar cambios de `app/` con cambios de `NewApp/`.
