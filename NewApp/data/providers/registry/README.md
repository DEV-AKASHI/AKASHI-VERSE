# :data:providers:registry

Registro de proveedores disponibles, activación/desactivación, prioridad y fallback.

- `ProviderRegistry`: registro dinámico, proveedor activo y prioridades (menor valor = preferido).
- Un resultado vacío permite intentar el siguiente proveedor; la cancelación se propaga.

- **Depende de:** `data:providers:api`, `core:common`.
- **Usado por:** `core:data`.
- **Regla:** no conoce implementaciones concretas; recibe el conjunto por DI.
