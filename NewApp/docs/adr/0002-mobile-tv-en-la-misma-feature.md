# ADR 0002 — Variantes móvil y TV dentro de cada feature

- **Estado:** aceptado
- **Fecha:** 2026-11-16

## Contexto

Móvil y TV comparten estado, casos de uso y datos, pero difieren en interacción (touch vs D-pad),
tipografía, foco y librería de Material (`material3` vs `androidx.tv.material3`).

## Decisión

Cada `feature/*` organiza su presentación en:

```
presentation/
├── common/   # estado, acciones, ViewModel, lógica de presentación
├── mobile/   # pantallas Material 3
└── tv/       # pantallas Compose for TV
```

`core:designsystem` expone tokens y tema para ambas superficies; `core:ui` solo componentes
realmente compartidos.

## Alternativas descartadas

- **Módulos separados `feature/x-mobile` y `feature/x-tv`:** duplica 8 features y multiplica el
  mantenimiento sin beneficio mientras la UI sea joven.
- **Una sola UI adaptativa:** insuficiente; foco, overscan y D-pad no se resuelven con window size
  classes.

## Consecuencias

- Una feature compila ambas variantes; cada app solo invoca la suya.
- Riesgo de que TV arrastre dependencias móviles; se controla manteniendo `androidx.tv` fuera de
  `core:designsystem` hasta implementar la UI TV.
- Si una feature diverge mucho, se puede extraer a módulos separados sin cambiar contratos.
