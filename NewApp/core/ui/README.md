# :core:ui

Composables reutilizables de **HAVEN**. Cada pieza existe porque al menos dos features la
comparten: si solo la usa una feature, vive dentro de esa feature.

- **Depende de:** `core:designsystem` (tokens y tema) y Coil. Los componentes son genéricos
  (`<T>`), así que no necesitan `core:model`.
- **Usado por:** `feature:*`, `app-*`.
- **Regla:** ningún color, tamaño ni familia tipográfica se declara aquí; todo sale del tema.

## Componentes

| Archivo | API pública | Contrato |
|---|---|---|
| `component/HavenFocus.kt` | `rememberHavenFocusScale`, `Modifier.havenFocusScale` | Helpers internos de foco. La escala se anima con `animateFloatAsState` y se aplica en `graphicsLayer`, en la fase de dibujo: no remide ni recoloca. |
| `component/HavenFocusableCard.kt` | `HavenFocusableCard` | Contenedor enfocable plano. Foco = borde sólido de acento (2 dp) + escala 1.05; en reposo, borde de 1 dp. Reserva `focusPadding = 4.dp` para que la escala no se recorte dentro de una `LazyRow`. Sin sombra, sin elevación, sin `blur()`. |
| `component/HavenPosterImage.kt` | `HavenPosterImage`, `HavenImageDefaults` | Poster/backdrop con Coil 3. El hueco se pinta con `SurfaceAlt`, así que cargar, fallar o no tener URL nunca salta el layout. Aspecto 2:3 por defecto (16:9 disponible) y fundido de 120 ms. |
| `component/HavenContentRow.kt` | `HavenContentRow<T>` | Título de sección + `LazyRow`. Envuelve cada ítem en `HavenFocusableCard`, con lo que el foco y el desplazamiento automático quedan garantizados sin lógica extra. `itemKey` opcional para claves estables. |
| `component/HavenHeroCarousel.kt` | `HavenHeroCarousel<T>` | Hero de Inicio: máximo 5 piezas, relevo cada 7 s, transición solo por `alpha` (`Crossfade`). El relevo se pausa mientras el foco esté dentro; si `onClick` es nulo la pieza no se enfoca y el foco lo toman las acciones del llamador. |
| `component/HavenButton.kt` | `HavenButton`, `HavenButtonVariant` | Botón plano con foco propio. `Primary` = relleno cian con contenido `BgPrimary` (7.3:1); `Secondary` = `SurfaceHigh`; `Ghost` = solo borde. Altura mínima 44 dp. |
| `component/HavenLoadingErrorEmpty.kt` | `HavenLoadingErrorEmpty`, `HavenPlaceholderState` | Cargando / vacío / error en una sola pieza. El copy lo aporta el llamador: el módulo no hardcodea textos. En error, la regla roja marca el estado y el mensaje va en `TextSecondary`. |
| `component/HavenPosterCard.kt` | `HavenPosterCard`, `HavenPosterContent` | Tarjeta de póster enfocable (`HavenPosterCard`) y cuerpo reutilizable (`HavenPosterContent`) para filas y rejillas, con título y subtítulo opcionales. |
| `component/HavenContentGrid.kt` | `HavenContentGrid<T>` | Rejilla vertical con `GridCells.Adaptive`; cada celda va dentro de `HavenFocusableCard`, así que el foco D-Pad y el scroll automático salen gratis. |
| `component/HavenTextField.kt` | `HavenTextField` | Campo de texto plano con foco por borde de acento, acciones de teclado y soporte de D-Pad (sin teclado en pantalla). |
| `component/HavenTopBar.kt` | `HavenTopBar` | Cabecera con título, subtítulo y una acción final; sin elevación ni sombra. |
| `component/HavenListRow.kt` | `HavenListRow` | Fila de lista con imagen/icono, título, subtítulo y contenido de cierre; `selected` marca el ítem activo. |
| `component/HavenToggleRow.kt` | `HavenToggleRow` | Fila con interruptor para Ajustes, con el mismo foco plano que el resto. |
| `component/HavenFormat.kt` | `formatHavenDuration`, `havenProgressFraction`, `havenProgressPercent` | Formato compartido de duración y progreso para «Continuar viendo» e historial. |

## Decisiones que estos componentes fijan

- **Foco único:** borde + escala, nunca elevación de Material. Así una tarjeta, un botón y un canal
  se comportan igual en móvil y en TV, y el D-Pad no provoca recomposiciones de layout.
- **Sin animaciones largas:** solo `alpha` (hero, fundido de imagen) y `transform` (escala de foco).
- **Estados siempre pintados:** `HavenPosterImage` y `HavenLoadingErrorEmpty` cubren carga, error y
  vacío con superficies sólidas, sin `shimmer` ni imágenes de relleno.
- **Un solo `LazyRow` por fila:** la lista se virtualiza y Coil recibe el tamaño final de medida,
  clave en 1.5–2 GB de RAM.

## Interacción compartida

La revisión de UI del 6 de diciembre de 2026 incorpora `HavenFilterChip`, compartido por filtros,
categorías de TV, vistas de búsqueda y navegación de Ajustes. Tiene objetivo táctil mínimo de
48 dp, estado seleccionado accesible y foco visible para mando.

Las filas de catálogo conservan el foco con `focusRestorer` y las tarjetas evitan sombras
permanentes y bordes duplicados. Los indicadores del hero tienen objetivos de 48 dp fuera de
la imagen para no tapar sus acciones. Los botones centran su contenido y los interruptores
exponen su estado como interruptor, además de dibujarlo. Carga, vacío y error conservan una
presentación común y acciones de recuperación legibles.

## Pendiente

- Los shells de navegación (riel de TV y barra inferior móvil) viven en `app-mobile`/`app-tv`, no
  aquí: dependen de rutas y destino, no de componentes genéricos.
- Los componentes aún no tienen `@Preview`: para verlos hace falta el módulo `core:testing` con
  Compose UI Test, que hoy no está integrado.
