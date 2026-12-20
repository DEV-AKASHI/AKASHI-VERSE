# ADR 0004 — Estilo visual y navegación

- **Estado:** aceptado
- **Fecha:** 2026-11-16

## Contexto

NewApp corre en móvil y en Android TV, incluidos equipos de gama baja. La UI debe ser barata de
dibujar (sin sombras, blur ni overdraw alto) y el foco del D-Pad debe ser inequívoco a 10 pies.
La app React no resuelve bien la navegación por foco; aquí se decide desde el inicio.

## Decisión

### Estilo

- Flat / Flat 2.0 + minimalismo: superficies sólidas, sin sombras ni blur en tiempo real.
- Animaciones cortas y solo de `alpha` y `transform`.
- Foco D-Pad: borde de color + escala leve (~1.05×). Nunca sombras ni glow.

### Color

Tokens en `core:designsystem` (únicos autorizados):

| Token | Hex |
|---|---|
| `gray-600` | `#4B5563` |
| `gray-700` | `#374151` |
| `surface-alt` | `#2A3342` |
| `gray-800` | `#1F2937` |
| `gray-900` | `#111827` |

`#4B5563` sobre `#111827` no alcanza contraste de texto: se usa solo en bordes y superficies.
Acento, texto y estados quedan pendientes (`docs/decisiones-pendientes.md`).

### Navegación

- **TV:** riel lateral overlay siempre visible, colapsado a íconos (~72 dp). Se expande con ← en el
  borde izquierdo del contenido, no roba el foco y lo devuelve al último elemento. Atrás: contenido
  profundo → anterior; raíz → abre menú; menú abierto → confirmar salida.
- **Móvil:** barra inferior con los mismos destinos.
- **Destinos:** Inicio · Buscar · Anime/Series/Películas · TV en vivo · Mi lista · Ajustes.
- **Inicio:** hero en carrusel (pausa al recibir foco, 6–8 s, transición por `alpha`, máx. 5 ítems)
  y filas horizontales.

## Consecuencias

- `core:designsystem` es la única fuente de color, tipografía y foco.
- El rendimiento manda: cualquier efecto nuevo debe justificar su coste en TV.
- El foco se valida con D-Pad real o ADB (`android-tv-skill`), no solo en preview.
- La elección de librería de navegación (Navigation Compose) no altera estos patrones.
