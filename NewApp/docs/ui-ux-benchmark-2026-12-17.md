# HAVEN: análisis comparativo de UI/UX

Fecha: 17 de diciembre de 2026. Encargo: investigación y recomendaciones; no implementación ni instalación.

Método: revisión de documentación pública oficial, código nativo actual y capturas archivadas. Las capturas de liquid-glass son escenas de prueba, no todas corresponden al último APK instalado. La captura archivada `liquid-glass/home-tv.png` está vacía y se excluye como evidencia visual del producto: no demuestra un fallo actual. Las recomendaciones específicas de TV necesitan validación posterior en la última versión ejecutándose en TV real. No se compararon interactivamente las apps competidoras ni se midió rendimiento nuevo.

## Lo que ya existe y debe conservarse

Identidad HAVEN, Atkinson y cian; reproducción Media3 nativa; material glass estático; móvil y TV; perfiles locales; historial, progreso y biblioteca; audio, calidad y subtítulos; temporadas; recomendaciones «Porque viste» y ocultación de recomendaciones; búsqueda predictiva. La configuración de adultos/PIN está fuera de cualquier implementación futura salvo instrucción expresa.

## Hallazgos de HAVEN

- `HomeContent.kt`: orden actual Hero/Bento, filtros y después Continuar viendo. `HomeBento.kt`: hero con el primer elemento de `heroItems`; no cambia según la tarjeta enfocada en otra fila. La composición coloca mucha navegación y promoción antes de la reanudación.
- Captura `liquid-glass/pass2-home-mobile.png`: cabecera, hero y tarjetas de capítulos ocupan casi toda la primera pantalla. El cartel del hero incluye su propio título y se superpone con el título de la UI. El cristal tiene jerarquía consistente, aunque muchas superficies compiten por atención.
- Captura `liquid-glass/pass2-search-mobile.png`: antes de escribir dominan cabecera, buscador, pestañas, filtros, sugerencias e ilustración informativa; hay oportunidad de descubrir contenido mediante portadas reales. La predicción ya existe en el código: no se propone implementarla de nuevo.
- `MediaItem.kt`: hay poster/backdrop/preview, pero no un campo dedicado a logo del título o punto de recorte. `Episode.kt`: hay miniatura, número y temporada, pero no duración/sinopsis propias. Un diseño editorial más rico requiere datos adicionales verificables.
- `HavenContentRow.kt` ya utiliza `focusRestorer`; la oportunidad es comprobar persistencia entre destinos, recargas y episodios, no asumir que todo el foco está ausente.
- Ajustes ofrece pestañas y seis accesos bento simultáneos, seguidos de formularios. Conviene evaluar una entrada compacta por apartado para reducir recorridos, manteniendo estados visibles y accesibilidad.

## Propuestas priorizadas

| Prioridad | Trabajo | Criterio de aceptación |
| --- | --- | --- |
| P1 | Composición de Inicio | Una persona con progreso encuentra pronto Continuar; los módulos bento mantienen su función sin desplazar demasiado el catálogo. |
| P1 | Dirección de imágenes | Backdrop horizontal, poster vertical y miniatura de episodio tienen roles distintos; recortes legibles y asociación correcta de título/temporada. Logo editorial solo cuando exista; fallback tipográfico. |
| P1 | Experiencia propia de TV | Vista previa estática contextual al foco, rutas D-pad predecibles y regreso al mismo elemento. Mantener el riel si funciona; no copiar la posición del menú de otra app por sí sola. |
| P1 | Ficha y episodios | Acción principal clara Ver/Continuar con T/E; temporada actual, progreso y miniaturas específicas. Vista previa y ficha completa se complementan sin duplicar pasos innecesarios. |
| P1 | Estados del reproductor | Preparación, conexión, recuperación y fallo diferenciados; cancelar/reintentar accesibles. Calidad actual y preferencia claramente separadas. No prometer resolución, doblaje o avance sin validación. |
| P2 | Descubrimiento en búsqueda | Portadas reales y búsquedas recientes antes de escribir; resultados agrupados y filtros secundarios progresivos. Alias, actor o idioma dependen de metadatos disponibles. |
| P2 | Recomendaciones/editorial | Mejorar el sistema existente: diversidad, menos duplicados entre filas, razones comprensibles, orden por perfil y colecciones temáticas con catálogo real. Las temporadas no deben generar recomendaciones repetidas de la misma obra. |
| P2 | TV en vivo | Guía Ahora/Después cuando exista EPG fiable, favoritos y últimos canales; regreso rápido a la señal. Sin programación inventada cuando falten datos. |
| P2 | Ajustes y consistencia | Apartados compactos; controles equivalentes con los mismos nombres; conexión/proveedores en una sección avanzada accesible. Acciones principales cerca del pulgar en móvil. |
| P3 | Continuidad entre dispositivos | Evaluar sincronización opcional de perfiles, Mi lista y progreso. Requiere diseño de cuenta/backend; los perfiles actuales son locales. |

Liquid glass y bento se conservan. La intensidad del reflejo y la cantidad de paneles deben responder a la jerarquía; el contenido mantiene el protagonismo. Sin blur en tiempo real, animaciones decorativas ni dependencias pesadas; conservar presupuesto de APK y soporte para hardware modesto.

## Validación necesaria

Comparar antes/después: acciones para retomar, desplazamiento hasta Continuar, pérdida de foco al volver, tiempo hasta el primer fotograma, errores/cambios incorrectos de fuente y duplicados entre filas. Medir en móvil viejo y TV objetivo con redes variables; no atribuir lentitud a internet sin diagnóstico. Revisar 48 dp de objetivo táctil, texto ampliado, TalkBack, contraste sobre imágenes claras y oscuras y todos los estados de carga/error/vacío. Las áreas táctiles efectivas deben comprobarse, incluso cuando el icono visible sea menor.

## Fuentes oficiales consultadas

- Netflix, rediseño de TV (7 mayo 2025): https://about.netflix.com/es/news/unveiling-our-innovative-new-tv-experience
- Netflix Tudum, navegación, información de títulos y My Netflix: https://www.netflix.com/tudum/articles/netflix-new-tv-layout
- Netflix, funcionamiento de recomendaciones: https://help.netflix.com/en/node/100639
- HBO Max, My List y Continue Watching (contenido indexado; la apertura de algunas variantes regionales redirige al selector/ayuda): https://help.hbomax.com/HT/Answer/Detail/000002505
- HBO Max, exploración por género: https://help.hbomax.com/us/Answer/Detail/000002558
- Disney+, navegación por dispositivo y descubrimiento (11 noviembre 2026): https://help.disneyplus.com/en-GB/article/disneyplus-en-mc-navigate-app
- Android TV, lista inmersiva: https://developer.android.com/design/ui/tv/guides/components/immersive-list
- Android TV, foco: https://developer.android.com/design/ui/tv/guides/styles/focus-system
- Android TV, navegación lateral: https://developer.android.com/design/ui/tv/guides/components/navigation-drawer
- Android, accesibilidad y objetivos táctiles: https://developer.android.com/develop/ui/compose/accessibility/api-defaults

Las propuestas de diseño son juicio aplicado a HAVEN. Las fuentes documentan patrones y funciones; no prueban que un cambio concreto produzca una mejora cuantitativa en HAVEN.
