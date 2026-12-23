# Frontend — Calendar Sync (Angular v21)

Aplicación web en **Angular v21** (standalone components) para iniciar sesión con Google, visualizar los fixtures disponibles y disparar la sincronización con Google Calendar.

## Requisitos

- Node.js 22 LTS (`npm` incluido)
- Angular CLI (`npm install -g @angular/cli`)

## Ejecución

### Con Docker (recomendado — desde la raíz)

```powershell
docker compose up --build
```

### En local (opcional, con hot-reload)

```powershell
cd frontend
npm install
npm start
```

La aplicación queda disponible en `http://localhost:4200`.

## Estructura

```text
src/app/
├── core/
│   ├── auth/            # AuthService, authGuard, authInterceptor
│   └── api/             # SyncService y modelos TypeScript
├── features/
│   ├── login/           # Pantalla de inicio de sesión con Google + callback OAuth2
│   └── dashboard/       # Selector de fixtures, botón de sincronización y resultado en vivo
└── shared/              # Componentes reutilizables
```

## Flujo de prueba rápido

1. Asegúrate de tener corriendo PostgreSQL y el [backend](../backend/README.md) en `http://localhost:8080`.
2. Abre `http://localhost:4200` y haz clic en **Continuar con Google**.
3. En el dashboard, verifica que aparezca tu correo de Google.
4. Elige el fixture (o **Sincronizar todos**) y presiona el botón de sincronización para actualizar los partidos en tu Google Calendar.
