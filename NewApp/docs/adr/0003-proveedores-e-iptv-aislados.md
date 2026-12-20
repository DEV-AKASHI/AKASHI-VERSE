# ADR 0003 — Proveedores VOD e IPTV como módulos aislados

- **Estado:** aceptado
- **Fecha:** 2026-11-16

## Contexto

Las fuentes de contenido cambian con frecuencia y algunas son inestables. La app React concentra
normalización y llamadas en `lib/api.ts`, lo que obliga a tocar el cliente ante cada proveedor.

## Decisión

### Proveedores VOD

- `data:providers:api`: contrato `ContentProvider`, modelos normalizados y errores.
- `data:providers:registry`: activación, prioridad y fallback sobre `Set<ContentProvider>`.
- `data:providers:<nombre>`: un módulo por fuente.
- `core:data` implementa los repositorios y registra las implementaciones por Hilt.
- Las features solo ven `core:domain`.

### IPTV

- `data:iptv:parser`, `source`, `epg`, `health` como módulos separados.
- Modelos de dominio propios (`Channel`, `ChannelGroup`, `PlaylistSource`), no tipos M3U.
- `feature:livetv` es la única feature autorizada a consumir `data:iptv/*` mientras no exista un
  contrato de dominio estable.

> **Enmienda 2026-11-17:** `IptvRepository` ya existe en `core:domain` (implementado en
> `core:data`), por lo que `feature:livetv` consume el contrato y la excepción queda cerrada.

## Consecuencias

- Añadir un proveedor es crear un módulo y un binding; no se editan features.
- Desactivar un proveedor es configuración, no borrado de código.
- El parser puede testearse sin Android y sin red.
- El repositorio no contiene listas ni credenciales; las aporta el usuario.
