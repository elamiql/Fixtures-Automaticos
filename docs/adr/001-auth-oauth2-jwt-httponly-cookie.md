# ADR-001: Autenticación con Google OAuth2, JWT en cookie HttpOnly y refresh token cifrado

- **Estado:** Aceptada
- **Fecha:** 2026-12-23

## Contexto

El sistema requiere:
1. Inicio de sesión único con cuenta de Google (sin registro ni contraseñas propias).
2. Sesiones de larga duración para no pedir login repetidamente.
3. Capacidad de sincronizar eventos con Google Calendar en segundo plano mediante `Spring Scheduler`.
4. Minimizar el riesgo de robo de sesión (XSS) o filtración de tokens en logs/historial.

## Decisión

1. **Login OAuth2 gestionado por Spring Security** solicitando `access_type=offline` y `prompt=consent` para obtener el `refresh_token` de Google.
2. **Cifrado en reposo del `refresh_token`:** antes de guardarlo en `users.google_refresh_token_enc`, se cifra con **AES-256-GCM** e IV aleatorio (`TokenCryptoService`).
3. **Sesión propia mediante JWT entregado en cookie `HttpOnly`:**
   - Tras el login exitoso, `OAuth2SuccessHandler` emite la cookie `calendar_sync_session` con flags `HttpOnly`, `SameSite` configurable (`Lax` por defecto, `None` si frontend/backend usan dominios distintos) y `Secure=true` en producción (`application-prod.yml`).
   - El token nunca viaja en la URL ni se almacena en `localStorage`.
   - `JwtAuthFilter` lee la cookie primero y mantiene soporte opcional de `Authorization: Bearer` para pruebas puntuales en Postman.

## Consecuencias

- **Positivas:**
  - Un eventual XSS en el frontend no puede leer el JWT de sesión.
  - Los tokens no quedan registrados en el historial del navegador ni en logs de acceso de Nginx.
  - Si se filtra un respaldo de la base de datos sin la variable `TOKEN_ENCRYPTION_KEY`, los `refresh_token` no pueden descifrarse.
- **Compensaciones:**
  - En producción, si frontend y backend se alojan en dominios raíz diferentes (ej. `vercel.app` y `onrender.com`), es necesario configurar `COOKIE_SAME_SITE=None` y `COOKIE_SECURE=true` sobre HTTPS.
  - Conviene servir ambos bajo el mismo dominio raíz (ej. `app.tudominio.com` y `api.tudominio.com`) para mantener `SameSite=Lax`.
