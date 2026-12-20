# Prompt para el agente de la laptop con Supabase

Copia el siguiente encargo al otro agente. Los archivos SQL y de ejemplo citados deben estar disponibles en esa laptop: sincroniza el repositorio o cópialos antes. No sustituyas los contratos por una implementación inventada.

---

Vas a configurar la Supabase local de esta laptop para las cuentas de HAVEN, app Android nativa para móvil y TV. La app y Haven API ya incorporan perfiles, avatares, acceso nativo con Google y autorización de otros dispositivos mediante QR/código **dentro de HAVEN**. Tu tarea es conectar esa implementación al servicio real.

**Continuación, no reinstalación:** `memoria.md` registra que el agente de CachyOS ya configuró Supabase y Haven API en la misma máquina (`192.168.1.223`), aplicó esta migración y aprobó RLS/denegación para `anon`. Google Cloud sigue pendiente. Verifica ese estado primero y conserva los cambios. Las rutas registradas son `/home/akashid/supabase-local/supabase/docker/`, `/home/akashid/haven-api/` y el auxiliar privado `/home/akashid/haven-ops/enable-google-accounts.sh`. No ejecutes migraciones ni regeneres claves innecesariamente.

Trabaja hasta verificar lo que puedas con acceso real. Conserva usuarios, tablas y volúmenes existentes. Inspecciona primero la versión, el método de instalación y la configuración actual; adapta los nombres de variables al compose real. No borres ni reinstales la base de datos. Guarda cualquier copia de configuración con secretos en archivos locales privados; entrega valores públicos y rutas de archivos, no secretos en el chat.

## Archivos que debes usar

- `haven-api/supabase/migrations/202612180001_haven_accounts.sql`
- `haven-api/supabase/tests/identity-rls.sql`
- `haven-api/accounts.env.example`
- `NewApp/docs/IDENTIDAD_CERTIFICADO_DEBUG.md`: huellas públicas verificadas del debug actual; vuelve a comprobarlas si se usa otro APK/keystore.
- Contratos implementados: `haven-api/src/routes/accounts.routes.js`, `services/accounts.service.js`, `services/supabase-account.service.js`.
- Cliente Android: `NewApp/app-mobile/src/main/kotlin/com/akashiverse/mobile/NativeIdentity.kt` y `NewApp/core/data/.../AccountRepositoryImpl.kt`.

Los archivos `.tools/identity-v1/qa-server.cjs` y las activities de debug son exclusivamente pruebas controladas. No los uses como servidor real ni aceptes tokens de prueba en producción.

## 1. Conectividad

Si Supabase y **haven-api** comparten máquina, conserva el gateway privado `http://127.0.0.1:8000`: la API acepta HTTP sobre loopback también en producción. No expongas Supabase para este flujo nativo. Si están en máquinas distintas, utiliza una URL HTTPS estable del gateway, sin añadir `/auth/v1` a la base. Usa el dominio/túnel real del usuario. Los teléfonos y TV llaman a Haven API, no necesitan recibir claves de Supabase.

Comprueba desde Haven API que el gateway y `/auth/v1/health` responden. Configura certificado/proxy solamente si hace falta una conexión remota. Studio y Postgres permanecen privados. Si el otro equipo no está a tu alcance, deja la comprobación remota marcada como pendiente y proporciona los comandos y valores necesarios.

Haven API también debe mantener una URL pública HTTPS estable para los dispositivos. Las sesiones nativas se fijan a esa dirección; si se cambia un túnel temporal por otra dirección, habrá que volver a iniciar sesión. No reinicies Haven API en otro equipo sin coordinarlo con su usuario/agente.

## 2. Proyecto de Google

Configura en Google Cloud el consentimiento para HAVEN con los permisos mínimos de identidad: `openid`, `email`, `profile`. Durante pruebas, añade las cuentas de prueba autorizadas si el consentimiento está en modo Testing.

Crea/verifica:

