# :core:testing

Fakes, fixtures y utilidades de test compartidas.

- `FakeCatalogRepository`: catálogo en memoria; admite fallos, retardo y registro de consultas.
- `FakeLibraryRepository`: favoritos e historial en memoria.
- `FakeSettingsRepository`: «Explorar» y PIN en claro solo para tests.
- `FakeIptvRepository`: fuentes y canales con la semántica de `IptvRepositoryImpl`.
- `MainDispatcherRule`: sustituye `Dispatchers.Main` con reloj virtual.

- **Depende de:** `core:model`, `core:domain`, librerías de test.
- **Usado por:** tests de ViewModels y features.
- **Regla:** nunca se incluye en builds de producción.
