# Reglas del proyecto (AGENTS.md)

## Idioma y tono
- **Español neutro obligatorio:** Todos los textos visibles en la aplicación web (Angular), mensajes de error o respuesta de la API (Spring Boot), comentarios de interfaz y documentación (`README.md`, `.env.example`, etc.) deben escribirse en **español neutro** (tuteo estándar: *inicia*, *sincroniza*, *vuelve*, *copia*, *dejas*, *puedes*).
- **No usar voseo** (*iniciá*, *sincronizá*, *volvé*, *copiá*, *dejás*, *podés*) ni modismos regionales en código, UI ni documentación.

## Convenciones técnicas
- Stack: Spring Boot 3 + Maven (Java 21), PostgreSQL 16 + Flyway, Angular v21 (standalone components), Docker Compose.
- Todo el stack debe poder levantarse con `docker compose up --build` desde la raíz del repositorio.
- No subir secretos (`.env`, `credentials.json`, `token.json`) a Git.

## Testing y Git
- **Estrategia de pruebas:** Priorizar **tests unitarios** (JUnit / Mockito en backend) para la lógica compleja o repetitiva y pruebas puntuales de API con Postman. No hace falta implementar tests E2E de interfaz mientras el frontend sea simple.
- **Commits:** Usar únicamente la cuenta Git configurada por el usuario, sin agregar `Co-authored-by` ni menciones del asistente.