1. Un cliente OAuth de tipo **Web application**. Su Client ID se utilizará tanto en Supabase Auth como en `HAVEN_GOOGLE_WEB_CLIENT_ID` de Haven API.
2. Un cliente OAuth de tipo **Android** para `com.akashidevhaven.mobile`, con el **SHA-1 real del certificado del APK que se va a probar**. Obtén el SHA-1 mediante `apksigner verify --print-certs <apk>` o el informe de firma de Gradle en la máquina que compila. No inventes ni reutilices el SHA-1 de otra laptop. Registra también el certificado release/Play App Signing cuando corresponda.

La app de TV `com.akashidevhaven.tv` se autoriza desde un móvil con sesión iniciada mediante QR/código. No requiere Google Sign-In nativo en el televisor.

Si la consola requiere callback para el cliente Web, registra el callback configurado en Supabase: `http://localhost:8000/auth/v1/callback` para el entorno local registrado, o `https://<gateway-supabase>/auth/v1/callback` si existe un gateway remoto. Ese callback pertenece a la configuración del proveedor; **HAVEN no utiliza una página web para vincular dispositivos ni existe una ruta propia `/account/callback`**.

Si no tienes acceso autenticado a la consola de Google, deja preparados los pasos exactos y solicita únicamente ese acceso/dato necesario. No afirmes haber creado clientes ni probado Google sin hacerlo.

## 3. Supabase Auth / GoTrue

Habilita el proveedor Google en el contenedor Auth usando la configuración compatible con esta instalación. En Docker autohospedado, las variables deben llegar al bloque `environment` del servicio `auth`, no basta con escribirlas en `.env`:

```text
GOTRUE_EXTERNAL_GOOGLE_ENABLED=true
GOTRUE_EXTERNAL_GOOGLE_CLIENT_ID=<CLIENT_ID_WEB>
GOTRUE_EXTERNAL_GOOGLE_SECRET=<CLIENT_SECRET_WEB>
GOTRUE_EXTERNAL_GOOGLE_REDIRECT_URI=https://<gateway-supabase>/auth/v1/callback
```

Algunos compose usan `GOOGLE_ENABLED`, `GOOGLE_CLIENT_ID`, `GOOGLE_SECRET` en `.env` y los trasladan a los nombres `GOTRUE_*`. Inspecciona el compose, evita variables duplicadas y confirma los valores efectivos sin imprimir secretos. Ajusta `API_EXTERNAL_URL`, `SITE_URL` y las URL permitidas según el proxy y la versión.

El flujo real de HAVEN es **Credential Manager → Google ID token → Haven API → Supabase `/auth/v1/token?grant_type=id_token`**. Supabase debe aceptar el Client ID Web como audiencia de Google. Mantén habilitada la verificación de nonce: Android envía a Google el SHA-256 hexadecimal del nonce; Haven API entrega a Supabase el nonce original. No desactives esa comprobación para ocultar un error de configuración.

Permite el alta al primer acceso con Google. HAVEN no almacena contraseñas de Google y no necesita permisos de Gmail/Drive. Aplica los cambios al servicio Auth con el mínimo reinicio necesario, conservando los volúmenes.

## 4. Tablas, permisos y RLS

Revisa y ejecuta la migración SQL suministrada en la base de Supabase, registrando que se aplicó. Crea:

- `public.haven_profiles`: hasta cinco perfiles por usuario, nombre, avatar e identificador UUID.
- `public.haven_libraries`: biblioteca pública por perfil, revisión y JSON de favoritos/progreso/vistos.
- Políticas RLS de lectura por `auth.uid()`.
- Funciones RPC para crear/editar/eliminar perfiles y actualizar la biblioteca con revisión. Las funciones comprueban propietario; las tablas no permiten saltarse los límites mediante escritura directa desde `authenticated`.

