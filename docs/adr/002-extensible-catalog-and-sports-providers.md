# ADR-002: Catálogos externos (`catalogs.json`) y proveedores deportivos abstractos

- **Estado:** Aceptada
- **Fecha:** 2026-12-23

## Contexto

Inicialmente los torneos y URLs estaban hardcodeados en `FixtureCatalog.java` y acoplados directamente a `fixturedownload.com`. Agregar un torneo nuevo o integrar una segunda API deportiva (como TheSportsDB) obligaba a modificar y recompilar la lógica de sincronización.

## Decisión

1. **Abstracción con Template Method (`AbstractSportsProvider`):**
   - Centraliza la configuración HTTP, normalización de datos (`"Por definir"`, `"Estadio por definir"`) y filtrado de partidos sin fecha UTC.
   - Cada API externa hereda de `AbstractSportsProvider` e implementa únicamente `providerKey()` y `fetchRawMatches(CatalogDefinition)`.
2. **Registro automático (`SportsProviderRegistry`):**
   - Spring inyecta todos los beans que extienden `AbstractSportsProvider` y los indexa por `providerKey()`.
   - `SyncService` nunca usa `if/else` por proveedor.
3. **Configuración externa (`config/catalogs.json` + `CatalogLoader`):**
   - La lista de catálogos oficiales vive fuera del código Java en `config/catalogs.json` (montado en Docker como volumen de solo lectura), con `classpath:catalogs.json` como fallback y soporte de placeholders de variables de entorno.

## Consecuencias

- **Positivas:**
  - Agregar nuevos torneos de un proveedor existente no requiere tocar código ni recompilar.
  - Integrar una nueva API externa consiste en crear una sola subclase de `AbstractSportsProvider`.
  - El modelo `CatalogDefinition` (`provider` + `params`) coincide directamente con la futura persistencia en la tabla `calendars`.
- **Compensaciones:**
  - Los parámetros específicos de cada proveedor se validan en tiempo de ejecución (`requireParam`).
