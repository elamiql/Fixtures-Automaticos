# Frontend — Calendar Sync

Aplicación en Angular v21 (componentes standalone) servida con Nginx dentro de Docker.

## Levantar en desarrollo

Con Docker (recomendado, desde la raíz del repo):

```powershell
docker compose up --build
```

En local con hot-reload (requiere Node 22+):

```powershell
cd frontend
npm install
npm start
```

Queda escuchando en `http://localhost:4200`.

## Qué hay en `src/app/`

- `core/auth/`: manejo de sesión por cookie `HttpOnly` (`withCredentials: true`), `authGuard` y `authInterceptor`.
- `core/api/`: `SyncService` para listar catálogos, lanzar sincronización con progreso SSE (`EventSource`) y borrar calendarios.
- `core/theme/`: `ThemeService` que toma el modo claro/oscuro del sistema operativo y permite cambiarlo desde el botón del header.
- `features/login/`: pantalla de inicio de sesión con Google y manejo de errores de callback.
- `features/dashboard/`: catálogo en grid con filtros (`Todos` / `Conectados`), color por calendario, progreso circular por SSE y toasts.
- `shared/`: `ConfirmModal` (confirmaciones dentro de la página) y `SyncProgressRing` (progreso circular en `%` que termina en tick).

## Nota sobre Nginx y caché

`frontend/nginx.conf` envía `Cache-Control: no-cache, no-store, must-revalidate` para `index.html` y las rutas SPA, y caché larga solo para los archivos con hash (`.js`, `.css`). Así los redirects de OAuth2 siempre cargan la última build.
