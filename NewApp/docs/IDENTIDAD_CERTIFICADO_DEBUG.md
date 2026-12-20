# Certificado del debug de HAVEN

Comprobado con `apksigner verify --print-certs` sobre el APK móvil compilado el 18 de diciembre de 2026. Estos son datos públicos del certificado, no una clave privada.

- Package Android: `com.akashidevhaven.mobile`
- SHA-1: `69:5A:7B:87:AE:99:CA:E1:02:EE:01:71:67:60:84:DE:F1:F3:82:8F`
- SHA-256: `E4:AA:5E:03:DD:CB:6D:C8:A6:DE:B5:E7:11:D7:36:8B:0F:A1:3D:99:7A:36:D5:14:13:25:98:B3:DB:82:FC:5A`
- DN: `C=US, O=Android, CN=Android Debug`

El cliente OAuth de tipo Android de Google debe coincidir con el package y SHA-1 del APK instalado. Si se compila con otro keystore, otra laptop o firma release/Play App Signing, vuelve a verificar el certificado; no presupongas que será este.

El Client ID que HAVEN envía a Credential Manager es el **Client ID Web** del mismo proyecto de Google, suministrado por Haven API. No se inserta el client secret en Android.
