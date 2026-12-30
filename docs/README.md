# Documentación del proyecto

La documentación sigue el enfoque **Docs-as-Code** (versionada junto al código) organizado con los principios de **Diátaxis** (guías prácticas, referencia, decisiones de arquitectura y resolución de problemas).

## Índice

| Tipo | Documento | Contenido |
|---|---|---|
| **Requerimientos** | [Documento funcional original](./Sistema%20de%20Sincronización%20Automático%20de%20Eventos%20generalizado%20implementado%20con%20Google%20Calendar.docx) | Alcance funcional, fuentes de eventos y stack definido |
| **Referencia (Backend)** | [backend/README.md](../backend/README.md) | Variables de entorno, paquetes Java y endpoints REST |
| **Referencia (Frontend)** | [frontend/README.md](../frontend/README.md) | Estructura Angular v21 y ejecución local |
| **How-to / Runbook** | [deploy-and-security.md](./deploy-and-security.md) | Seguridad aplicada, despliegue en servidor, dominio y verificación OAuth |
| **Planificación** | [plan-runtime-y-deploy.md](./plan-runtime-y-deploy.md) | Plan para operación 100% en runtime (sin reinicios), zero-downtime CI/CD y próximos pasos |
| **Troubleshooting** | [troubleshooting.md](./troubleshooting.md) | Errores reales encontrados (síntoma, causa raíz y solución) |
| **ADR (Decisiones)** | [ADR-001: Auth OAuth2 + Cookie HttpOnly](./adr/001-auth-oauth2-jwt-httponly-cookie.md) | Por qué usamos JWT en cookie `HttpOnly` y `refresh_token` cifrado |
| **ADR (Decisiones)** | [ADR-002: Catálogos externos y proveedores](./adr/002-extensible-catalog-and-sports-providers.md) | Clase abstracta `AbstractSportsProvider` + `config/catalogs.json` |
