# Calendar Sync

Plataforma web para sincronizar calendarios de eventos (catálogo deportivo oficial y calendarios temáticos de usuarios) con Google Calendar.

## Estructura del proyecto

```text
.
├── backend/            # API REST en Spring Boot + Maven (Java 21) + PostgreSQL
├── frontend/           # Aplicación web en Angular v21
├── config/             # Configuración externa editable (catalogs.json)
├── docs/               # Documentación y requerimientos del proyecto
├── legacy/             # Versión anterior en Python (respaldo temporal)
├── docker-compose.yml  # Levanta todo el stack (PostgreSQL + Backend + Frontend)
└── .env.example        # Plantilla de variables de entorno
```

## Levantar todo con Docker

```powershell
copy .env.example .env   # Completar GOOGLE_CLIENT_ID y GOOGLE_CLIENT_SECRET
docker compose up --build
```

- Frontend: `http://localhost:4200`
- Backend: `http://localhost:8080`
- PostgreSQL: `localhost:5432`

## Documentación por módulo

- **Backend (Spring Boot):** [backend/README.md](./backend/README.md)
- **Frontend (Angular):** [frontend/README.md](./frontend/README.md)
- **Documentación general (Troubleshooting, Seguridad, Deploy, ADRs):** [docs/README.md](./docs/README.md)
- **Versión anterior (Python temporal):** [legacy/README.md](./legacy/README.md)
