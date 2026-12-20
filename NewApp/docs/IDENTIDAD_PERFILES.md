# Perfiles, cuentas y pantallas vinculadas

Implementación del 18 de diciembre de 2026. Continúa el diseño estático de HAVEN y conserva los datos anteriores del dispositivo.

## Experiencia

- Al abrir la app: «¿Quién va a ver?», hasta cinco perfiles, avatar y nombre. Móvil usa cuadrícula adaptable y TV dispone los perfiles con foco cian. Volver del segundo plano conserva la pantalla activa.
- Crear perfil y Administrar permiten elegir uno de ocho avatares originales, cambiar nombre y eliminar un perfil con confirmación. El perfil Principal local se conserva por compatibilidad con la biblioteca anterior; una cuenta remota mantiene al menos un perfil.
- El perfil se cambia desde el menú móvil, la cabecera del riel de TV o Ajustes → Perfiles y cuenta.
- Los perfiles de invitado permanecen separados de los de cada cuenta. Al cerrar sesión regresan los perfiles locales, con su progreso. No hay importación automática de una biblioteca local a una cuenta distinta.
- Con Google se crea una cuenta al primer acceso. En móvil se utiliza Credential Manager nativo; no se abre una página para vincular pantallas.
- Una pantalla sin sesión genera QR y código. Desde HAVEN con sesión iniciada: Mi cuenta → Vincular otra pantalla → Escanear QR o introducir código → Revisar dispositivo → Confirmar. La otra pantalla entra y muestra los perfiles de esa cuenta.
- Se pueden consultar las sesiones y cerrar una sesión de otro dispositivo. Nombre/avatar y biblioteca pública se guardan por cuenta; el perfil activo sigue siendo una elección independiente en cada pantalla.

## Avatares

Órbita, Zorro solar, Búho lunar, Pixel, Gato cósmico, Nube, Manta estelar y Oso polar. Son ilustraciones vectoriales originales implementadas en `core/ui/component/HavenProfileAvatar.kt`, con colores declarados en el sistema de diseño. Sin imágenes de terceros, descargas, animaciones ni bitmaps de gran tamaño. Los identificadores estables se comparten con la base de Supabase.

## Integración

`NativeIdentity.kt` solicita el ID token a Google con nonce SHA-256. Haven API consume un desafío de un uso y valida el token a través de Supabase Auth; no confía en un usuario indicado por el cliente. Las sesiones HAVEN son opacas, por dispositivo. Los tokens de Supabase permanecen cifrados en el servidor; Android guarda su sesión con Android Keystore.

Las tablas de perfiles y biblioteca usan RLS por propietario. Los RPC validan propietario, límite de perfiles y revisiones; la lectura/escritura REST utiliza el JWT del usuario, sin service_role. El código QR contiene únicamente `HAVEN:LINK:<código>`, nunca credenciales. El código caduca en cinco minutos y necesita confirmación autenticada. La entrega de sesión admite reintento hasta que el dispositivo confirma que la guardó.

La biblioteca sincroniza favoritos VOD públicos, posición de reproducción y episodios vistos, con combinación de cambios y eliminaciones. No transfiere PIN, configuración de adultos, fuentes IPTV ni enlaces de video. Las cuentas no reemplazan los ajustes de audio/calidad locales de cada perfil.

## Estado de la configuración

La app y API incluyen la integración, SQL, variables de ejemplo y un prompt de continuación en `PROMPT_CONFIGURAR_SUPABASE_GOOGLE.md`. Durante este trabajo, el otro agente registró en `memoria.md` que Supabase y Haven API ya comparten CachyOS, que aplicó la migración y aprobó las pruebas RLS y de denegación para `anon`. No se repitieron operaciones remotas desde esta revisión.

Siguen pendientes los clientes OAuth Web/Android de Google Cloud y la prueba real de Google. Hasta configurar el Client ID, el servicio devuelve `enabled:false` y los perfiles locales funcionan normalmente. No se finge un acceso a Google. Supabase puede usar HTTP únicamente sobre loopback cuando comparte máquina con la API; los dispositivos acceden a Haven API mediante HTTPS. Las sesiones se fijan a la URL de la API: si cambia un túnel temporal, es necesario volver a iniciar sesión.

Los escáneres y el selector de Google dependen de servicios de Google compatibles. El código manual permite vincular una TV o móvil que no tenga escáner disponible; el primer acceso a la cuenta requiere un móvil con Google configurado. El modelo del escáner se descarga mediante Google Play Services cuando es necesario.

El test `supabase/tests/identity-rls.sql` conserva la comprobación reproducible de aislamiento y hace rollback de sus datos temporales. El prompt permite continuar desde el estado registrado, sin reinstalar Supabase ni perder usuarios existentes.

## Verificación local

Se compilan móvil y TV; 291 pruebas Android/Kotlin/JVM y 118 Node aprobadas. Las pruebas Node cubren caducidad, autorización, aislamiento entre cuentas, revisión de biblioteca, cancelación durante aprobación, recuperación de sesiones y cifrado/persistencia. Cuatro comprobaciones nativas con Room y HTTP aprobaron en un emulador aislado: separación de invitado/cuenta, autorización por código, sincronización del minuto exacto/favoritos/vistos y revocación con rechazo de acceso entre cuentas.

La revisión nativa y los registros están en `.tools/identity-v1/`; las capturas revisadas y su procedencia, en `docs/assets/identity-v1/`. Los QR renderizados de móvil y TV se decodificaron como `HAVEN:LINK:ABCD2345`. Los dobles de Supabase y tokens de prueba solo existen en fixtures aislados de debug, nunca en las rutas reales de producción. El escáner físico y el acceso real a Google quedan pendientes de la configuración externa. No se instaló nada en el móvil del usuario.
