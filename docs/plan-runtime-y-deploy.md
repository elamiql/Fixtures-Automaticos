# Plan: Operación en Runtime (sin reinicios) y Próximos Pasos

Objetivo: que agregar/modificar catálogos, torneos, parámetros y suscripciones ocurra **100% en runtime sin reiniciar el backend**, y que los cambios de código se desplieguen automáticamente sin cortes (*zero-downtime*).

---

## 1. Qué debe funcionar 100% en runtime (cero reinicios)

### A. Catálogos oficiales en caliente (2 etapas)
1. **Etapa corta (archivo externo con hot-reload):**
   - Actualizar `CatalogLoader` para verificar `resource.lastModified()` antes de leer o usar un caché corto con recarga automática al detectar cambios en `config/catalogs.json`.
   - Agregar `POST /api/admin/catalogs/reload` como respaldo manual.
2. **Etapa definitiva (catálogos en PostgreSQL):**
   - Migrar la fuente de verdad de catálogos oficiales a la tabla `calendars` (`type = 'OFFICIAL'`, `external_source`, `config JSONB`).
   - Exponer CRUD `ADMIN` (`/api/admin/catalogs`) para crear, editar, pausar o eliminar catálogos en vivo desde el frontend o Postman.
   - `config/catalogs.json` queda solo como *seed* inicial opcional.

### B. Integración de nuevas APIs sin tocar código (cuando usen JSON REST)
- Mantener `AbstractSportsProvider` + `SportsProviderRegistry` para integraciones complejas (ej. `FixtureDownloadProvider`, `TheSportsDbProvider`).
- Evaluar un `GenericJsonSportsProvider` configurable por mapeo de campos en `params` (URL, campo fecha, local, visita, estadio, marcador) para conectar nuevas APIs JSON simples directamente desde BD en runtime.

### C. Configuración operativa dinámica (`app_settings`) y Scheduler automático
- Mover parámetros operativos que puedan cambiar en vivo (intervalo de polling del scheduler, `delayMs` entre llamadas a Google, pausar sincronización global o por catálogo) a una tabla `app_settings` en PostgreSQL.
- Usar `SchedulingConfigurer` con `Trigger` dinámico en Spring en lugar de `@Scheduled(fixedDelay = ...)` estático, para cambiar la frecuencia en caliente sin reiniciar.
- **Frecuencia objetivo del scheduler automático (fase siguiente):** actualizar automáticamente cada **3 días** de forma general, y/o disparar una actualización adicional después de las fechas en que haya partidos programados para reflejar marcadores y clasificados sin intervención manual. Por ahora en la fase actual conviven los botones manuales **Sincronizar / Actualizar partidos** y **Borrar calendario**.

---

## 2. Qué pasa con los cambios de código (Zero-Downtime CI/CD)

Cambiar código Java o Angular siempre requiere generar una nueva versión compilada, pero **no** debería requerir reinicios manuales ni cortes:

- **Pipeline automático (GitHub Actions):**
  1. Al hacer `git push` a `main`, corre `mvn test` (tests unitarios) y `ng build`.
  2. Si todo pasa, construye y despliega las imágenes nuevas.
- **Zero-downtime deploy (Render / Railway / Fly.io o Caddy + Docker):**
  1. Levanta el contenedor nuevo en paralelo al actual.
  2. Verifica `GET /api/health` (`200 OK`).
  3. Redirige el tráfico al nuevo contenedor y apaga el anterior sin cortar sesiones (el JWT vive en cookie `HttpOnly` stateless, así que ningún usuario pierde la sesión).

---

## 3. Correcciones previas al primer deploy (del code review)

1. Agregar `server.forward-headers-strategy: framework` en `application-prod.yml` (evita `redirect_uri_mismatch` detrás de HTTPS/proxy).
2. Crear `frontend/src/environments/environment.prod.ts` + `fileReplacements` en `angular.json` para apuntar a la URL real del backend.
3. Agregar timeouts HTTP (connect/read) en `GoogleCalendarAdapter` y `GoogleTokenService`.
4. Validar/sanitizar `eventIdPrefix` en `GoogleEventMapper` para garantizar alfabeto base32hex (`a-v`, `0-9`) y largo ≥ 5.
5. Hacer asíncrono o por lotes el endpoint `POST /api/sync/all` (o ejecutarlo en segundo plano devolviendo estado) para evitar `504 Gateway Timeout` detrás de proxies en la nube.
6. Sincronizar `category` y `provider` en `FixtureSummary` del frontend (`sync.service.ts`).

---

## 4. Orden sugerido para retomar el próximo día

1. **Bloque 1 — Preparar para amigos en línea:**
   - Aplicar los 6 ajustes del code review + hot-reload en `CatalogLoader`.
   - Implementar `calendar.app.created` + creación automática de calendario secundario por usuario (`calendar_subscriptions` + `user_event_syncs`) + `DELETE` de suscripción/calendario.
   - Tests unitarios para toda la lógica nueva.
2. **Bloque 2 — Primer deploy en servidor (sin dominio aún):**
   - Subir backend + Postgres + frontend con HTTPS gratuito y probar con amigos en modo Testing.
3. **Bloque 3 — Funcionalidad completa v1.0:**
   - Catálogos oficiales en BD + CRUD de calendarios/eventos de usuarios con *ownership* + vista de calendario interno web + compartir por link (`/share/:token`) + Schedulers dinámicos.
