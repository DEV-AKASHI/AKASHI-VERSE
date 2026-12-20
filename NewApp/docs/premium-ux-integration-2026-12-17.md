# HAVEN: integración del análisis de UI/UX

Implementación sobre el estado liquid-glass-v3 y las actualizaciones internas existentes. Conserva Atkinson, cian y cristal estático; no añade blur en tiempo real, animaciones ni paquetes pesados. El análisis de referencia está en `ui-ux-benchmark-2026-12-17.md`.

## Comportamiento integrado

- Inicio móvil: hero compacto, Continuar viendo antes de novedades y filtros, accesos separados de capítulos de series/anime. Se conservan las rutas directas al episodio nuevo.
- Inicio TV: cabecera contextual al foco, imágenes horizontales cuando existen y altura estable al cambiar entre títulos. Con fuente muy grande, la cabecera se desplaza con el catálogo. Se conservan el riel y los restauradores de foco existentes.
- Imágenes: un poster vertical permanece en una franja lateral cuando no hay backdrop. No se transforma un cartel en una imagen horizontal estirada. La disponibilidad y resolución originales siguen dependiendo de los metadatos de la fuente.
- Descubrimiento: portadas reales y búsquedas recientes antes de escribir; predicción visual; recomendaciones intercaladas por tipo y menos repeticiones por obra. «Porque viste» requiere recomendaciones relacionadas disponibles, no solo una etiqueta inferida. La agrupación de temporadas por título se utiliza únicamente para presentación, nunca para resolver video.
- Fichas: Ver/Continuar/Siguiente con temporada y episodio; duración y sinopsis de episodio cuando la API las entrega. Se evitan acciones y sinopsis duplicadas.
- Reproductor: búsqueda de fuente, preparación, conexión, cambio de configuración y recuperación diferenciados; opción de cancelar y volver. Los errores tienen prioridad sobre banderas de carga obsoletas. No se cambia el motor ni se promete una resolución ausente.
- Ajustes: «Apartado» abre un selector y muestra un solo grupo de controles. Los controles existentes siguen conectados; adultos y PIN conservan su implementación.
- Canales: Todos/Favoritos/Recientes, favoritos con foco independiente y nombre de señal actual independiente del filtro. Recientes pertenece al perfil activo.

## Guía opcional

En Ajustes → Fuentes se puede configurar una URL HTTPS XMLTV, actualizarla o quitarla. Ahora/Después exige coincidencia exacta entre `tvgId` y el identificador de la guía. Si faltan datos, se conserva la presentación normal del canal.

El lector procesa XML por streaming, limita tamaño descomprimido a 8 MiB y 50.000 programas, conserva una ventana temporal acotada y rechaza DTD/entidades externas y fechas inválidas. No se incorpora ninguna fuente de programación predeterminada ni se inventan horarios. La descarga tiene timeout y conserva la guía anterior si la actualización falla.

## Continuidad opcional entre dispositivos

Ajustes → General → Continuar en otro dispositivo permite generar un código de ocho dígitos y vincular otro perfil local a la misma Haven API. El código vence en cinco minutos y es de un solo uso. No requiere cuenta ni incluye configuración del perfil.

Se transfieren favoritos VOD públicos, progreso exacto y episodios vistos; se combinan las bibliotecas iniciales y después se respetan eliminaciones y cambios locales durante las peticiones. No se transfieren PIN, configuración de adultos, canales, listas IPTV, credenciales ni URLs de reproducción. Desvincular conserva los datos locales.

El cliente usa HTTPS, vincula sus credenciales a la URL de API elegida, cifra las credenciales y la base de comparación con Android Keystore y no usa interceptores de logging. Sin conexión, la biblioteca local sigue operativa. El servidor guarda hashes de tokens y una instantánea en `haven-api/.cache/library-sync.json`; no borrar ese archivo si se desea conservar la vinculación al reiniciar. Las escrituras usan revisión y persistencia atómica; códigos y respuestas no se cachean. Límites iniciales: 50 bibliotecas, ocho dispositivos por biblioteca, 500 favoritos, 500 registros de progreso y 10.000 episodios vistos; bibliotecas inactivas caducan a los 30 días. Es una función personal opcional, sin servicio de cuentas ni escalado multiusuario.

## Verificación

- Node: 97 pruebas aprobadas, incluidos contrato HTTP, autenticación por token, límites de vinculación, caducidad, eliminación, conflictos, rollback y persistencia tras reiniciar.
- Android/Kotlin/JVM: 278 pruebas en 65 suites, sin fallos, incluyendo `:core:model:test`. Se compilan ambos APK debug.
- Android en emulador desechable: XMLTV con el lector real de Android y rechazo de DTD; dos bases Room y preferencias aisladas vinculadas por HTTP; progreso, vistos, unión inicial, eliminación, separación por perfil y desvinculación sin pérdida local.
- Revisión visual con composables de producción en emulador: Inicio, búsqueda, selector de apartados y Reproducción. Se corrigieron el recorte del contador de novedades y la medición de la imagen del hero. Las capturas directas se usan cuando UIAutomator falla en el emulador; los errores de esa herramienta se conservan en sus logs y no se cuentan como pruebas aprobadas.
- Capturas revisadas: `docs/assets/premium-ux/`. Inicio móvil con imagen y texto al 130 %, disposición TV a 1920×1080 y foco cian sobre Continuar viendo con cambio del título/imagen contextual. Son composables compartidos ejecutados en un emulador Android, no una certificación en TV física. La conexión ADB aislada volvió a quedar offline durante capturas posteriores; esas capturas incompletas no se incluyen como evidencia.
- Artefactos: `.tools/premium-ux/dist/app-mobile-debug.apk` y `app-tv-debug.apk`, ambos bajo 28 MB. `manifest.json`, `SHA256SUMS.txt` y `source-manifest.json` registran tamaños, hashes y correspondencia exacta de 413 archivos de código/configuración con la copia compilada. `.env` y `local.properties` coinciden, sin cambios en la URL pública.

No se instala en el teléfono físico ni se inicia, reinicia o detiene la API de producción. Las pruebas controladas no certifican fuentes externas, 4K ni rendimiento en el móvil viejo o la TV física; esas verificaciones requieren los dispositivos y fuentes reales.
