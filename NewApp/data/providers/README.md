# Proveedores de contenido

Cada proveedor web es un módulo Gradle independiente: `data/providers/<nombre>`.

## Contrato

1. Añade la carpeta `data/providers/<nombre>` con su `build.gradle.kts`.
2. Aplica `akashi.android.library` (o `akashi.jvm.library` si no necesita Android).
3. Implementa `ContentProvider` de `:data:providers:api`.
4. Registra la implementación en el grafo Hilt de `core:data` (nunca en la feature).
5. Añade el `include(":data:providers:<nombre>")` en `settings.gradle.kts`.

## Reglas

- Sin URLs, listas, tokens ni credenciales en el repositorio.
- Sin lógica de scraping fuera del módulo del proveedor.
- La feature consume `core:domain`; no importa clases del proveedor.
- Un proveedor nuevo no debe obligar a modificar los demás módulos.
- Todo enlace se resuelve a la URL directa del stream para Media3; sin WebView.

## Módulos actuales

- `api` y `registry`: contrato y registro.
- `peliapi`: primer proveedor de pruebas sobre la API local `peliapi/`.

> Los demás módulos se crearán cuando se validen las fuentes y sus endpoints.
