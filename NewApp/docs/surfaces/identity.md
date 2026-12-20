# Perfiles y acceso

## Direction contract

THESIS: elegir quién mira antes del catálogo y vincular la pantalla grande desde el móvil sin escribir contraseñas con D-pad.

OWN-WORLD: HAVEN conserva cristal estático, fondo oscuro, cian y Atkinson. Avatares originales en vector, sin imágenes remotas ni personajes licenciados; el acento y el borde identifican selección/foco.

STORY: elegir perfil, administrar nombre/avatar o entrar a una cuenta. El invitado conserva sus datos; la cuenta muestra sus propios perfiles en cada dispositivo.

FIRST VIEWPORT: nombre HAVEN, «¿Quién va a ver?», perfiles con avatar grande y nombre, Crear perfil y Administrar. Móvil usa cuadrícula adaptable; TV una fila con foco visible. Acceso coloca QR y código junto a pasos breves y estado de espera/caducidad.

FORM: seed: none (pinned). «perfiles estilo Netflix», dentro del mundo de «liquid glass» estático ya aprobado. No se cambia identidad ni se añaden animaciones.

FINISH: unreviewed and undocumented is unfinished; this build ends with the finish review, the verdict, DESIGN.md, and every shipping raster carrying its provenance

## Finish review

Revisado el 18 de diciembre de 2026: selector móvil normal y fuente al 130 %, editor de ocho avatares, selector/foco/edición TV, QR/código y aprobación. Se corrigieron el recorte del dibujo y la altura del editor de TV. Las acciones del editor de TV quedan visibles en el primer viewport. Se verificó el host real al iniciar, seleccionar Principal, abrir perfiles desde Buscar y volver con Atrás conservando la navegación.

Veredicto: implementación aprobada para revisión del usuario. APK móvil 29,73 MB y TV 27,56 MB; compilaciones correctas, 291 pruebas JVM, 118 Node y cuatro comprobaciones nativas aprobadas. La autenticación real con Google y el escáner físico siguen pendientes de sus credenciales/dispositivos compatibles. Supabase/RLS fueron configurados por el otro agente según `memoria.md`.

`DESIGN.md`, `docs/IDENTIDAD_PERFILES.md` y `docs/assets/identity-v1/README.md` registran el diseño final, las limitaciones y la procedencia de las capturas. Los avatares que entran al APK son vectores Canvas originales, no recursos raster.
