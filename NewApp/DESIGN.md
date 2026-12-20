# HAVEN — Bento y cristal líquido estático

Dirección fijada por el usuario: bento grid con apariencia **liquid glass** marcada y elegante en móvil y Android TV, **sin animaciones** ni desenfoque en tiempo real.

## Sistema de material estático
- **Lienzo atmosférico estático (`havenBackdrop`)**: fondo obsidiana profundo (`#080C14`) con halos radiales suaves y estáticos en cian profundo (`#0A4D68`) y zafiro (`#152A4E`) que permiten percibir la translucidez real de los paneles de cristal sin blur ni animación.
- **Cuatro niveles semánticos (`HavenGlassStyle`)**:
  - `Chrome`: cápsula superior, barra inferior flotante, riel lateral TV y barra del reproductor (translucidez media, reflejo especular superior más marcado y bisel luminoso superior-izquierdo).
  - `Panel`: módulos bento, filas de listas y tarjetas destacadas (translucidez equilibrada, reflejo diagonal suave y rebote interno cian sutil).
  - `Control`: chips de filtro, pills activos, botones secundarios y campos de texto.
  - `Overlay`: diálogos, selectores, vista previa flotante y ajustes del reproductor (mayor opacidad para asegurar contraste ≥10:1 sobre video).
- **Sin cajas dentro de cajas**: los botones de iconos dentro de barras de vidrio (`HavenGlassIconButton`), las pestañas inactivas del dock/riel y las opciones inactivas de diálogos no llevan bordes redundantes en reposo; solo el elemento activo o enfocado destaca.
- **Identidad conservada**: Atkinson Hyperlegible (regular y negrita), acento cian (`#06B6D4` / `#00E5FF`), foco D-pad instantáneo de 2 dp en `#00E5FF` sin zoom, objetivos táctiles ≥ 48 dp.

## Composición
- **Inicio móvil**: hero compacto, Continuar viendo y después accesos bento de capítulos nuevos, filtros y catálogo. El progreso tiene prioridad sobre la promoción. Metadatos en una línea abierta; el cartel vertical no se estira para simular una imagen horizontal.
- **Inicio TV**: matriz 2:1 con cabecera estática contextual al elemento enfocado y accesos compactos a novedades. El catálogo usa imágenes 16:9 cuando están disponibles. Con texto muy grande, la cabecera pasa al área desplazable para dejar espacio al contenido.
- **Ajustes**: selector compacto «Apartado» y un solo grupo de controles a la vez. Conexión mantiene la URL HTTPS pública de Haven API; Fuentes incluye la guía XMLTV opcional. General ofrece vinculación opcional por código de biblioteca pública y progreso por perfil. Configuración de adultos/PIN intacta.
- **Descubrimiento**: búsqueda inicial con portadas reales y búsquedas recientes; predicciones visuales y filtros secundarios. Recomendaciones diversificadas por obra; «Porque viste» requiere relación disponible en el catálogo.
- **Ficha y reproducción**: acción principal con temporada y episodio, metadatos de episodio cuando existen y estados diferenciados de preparación, conexión y recuperación, con salida accesible.
- **TV en vivo**: Todos, Favoritos y Recientes; programación Ahora/Después solo con coincidencia exacta de identificador XMLTV y horario válido. Los controles de canal y favorito tienen focos independientes.
- **Búsqueda, Mi lista, Ficha y Reproductor**: cápsula de búsqueda unificada de cristal, chips consistentes, vista previa flotante de cristal y controles/diálogos del reproductor con bisel luminoso y foco D-pad nítido.

## Perfiles y cuentas

- Al iniciar, «¿Quién va a ver?» pone los avatares y nombres antes del catálogo. Cuadrícula adaptable en móvil y fila de hasta cinco perfiles en TV. El foco cian y la selección son visibles y tienen semántica accesible.
- Ocho avatares originales dibujados en Canvas, recortados a su tarjeta: Órbita, Zorro solar, Búho lunar, Pixel, Gato cósmico, Nube, Manta estelar y Oso polar. Sin archivos raster, descargas ni animaciones.
- Editor móvil vertical; editor TV con vista previa a la izquierda y nombre, ocho opciones compactas y acciones a la derecha. El contenido sigue siendo desplazable con texto grande.
- La cuenta es opcional. Los perfiles locales conservan biblioteca y ajustes. Google usa el selector nativo; una TV muestra QR/código y el móvil autenticado revisa y confirma dentro de HAVEN. No se abre una web de activación.
- QR y código tienen la misma prioridad visual. El código manual cubre dispositivos sin escáner; caducidad, espera, confirmación y revocación son estados explícitos. El acceso conserva el lenguaje de cristal estático y el contraste de los controles.
- Volver desde el selector abierto en el menú recupera la pantalla previa; cambiar de perfil mantiene estados de navegación independientes. Adultos y PIN conservan su configuración existente.

## Verificación de perfiles

Capturas revisadas en `docs/assets/identity-v1/`, incluyendo móvil con texto al 130 %, editor de TV y foco D-pad. El registro de procedencia acompaña las capturas. La implementación y límites externos de Google se describen en `docs/IDENTIDAD_PERFILES.md`.

## Verificación general
Comprobar móvil vertical/horizontal, distribución TV, texto al 130 %, navegación con D-pad, tamaño de ambos APK < 50 MB y acceso HTTPS a Haven API por internet sin depender de `adb reverse` ni IP local.
