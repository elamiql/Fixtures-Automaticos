# Backend — Calendar Sync

API en Spring Boot 3 + Maven (Java 21) con PostgreSQL 16 y Flyway. Maneja el login con Google (OAuth2 + JWT en cookie `HttpOnly`), los calendarios propios/oficiales y la sincronización con Google Calendar.

## Requisitos

- Docker Desktop (forma más rápida desde la raíz: `docker compose up --build`).
- Para correr sin Docker: Java 21, Maven 3.9+ y PostgreSQL 16.

## Configuración de Google Cloud

1. En [Google Cloud Console](https://console.cloud.google.com/apis/credentials), crea un **ID de cliente OAuth 2.0** tipo **Aplicación web**.
2. Agrega como URI de redireccionamiento autorizado:
   - `http://localhost:8080/login/oauth2/code/google`
3. Habilita **Google Calendar API**.
4. En **Pantalla de consentimiento de OAuth → Acceso a datos**, agrega el permiso:
   - `https://www.googleapis.com/auth/calendar.app.created`
5. Si la app sigue en modo Testing, agrega los correos que van a probar en **Usuarios de prueba**.

## Variables de entorno

Copia `.env.example` de la raíz a `.env` y rellena al menos:

- `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET`: credenciales web de Google Cloud.
- `JWT_SECRET` y `TOKEN_ENCRYPTION_KEY`: claves en Base64 de 32 bytes (en `prod` la app no arranca sin ellas).
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: conexión a PostgreSQL.
- `FRONTEND_URL`: `http://localhost:4200` en local.
- `COOKIE_SECURE` (`false` en local HTTP, `true` en HTTPS) y `COOKIE_SAME_SITE` (`Lax` o `None`).
- `SCHEDULER_SPORTS_CRON` / `SCHEDULER_GOOGLE_CRON`: cron de actualización automática (por defecto cada 3 días a las 04:00 / 04:15 UTC).

## Cómo levantarlo

Con Docker (desde la raíz del repo):

```powershell
docker compose up --build
```

Para correr los tests unitarios (JUnit 5 + Mockito):

```powershell
cd backend
mvn test
```

## Catálogos externos y proveedores

Los torneos oficiales viven en `config/catalogs.json` (montado en Docker). `CatalogLoader` revisa `lastModified()` del archivo y recarga cambios sin reiniciar el backend.

Cada calendario tiene un color `#RRGGBB` determinístico calculado con SHA-256 sobre su nombre (`CalendarColorGenerator`), que se aplica también en Google Calendar. Para conectar una API deportiva nueva, basta crear una subclase de `AbstractSportsProvider`; Spring la registra sola en `SportsProviderRegistry`.

## Endpoints principales

| Método | Ruta | Qué hace |
|---|---|---|
| `GET` | `/oauth2/authorization/google` | Inicia el login con Google |
| `GET` | `/api/auth/me` | Datos del usuario autenticado |
| `POST` | `/api/auth/logout` | Expira la cookie de sesión |
| `GET` | `/api/fixtures` | Lista catálogos oficiales y si el usuario ya los sincronizó |
| `POST` | `/api/sync/{fixtureKey}` | Sincroniza un catálogo en el calendario secundario del usuario |
| `GET` | `/api/sync/{fixtureKey}/stream` | Igual que el anterior, pero envía progreso por SSE (`progress` / `complete`) |
| `POST` | `/api/sync/all` | Sincroniza todos los catálogos del archivo |
| `DELETE` | `/api/sync/{fixtureKey}` | Borra el calendario secundario de Google y la suscripción en BD |
| `GET` | `/api/my-events` | Eventos consolidados del usuario (acepta `?from=&to=` en UTC) |
| `GET/POST/PUT/DELETE` | `/api/calendars` | CRUD de calendarios creados por el usuario (con *ownership*) |
| `GET/POST/PUT/DELETE` | `/api/calendars/{id}/events` | CRUD de eventos manuales (propaga cambios/borrados a Google) |
| `POST` | `/api/calendars/{id}/share` | Genera o devuelve el enlace único para compartir |
| `GET` | `/api/shared/{token}` | Previsualiza un calendario compartido y sus eventos |
| `POST` | `/api/shared/{token}/subscribe` | Suscribe al usuario al calendario compartido |
