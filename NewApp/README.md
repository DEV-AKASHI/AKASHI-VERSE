# HAVEN — AkashiVerse nativo

**HAVEN** · «YOUR WORLD OF ENTERTAINMENT».
Reescritura de AkashiVerse en **Kotlin + Jetpack Compose** para móvil y Android TV.
`AkashiVerse` es el nombre del repositorio; la app React (`../app`) sigue siendo la referencia
funcional y visual.

## Estado

v1 debug: las 8 pantallas de feature (`home`, `search`, `detail`, `player`, `livetv`, `favorites`,
`history`, `settings`), shells de móvil y TV, navegación, tema, reproductor Media3 nativo y ajustes
en caliente (listas M3U, «Explorar» + PIN, URL de `peliapi`). Pendiente: compilar y ejecutar en un
equipo con JDK/Gradle (ver `docs/decisiones-pendientes.md`, «Estado de la v1»).

## Requisitos

- JDK 17+
- Android Studio con Android SDK
- Gradle compatible con AGP 9.3.1 (ver `docs/decisiones-pendientes.md`)
- `minSdk 26` · `compileSdk`/`targetSdk` 37

## Hardware objetivo

Xiaomi MiTV-MOOR6 (`venom`), Android TV 11 / API 30, CPU quad-core básica y 1.5–2 GB RAM.
Cero overdraw, sin blur ni sombras; animaciones cortas de `alpha`/`transform`.

## Estructura

```
NewApp/
├── app-mobile/          # APK móvil
├── app-tv/              # APK Android TV
├── core/                # dominio, datos, diseño, player
├── data/
│   ├── providers/       # api, registry, peliapi
│   └── iptv/            # parser, source
├── feature/             # presentación por caso de uso
├── build-logic/         # convention plugins
├── config/              # detekt/ktlint
├── docs/                # arquitectura, ADRs, pendientes
└── gradle/              # version catalog
```

## Documentación

- [Arquitectura y reglas de dependencia](docs/arquitectura.md)
- [Convenciones](docs/convenciones.md)
- [Decisiones pendientes](docs/decisiones-pendientes.md)
- [ADRs](docs/adr/)

## Integración continua

GitHub solo lee workflows desde la raíz del repositorio, así que el pipeline vive en
`../.github/workflows/newapp-ci.yml` y no dentro de `NewApp/`. Compila `:app-mobile` y `:app-tv`
en modo debug cuando cambia `NewApp/**`.

## Reglas rápidas

- `app → feature → core:domain`; `core:data` implementa el dominio. Ninguna feature depende de otra.
- Las features no dependen de `core:data`.
- Un proveedor nuevo es un módulo nuevo, no un cambio en las features.
- Reproducción 100% nativa con Media3: URL directa del stream, **nunca WebView**.
- Ni listas IPTV, ni URLs privadas, ni credenciales en el repositorio.
- Diseño flat y tokens (color, tipografía) solo en `core/designsystem` (ver ADR 0004 y 0005).