Los identificadores de avatar válidos son: `orbit`, `fox`, `owl`, `robot`, `cat`, `ghost`, `manta`, `bear`. No cambies los identificadores ni los nombres de RPC sin actualizar el contrato del cliente.

Ejecuta `supabase/tests/identity-rls.sql` en una instalación de desarrollo y revisa el resultado. La prueba usa dos usuarios temporales dentro de una transacción y hace rollback: comprueba aislamiento, prohibición de escrituras directas, rechazo de revisiones antiguas y de contenido privado. Si los UUID de prueba ya existen, utiliza otros y adapta todo el archivo antes de ejecutarlo. Confirma también que `anon` no puede ejecutar los RPC protegidos ni leer perfiles. Inspecciona funciones y políticas efectivas después de aplicar la migración.

## 5. Conectar Haven API

En la máquina que ejecuta Haven API se necesitan estas variables, basadas en `accounts.env.example`:

```text
HAVEN_SUPABASE_URL=https://<gateway-supabase>
HAVEN_SUPABASE_ANON_KEY=<anon/publishable key de esta instalación>
HAVEN_GOOGLE_WEB_CLIENT_ID=<Client ID Web de Google>
HAVEN_ACCOUNT_SESSION_KEY=<32 bytes aleatorios codificados en base64>
```

En la instalación conjunta de CachyOS, conserva `HAVEN_SUPABASE_URL=http://127.0.0.1:8000` y las claves que ya guardó el otro agente. Comprueba que el auxiliar de activación y el compose corresponden al estado actual antes de usarlos. El secret de Google se guarda en archivos privados; no lo solicites ni imprimas en el chat.

Genera la última clave una sola vez en esa máquina, con `node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"`, y guárdala de forma privada en su `.env`. La clave y `haven-api/.cache/account-sessions.enc.json` deben conservarse al reiniciar: cifran las sesiones. No regeneres la clave en cada arranque.

Usa la clave **anon/publishable**; no hace falta `service_role`. No empaquetes client secrets, claves de sesión ni claves service_role en el APK. El Client ID Web es público y Haven API lo entrega al cliente mediante su configuración.

Si trabajas únicamente en la laptop de Supabase, deja las variables de Haven API preparadas para su agente, sin modificar archivos de un equipo al que no tienes acceso. Reiniciar ese servidor corresponde a su usuario/agente.

## 6. Comprobación real

- `GET <haven-api>/api/v1/accounts/config` debe devolver `success:true`, `enabled:true` y el Client ID Web público, sin claves privadas.
- Desde HAVEN móvil: pulsar Continuar con Google debe abrir el selector nativo de cuentas y completar el alta/acceso. La primera cuenta crea un perfil Principal.
- Crear otro perfil, elegir avatar y verificarlo desde un segundo dispositivo.
- En TV: generar QR/código; en HAVEN móvil: Mi cuenta → Vincular otra pantalla → Escanear QR o escribir código → Revisar → Confirmar. La TV solo entra después de la confirmación.
- Probar código caducado/cancelado, intento sin sesión y código utilizado. No debe autorizar automáticamente una pantalla desconocida.
- Reproducir hasta un minuto identificable, sincronizar y continuar en el mismo perfil en otra pantalla. Cambiar entre dos cuentas no debe mezclar biblioteca ni perfiles.
- Revocar una sesión desde otro dispositivo y comprobar que deja de acceder. Cerrar sesión debe recuperar los perfiles locales del dispositivo.

Entrega al finalizar: URL HTTPS real, Client ID Web público, ruta de configuración privada, migración aplicada, resultado RLS, servicios modificados/reiniciados y pruebas realmente realizadas. Separa pendientes de verificaciones aprobadas. Si falta consola de Google, DNS, certificado o acceso a la otra máquina, señala ese bloqueo concreto y deja el resto terminado.

Referencias oficiales:

- https://supabase.com/docs/guides/self-hosting/self-hosted-oauth
- https://supabase.com/docs/guides/auth/social-sign-in/auth-google
- https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation

---
