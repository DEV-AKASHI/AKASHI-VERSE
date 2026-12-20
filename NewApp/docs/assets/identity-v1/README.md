# Revisión de perfiles — 18 de diciembre de 2026

Capturas reales de Compose en un emulador Pixel 7 desechable. Móvil: 1080 × 2400; distribución TV: 1920 × 1080, densidad 320. `mobile-profiles-130.png` usa fuente al 130 %. La distribución TV se revisó en el emulador; el rendimiento y mando de un televisor físico quedan por comprobar.

## Procedencia

Los ocho avatares son dibujos originales de esta implementación en `HavenProfileAvatar.kt`, renderizados mediante Canvas nativo. No hay imágenes generadas, fotografías, personajes licenciados ni recursos raster de avatares que se empaqueten en la app. Estos PNG son únicamente documentación y no entran al APK.

Salvo `main-host-picker.png`, las capturas usan `IdentityPreviewActivity`, un contenedor exclusivo de debug protegido por `android.permission.DUMP`, con los mismos componentes de producción. Los nombres Principal/Luna/Mateo/Invitados, correo `demo@example.invalid` y código `ABCD2345` son datos sintéticos. No representan una sesión real de Google ni un código activo. Las comprobaciones de repositorios y transporte usan un fixture de Supabase aislado, separado de la API real.

## Revisión final

**Veredicto: aprobado para revisión del usuario; Google real pendiente de configuración externa.**

- Móvil: selector adaptable y editor con ocho opciones y acciones legibles; fuente al 130 % sin superposición. El texto «Crear perfil» puede ocupar dos líneas.
- TV: selector en fila, selección y foco cian con D-pad; editor en dos columnas con los ocho avatares y acciones en el primer viewport. Se corrigieron el desbordamiento del dibujo y el editor demasiado alto.
- Vinculación: QR y código visibles tanto en móvil como en TV; ambas capturas se decodificaron con ZXing como `HAVEN:LINK:ABCD2345`. Aprobación explícita dentro de HAVEN y mensajes de caducidad.
- Estilo: Atkinson, cristal estático y fondo atmosférico existentes; sin animaciones ni desenfoque en tiempo real.
- Host real: inicio con Principal, entrada al catálogo y reapertura del selector desde Buscar. Atrás recupera Buscar con el estado del menú conservado; la API de catálogo no formaba parte del fixture de cuentas y no se validó reproducción en esta revisión.
- Límites: el escáner físico y Credential Manager con una cuenta real requieren servicios de Google y credenciales OAuth configuradas. No se presentan como verificados.

Registros técnicos y APK: `.tools/identity-v1/` desde la raíz del repositorio; `dist/manifest.json` contiene hashes, tamaño y correspondencia con el código compilado.
