# :core:network

Cliente HTTP compartido: OkHttp, Retrofit y kotlinx.serialization.

- `NetworkJson`: configuración JSON tolerante.
- `OkHttpFactory`: timeouts y User-Agent de HAVEN.
- `RetrofitFactory`: Retrofit con converter de kotlinx.serialization.

- **Depende de:** `core:model`, `core:common`.
- **Usado por:** `data:providers:*`, `data:iptv:*`.
- **Regla:** ningún DTO sale de este módulo; se mapea a `core:model` en el proveedor.
