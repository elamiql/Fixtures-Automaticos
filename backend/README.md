# Backend — Calendar Sync (Spring Boot)

API REST en **Spring Boot 3 + Maven (Java 21)** encargada de la autenticación con Google (OAuth2 + JWT), persistencia en PostgreSQL y sincronización con Google Calendar y APIs deportivas (`fixturedownload.com`).

## Requisitos

- Java 21 (JDK)
- Maven 3.9+ (o Maven embebido de IntelliJ IDEA)
- PostgreSQL 16 (puede levantarse desde la raíz con `docker compose up -d`)

## Configuración de Google Cloud (OAuth2)

1. En [Google Cloud Console](https://console.cloud.google.com/), crear (o reutilizar) credenciales **OAuth 2.0 Client ID** de tipo **Aplicación web**.
2. Agregar como **URI de redireccionamiento autorizado**:
   - `http://localhost:8080/login/oauth2/code/google`
3. Habilitar la API **Google Calendar API** en el proyecto.
4. En **Pantalla de consentimiento de OAuth**, agregar tu correo en **Usuarios de prueba** (si la app está en modo Testing).

## Variables de entorno

Copia `.env.example` de la raíz a `.env` y completa los valores:

- `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET`: credenciales OAuth2 web de Google Cloud.
- `JWT_SECRET`: clave secreta Base64 (>= 32 bytes) para firmar JWT.
- `TOKEN_ENCRYPTION_KEY`: clave secreta Base64 de 32 bytes (AES-256-GCM) para cifrar `refresh_token` en BD.
- `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`: conexión a PostgreSQL.
- `FRONTEND_URL`: URL del frontend Angular (`http://localhost:4200`).
- `SYNC_CALENDAR_BARCELONA_ID` / `SYNC_CALENDAR_MUNDIAL_ID`: IDs de los Google Calendars de prueba (opcionales; si no se indican, usa `primary`).

## Ejecución

### Con Docker (recomendado — desde la raíz)

```powershell
docker compose up --build
```

### En local (opcional, sin Docker para el backend)

```powershell
# Levantar solo PostgreSQL:
docker compose up -d postgres

# Desde backend/:
mvn spring-boot:run
```

## Estructura de paquetes

```text
src/main/java/com/calendarsync/
├── config/               # Security (OAuth2 + JWT), CORS, Crypto
├── auth/                 # OAuth2SuccessHandler, JwtService, JwtAuthFilter, AuthController
├── user/                 # User entity, repositorio, cifrado de refresh_token
├── calendar/             # Modelo de calendarios, suscripciones y shares
├── event/                # Modelo de eventos internos
├── integration/
│   ├── google/           # GoogleCalendarAdapter, GoogleEventMapper, GoogleSyncService
│   └── sports/           # SportsProvider, FixtureDownloadProvider
├── sync/                 # SyncController (/api/fixtures, /api/sync/*)
└── common/               # Manejo global de errores y DTOs compartidos
```

## Endpoints iniciales

| Método | Ruta | Descripción |
|---|---|---|
| `GET` | `/oauth2/authorization/google` | Inicia login OAuth2 con Google (solicita acceso offline a Calendar) |
| `GET` | `/api/auth/me` | Devuelve datos del usuario autenticado (correo, nombre, foto) |
| `POST` | `/api/auth/logout` | Limpia la sesión en el cliente |
| `GET` | `/api/fixtures` | Lista los fixtures disponibles (`laliga-barca`, `ucl-barca`, `mundial-2026`) |
| `POST` | `/api/sync/{fixtureKey}` | Sincroniza un fixture contra Google Calendar y devuelve resumen |
| `POST` | `/api/sync/all` | Sincroniza todos los fixtures configurados |
