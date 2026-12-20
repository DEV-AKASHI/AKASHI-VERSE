# ADR 0001 — Multi-módulo Gradle con dos apps

- **Estado:** aceptado
- **Fecha:** 2026-11-16

## Contexto

AkashiVerse se reescribe en Kotlin nativo para dos superficies (móvil y Android TV) que comparten
modelo de dominio, datos y diseño. La app React actual mezcla responsabilidades y no escala a TV.

## Decisión

- Un proyecto Gradle con **version catalog** y `build-logic/` con convention plugins.
- Dos aplicaciones independientes: `app-mobile` y `app-tv`.
- Módulos `core/*` compartidos, `feature/*` por caso de uso y `data/*` por integración.
- Esta estructura sigue la guía de `claude-android-ninja` (multi-módulo con dependencias
  unidireccionales), adaptada a los nombres y superficies de AkashiVerse.

## Consecuencias

- Builds incrementales y límites de dependencia verificables.
- Las apps no comparten `Activity`: cada una compone su propio grafo.
- Los cambios de toolchain se hacen en `build-logic`, no módulo a módulo.
- Coste inicial mayor de configuración, compensado por aislamiento de proveedores y TV.
