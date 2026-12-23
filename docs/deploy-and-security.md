# Seguridad y guía de despliegue (Runbook)

## 1. Controles de seguridad implementados

- **Sin contraseñas propias:** autenticación delegada a Google OAuth2.
- **Cookie `HttpOnly` para JWT:** el frontend no accede al token desde JavaScript ni lo expone en la URL.
- **Cifrado AES-256-GCM:** `google_refresh_token_enc` cifrado en PostgreSQL.
- **Perfil de producción estricto (`application-prod.yml`):** obliga a definir `JWT_SECRET`, `TOKEN_ENCRYPTION_KEY`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` y `FRONTEND_URL` (la app no arranca con valores por defecto) y fuerza `cookie-secure: true`.
- **Errores 500 sin fuga interna:** `GlobalExceptionHandler` registra el stack trace solo en el servidor y devuelve `"Error interno del servidor"` al cliente.
- **Cabeceras de seguridad en Nginx:** `server_tokens off`, `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy`, `Permissions-Policy`.

---

## 2. ¿Necesito comprar un dominio?

- **Para pruebas en línea con amigos (modo Testing en Google Cloud): NO es obligatorio.**
  - Puedes usar las URLs HTTPS gratuitas que entregan servicios como **Render**, **Railway**, **Fly.io** o **Vercel**.
  - Solo agregas los correos de tus amigos en **Google Cloud Console → Pantalla de consentimiento de OAuth → Usuarios de prueba** (hasta 100 usuarios) y registras el Redirect URI HTTPS del backend (`https://tu-backend.onrender.com/login/oauth2/code/google`).
- **Para publicar a todo público (verificación OAuth de Google): SÍ conviene comprar un dominio propio** (~5–12 USD/año en Cloudflare Registrar, Namecheap o Porkbun).
  - Facilita la verificación de propiedad del dominio en Google Search Console / OAuth Consent Screen.
  - Permite usar `app.tudominio.com` y `api.tudominio.com` bajo el mismo dominio raíz (lo que mantiene cookies `SameSite=Lax` sin bloqueos de cookies de terceros en navegadores).

---

## 3. Checklist pre-despliegue (producción)

1. **Generar claves nuevas (nunca usar las de `.env.example`):**
   ```powershell
   # Generar dos claves aleatorias Base64 de 32 bytes (una para JWT_SECRET y otra para TOKEN_ENCRYPTION_KEY)
   [Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Maximum 256 }))
   ```
2. **Activar perfil `prod` en el backend:** definir `SPRING_PROFILES_ACTIVE=prod`.
3. **Configurar `COOKIE_SAME_SITE`:**
   - Si frontend y backend comparten dominio raíz (`app.tudominio.com` / `api.tudominio.com`): `COOKIE_SAME_SITE=Lax`.
   - Si están en dominios distintos (`*.vercel.app` / `*.onrender.com`): `COOKIE_SAME_SITE=None` (requiere HTTPS).
4. **Actualizar `environment.ts` del frontend** con la URL HTTPS del backend antes de compilar.
5. **Base de datos:** nunca exponer el puerto `5432` de PostgreSQL a internet; usar red privada o el servicio gestionado con SSL.
6. **Google Cloud Console:** agregar el nuevo Redirect URI de producción (`https://<tu-backend>/login/oauth2/code/google`).
7. **Antes de abrir a todo público:** cambiar scope a `https://www.googleapis.com/auth/calendar.app.created` (junto con la creación automática de calendarios secundarios por usuario) y solicitar la verificación OAuth de Google.
