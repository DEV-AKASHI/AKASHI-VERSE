# HAVEN: entrega bento y cristal estatico

Inicio modular en movil y TV, navegacion flotante y paneles de cristal mediante tintes, degradados y bordes. Sin blur en tiempo real, zoom de foco ni fundidos de imagen. Atkinson y paleta HAVEN conservados.

Ajustes con seis accesos por tema, formularios conectados al repositorio, control de texto y subtitulos. Los ajustes publicos pendientes se completaron; la configuracion de adultos/PIN conserva su implementacion.

API: presupuesto de respuesta HTTP, cancelacion por desconexion, respuestas JSON consistentes, trabajo compartido con vencimiento y correccion de cache. Los avances exigen identidad completa; una coincidencia ambigua no se reproduce.

## Validacion

- Android: 247 pruebas en 55 suites; API: 82 pruebas, cero fallos.
- 6 comprobaciones con ExoPlayer, Room y SharedPreferences reales en emulador API 36 con video original de pruebas.
- Revision tactil y D-pad, texto al 130%, idioma prioritario, estilo de subtitulos persistente y calidad seleccionada real.
- Ambos APK debug compilados; codigo/configuracion fuente cotejados con el snapshot. Sin dependencias nuevas de produccion.
- Sin instalar en movil fisico ni iniciar/reiniciar la API de produccion. La prueba de proveedores reales y rendimiento en TV fisico sigue pendiente.

## Artefactos

- mobile: 26,399,022 bytes; SHA256 `CE48A3CD3F89008B425919646F76193C755FD5CA68DD689E66D6D4DD5BB85075`.
- tv: 26,774,861 bytes; SHA256 `CB73F24DD3FD1D3290F769325BA654D7EE917FE64E222410F61F5913252977D2`.

Ubicacion: `.tools/bento-glass/dist/`. Capturas: `NewApp/docs/assets/bento-glass/`.

La mejor resolucion depende de las pistas compatibles ofrecidas por la fuente/dispositivo. No se comprobo disponibilidad 4K externa. La sincronizacion no puede cambiar subtitulos incrustados en la imagen; formatos especiales y anuncios multiperiodo requieren validacion adicional.

Para la siguiente prueba, el usuario debe encender haven-api manualmente. Enviar este debug al movil solo tras su aviso.
