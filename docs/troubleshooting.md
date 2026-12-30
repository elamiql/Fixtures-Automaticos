# Guía de resolución de problemas (Troubleshooting)

Registro de errores reales encontrados durante el desarrollo y configuración, siguiendo el formato **Síntoma → Causa raíz → Solución**.

---

## 1. Error 401 (`invalid_client`) al hacer clic en "Continuar con Google"

- **Síntoma:** Al iniciar sesión con Google, la pantalla de Google rechaza la solicitud con `Error 401: invalid_client`.
- **Causa raíz:** En el archivo `.env`, las variables `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET` conservaban los valores de ejemplo (*placeholder*) copiados desde `.env.example`.
- **Solución:**
  1. En Google Cloud Console → **APIs y servicios → Credenciales**, crear un **ID de cliente de OAuth 2.0** de tipo **Aplicación web**.
  2. Agregar el URI de redireccionamiento autorizado: `http://localhost:8080/login/oauth2/code/google`.
  3. Reemplazar `GOOGLE_CLIENT_ID` y `GOOGLE_CLIENT_SECRET` en `.env`.
  4. Reiniciar el contenedor del backend: `docker compose up -d backend`.

---

## 2. Respuesta JSON `{"error": "No static resource login."}` en `:8080`

- **Síntoma:** Tras volver desde Google OAuth, el navegador mostraba en `http://localhost:8080/login?error` el JSON `{"error": "No static resource login."}` sin mostrar la causa real.
- **Causa raíz:** Cuando el callback OAuth2 falla, Spring Security redirige por defecto a `/login?error` dentro del propio backend (`:8080`), donde no existe una vista de login porque el frontend está en Angular (`:4200`).
- **Solución:**
  1. Se agregó un `failureHandler` en `SecurityConfig.java` que registra el error completo en los logs del backend y redirige a `${FRONTEND_URL}/login?error=...`.
  2. Se actualizó `LoginPage` en Angular para mostrar el parámetro `error` en una alerta visible.

---

## 3. `[invalid_token_response] ... 401 Unauthorized: [no body]`

- **Síntoma:** Google aceptaba la pantalla de consentimiento, pero al regresar al backend fallaba con:
  `[invalid_token_response] An error occurred while attempting to retrieve the OAuth 2.0 Access Token Response: 401 Unauthorized: [no body]`.
- **Causa raíz:** `GOOGLE_CLIENT_SECRET` en `.env` estaba incompleto o no correspondía al `GOOGLE_CLIENT_ID` configurado (tenía 25 caracteres en lugar de los ~35 habituales de un secreto `GOCSPX-...`).
- **Solución:**
  1. Copiar el **Secreto de cliente** completo desde Google Cloud Console (o desde el JSON descargado del cliente web) y pegarlo en `.env` sin comillas ni espacios.
  2. Recargar el backend con `docker compose up -d backend`.

---

## 4. `npm.ps1` bloqueado en PowerShell de Windows

- **Síntoma:** Al ejecutar `npm` o `ng` en PowerShell aparece `PSSecurityException: la ejecución de scripts está deshabilitada en este sistema`.
- **Causa raíz:** La política de ejecución por defecto de Windows PowerShell bloquea los wrappers `.ps1` que instala Node.js.
- **Solución:**
  - Opción rápida: usar `npm.cmd` y `ng.cmd`.
  - Opción permanente para el usuario actual: ejecutar una sola vez `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.

---

## 5. Error 400 (`Invalid resource id value`) en Google Calendar API con prefijo `ucl`

- **Síntoma:** En la versión legacy de Python, los partidos 1 al 9 de Champions League generaban IDs como `ucl1` (4 caracteres), rechazados por Google Calendar API.
- **Causa raíz:** Google Calendar exige que `event.id` tenga entre **5 y 1024 caracteres** en alfabeto base32hex (`a-v`, `0-9`).
- **Solución:** En `GoogleEventMapper.buildGoogleEventId()`, si el ID resultante tiene menos de 5 caracteres, se rellena el número con ceros a 3 dígitos (ej. `ucl001`). Cubierto por test unitario en `GoogleEventMapperTest`.

---

## 6. Al cerrar sesión y volver a entrar aparece una versión vieja del dashboard

- **Síntoma:** Después de reconstruir `frontend` en Docker, al volver del redirect OAuth2 (`:8080` → `:4200/dashboard`), el navegador seguía mostrando el HTML y el bundle viejo (`<title>Frontend</title>`), sin siquiera hacer petición nueva a Nginx.
- **Causa raíz:** Nginx no enviaba cabeceras `no-cache` para `index.html` ni para las rutas SPA, así que Brave/Chrome servían `/dashboard` desde la caché de disco. `Ctrl + Shift + R` solo limpia la URL abierta en ese momento (si se hacía en `/login`, `/dashboard` seguía cacheado).
- **Solución:**
  1. En `frontend/nginx.conf`, se agregó `Cache-Control: no-cache, no-store, must-revalidate` en `/index.html` y en `location /`, dejando `immutable` únicamente para los assets con hash (`.js`, `.css`).
  2. Para limpiar una caché previa ya guardada en el navegador: abrir DevTools (`F12`) sobre `/dashboard`, clic derecho en el botón recargar y elegir **Vaciar caché y volver a cargar de forma forzada**.

---

## 7. La app no muestra calendarios creados manualmente antes en Google Calendar

- **Síntoma:** Al iniciar sesión por primera vez en la app nueva, calendarios creados antes a mano (o con el script Python anterior) no aparecen marcados como sincronizados.
- **Causa raíz:** El permiso `https://www.googleapis.com/auth/calendar.app.created` restringe el acceso únicamente a calendarios secundarios creados por esta misma aplicación; Google oculta el calendario `primary` y cualquier calendario creado por fuera.
- **Solución:** Es el comportamiento esperado por privacidad. Al pulsar **Agregar a Google Calendar**, la app crea su propio calendario secundario (y si se resetea la BD local, lo reconoce por su etiqueta en `calendarList` para no duplicarlo). Los calendarios viejos del script Python se eliminan manualmente una vez en Google Calendar si no se quieren duplicados.
