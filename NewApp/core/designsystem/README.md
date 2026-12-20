# :core:designsystem

Tokens, tema y recursos visuales de **HAVEN**. Sin lógica de negocio ni acceso a datos.

- **Depende de:** solo Compose (`androidx.compose.material3`, `ui`, `foundation`).
- **Usado por:** `core:ui`, `feature:*`, `app-*`.
- **Regla:** ningún color, tamaño ni familia tipográfica se declara fuera de este módulo.

## Archivos

| Ruta | Contenido |
|---|---|
| `theme/HavenColors.kt` | Los 12 tokens de color. Única fuente de color en Kotlin. |
| `theme/HavenTypography.kt` | Familia Atkinson Hyperlegible + las 15 voces de Material 3. |
| `theme/HavenTheme.kt` | `HavenTheme`, `HavenSpacing`, `HavenFocusTokens`, formas y esquema Material 3. |
| `res/values/haven_colors.xml` | Espejo XML de la paleta para los `VectorDrawable`. |
| `res/drawable/ic_haven_logo.xml` | Isotipo vectorizado (108 x 108 dp, sin fondo). |
| `res/font/atkinson_hyperlegible_{regular,bold}.ttf` | Atkinson Hyperlegible 400/700 (OFL). |

## Tokens de color

Contraste calculado contra `BgPrimary` (#111827).

| Token Kotlin | Recurso XML | Hex | Rol | Contraste |
|---|---|---|---|---|
| `BgPrimary` | `haven_bg_primary` | `#111827` | Fondo principal | - |
| `SurfaceBase` | `haven_surface_base` | `#1F2937` | Menú lateral, barra inferior, contenedores | 1.2:1 |
| `SurfaceAlt` | `haven_surface_alt` | `#2A3342` | Tarjetas, paneles, hueco de imagen | 1.4:1 |
| `SurfaceHigh` | `haven_surface_high` | `#374151` | Superficie alta, botón secundario | 1.7:1 |
| `Border` | `haven_border` | `#4B5563` | Bordes, divisores, deshabilitados | 2.35:1 |
| `AccentPrimary` | `haven_accent_primary` | `#06B6D4` | Foco de D-Pad, CTA, marca | 7.3:1 |
| `AccentBright` | `haven_accent_bright` | `#00E5FF` | Logo y detalles de alto contraste | 11.5:1 |
| `TextPrimary` | `haven_text_primary` | `#F9FAFB` | Texto principal | 17.0:1 |
| `TextSecondary` | `haven_text_secondary` | `#9CA3AF` | Metadatos, eslogan, texto de apoyo | 7.0:1 |
| `StatusSuccess` | `haven_status_success` | `#10B981` | En vivo / éxito | 7.0:1 |
| `StatusError` | `haven_status_error` | `#EF4444` | Error | 4.7:1 |
| `StatusWarning` | `haven_status_warning` | `#F59E0B` | Advertencia | 8.3:1 |

Notas de uso:

- `Border` y las superficies no son colores de texto: `#4B5563` sobre `#111827` no llega a 3:1.
- `StatusError` como texto llega justo a 4.7:1: se usa como marca gráfica (regla de 2 dp) y el
  mensaje completo va en `TextSecondary` (7.0:1), que se lee mejor en líneas largas.
- Texto claro sobre `AccentPrimary` da 2.4:1. Todo relleno cian usa `BgPrimary` como contenido:
  es la razón de `onPrimary = BgPrimary` en el esquema de Material 3.

## Tipografía

Familia única: **Atkinson Hyperlegible** (Braille Institute, SIL OFL 1.1; licencia en
`docs/assets/OFL-AtkinsonHyperlegible.txt`). Solo existen dos pesos reales, 400 y 700: la escala
no pide Medium ni SemiBold a propósito, porque el sistema los sintetizaría.

| Voz | Tamaño / interlineado | Peso | Uso |
|---|---|---|---|
| `displayLarge` | 57 / 64 | 700 | Hero de TV |
| `displayMedium` | 45 / 52 | 700 | Hero de móvil |
| `displaySmall` | 36 / 44 | 700 | Cifras grandes |
| `headlineLarge` | 32 / 40 | 700 | Título de detalle |
| `headlineMedium` | 28 / 36 | 700 | Título de sección destacada |
| `headlineSmall` | 24 / 32 | 700 | Cabecera de pantalla |
| `titleLarge` | 22 / 28 | 700 | Título de panel |
| `titleMedium` | 18 / 24 | 700 | Título de fila |
| `titleSmall` | 16 / 22 | 700 | Título de tarjeta |
| `bodyLarge` | 16 / 24 | 400 | Texto de lectura |
| `bodyMedium` | 14 / 20 | 400 | Sinopsis, metadatos largos |
| `bodySmall` | 12 / 16 | 400 | Metadatos mínimos |
| `labelLarge` | 14 / 20 | 700 | Botones |
| `labelMedium` | 12 / 16 | 700 | Etiquetas |
| `labelSmall` | 12 / 16 + 0.5 sp | 700 | Badges y "EN VIVO" |

Las pantallas de TV viven en un lienzo de ~960 x 540 dp, así que un mismo `sp` ya ocupa casi el
doble del alto de pantalla que en un teléfono. En TV se promueven voces (título en lugar de
cuerpo) en vez de inflar tamaños. Suelo: 12 sp; 16-18 sp para lectura en TV.

## Espaciado y foco

`HavenTheme.spacing` expone la escala `xxs..xxxl` más `gutter`. `app-tv` pasa `HavenSpacing.Tv`
(48 dp de margen para overscan); `app-mobile` usa la escala por defecto (16 dp).

`HavenTheme.focus` fija el tratamiento de D-Pad: borde sólido de 2 dp en `AccentPrimary`, borde de
1 dp en reposo y escala 1.05 en 120 ms.

Reglas de rendimiento (criticas para MiTV-MOOR6 / Android TV 11):

- Cero `blur()`, cero sombras, cero `elevation` difuminada.
- La escala se aplica con `graphicsLayer`, en la fase de dibujo: no remide ni recoloca vecinos.
- Única animación permitida: `alpha` y `transform`. Nada de animar color, tamaño ni posición.

## Usar el tema

```kotlin
HavenTheme {            // móvil
    App()
}

HavenTheme(spacing = HavenSpacing.Tv) {   // televisión
    App()
}
```

## Logo

`ic_haven_logo.xml` es el isotipo vectorizado desde `docs/assets/haven_logo_ref.jpg`: dos slabs
inclinados, travesaño descendente y cuna de reproducción en cian. Se conservo la inclinación
original (107/186) en todos los bordes y se regularizaron los vértices detectados en la imagen.

- El dibujo ocupa 100 de 108 dp y no lleva fondo, para poder montarse sobre cualquier superficie.
- El icono adaptativo lo reutiliza con un `<inset>` de 25 dp (`app-mobile`, `app-tv`): el trazado
  vive una sola vez.
- `app-tv` declara además `tv_banner.xml` (320 x 180 dp) con isotipo + wordmark + eslogan. Las
  letras del banner se trazaron desde los TTF con fontTools, no se dibujaron a mano.

## Pendiente

- Pesos intermedios (Medium/SemiBold): evaluar Atkinson Hyperlegible Next antes de simular pesos.
- `tv-material` sigue viviendo solo en `app-tv`; este módulo no lo arrastra.
