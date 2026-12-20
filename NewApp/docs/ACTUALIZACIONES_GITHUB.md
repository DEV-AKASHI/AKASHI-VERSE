# Actualizaciones internas de HAVEN desde GitHub Releases

HAVEN (móvil y Android TV) incorpora un actualizador interno conectado directamente a **GitHub Releases** (`SCARLXRD-1/AKASHI-VERSE`) sin dependencias externas ni tokens incrustados en el APK.

## Cómo funciona dentro de la app

1. **Comprobación automática discreta:** al abrir HAVEN (con intervalo mínimo de 6 horas), consulta `GET https://api.github.com/repos/SCARLXRD-1/AKASHI-VERSE/releases/latest`.
2. **Comprobación manual:** en **Ajustes → Actualizaciones** puedes pulsar **Buscar actualizaciones** en cualquier momento.
3. **Selección por dispositivo:**
   - Móvil (`com.akashidevhaven.mobile`) selecciona únicamente APKs que contengan `mobile` (descarta `tv`).
   - Android TV (`com.akashidevhaven.tv`) selecciona únicamente APKs que contengan `tv` (descarta `mobile`).
   - Prioriza el mismo tipo de firma (`release` en producción, `debug` en compilaciones de prueba).
4. **Descarga segura e integridad SHA-256:**
   - Solo acepta descargas HTTPS de dominios oficiales de GitHub (`github.com` / `*.githubusercontent.com`).
   - Descarga en streaming a `cacheDir/updates/` limpiando descargas previas.
   - Comprueba cabecera APK/ZIP y valida el hash **SHA-256** contra `SHA256SUMS.txt` (si el hash no coincide, borra el archivo y cancela).
5. **Instalación conservando datos:**
   - Lanza el instalador nativo de Android mediante `FileProvider` (`${applicationId}.fileprovider`).
   - La primera vez Android pedirá activar **«Permitir desde esta fuente»** para HAVEN (la app abre esa pantalla automáticamente).

---

## Cómo publicar una nueva actualización en GitHub

### Opción A — Por etiqueta Git (automático)
```bash
git tag v0.2.0
git push origin v0.2.0
```
El workflow [haven-release.yml](../../.github/workflows/haven-release.yml) corre las pruebas, compila móvil y TV verificando que ambos pesen `< 50 MB`, genera `SHA256SUMS.txt` y crea el GitHub Release automáticamente.

### Opción B — Manual desde GitHub Actions
1. Entra a tu repositorio en GitHub → pestaña **Actions** → **HAVEN Release (GitHub Auto-Update)**.
2. Pulsa **Run workflow**.
3. Escribe la versión (ej. `0.2.0`) y notas de cambios (aparecerán dentro de la app).

---

## Firma de producción (muy importante para actualizar conservando datos)

Android solo permite instalar una actualización **encima** de la app actual (conservando perfiles, historial, favoritos y ajustes) si el nuevo APK está firmado con **la misma keystore**.

Para habilitar compilaciones `release` firmadas automáticamente en GitHub Actions:

1. Genera tu keystore única una sola vez (guárdala en un lugar seguro, **nunca** la subas al repositorio):
   ```bash
   keytool -genkeypair -v -keystore haven-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias haven
   ```
2. Convierte el archivo a Base64 (en PowerShell):
   ```powershell
   [Convert]::ToBase64String([IO.File]::ReadAllBytes("haven-release.jks")) | Set-Clipboard
   ```
3. En GitHub → **Settings → Secrets and variables → Actions → New repository secret**, añade:
   - `HAVEN_KEYSTORE_BASE64`
   - `HAVEN_KEYSTORE_PASSWORD`
   - `HAVEN_KEY_ALIAS` (`haven`)
   - `HAVEN_KEY_PASSWORD`

Mientras esos secretos no estén configurados, el workflow publicará APKs `debug` funcionales para pruebas (recuerda que la firma `debug` de GitHub Actions difiere de la `debug.keystore` de tu PC local, por lo que para recibir actualizaciones OTA sin reinstalar conviene usar los APKs firmados con tu misma keystore o los generados por el mismo flujo de GitHub).
