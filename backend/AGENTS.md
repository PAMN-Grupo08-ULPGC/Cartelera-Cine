# Reglas del subproyecto backend

Este documento concreta para `backend/` las reglas generales de `AGENTS.md`. Se aplica a cualquier persona que toque el servidor Ktor.

## Specs y propiedad

- Las specs de backend viven en `specs/backend/<persona>/<numero>-<nombre>/`.
- Cada persona escribe en su carpeta y no edita las specs de la otra. Si necesitas un cambio en una spec ajena, propónlo y coordínalo en un PR.
- `docs/spec/openapi.yaml` es el contrato común. No cambies una ruta, un DTO o un código de estado sin un PR propio aprobado por los dos miembros.
- Anota tus tareas y avances en tu `MEMORY.<persona>.local.md`.

## Comandos

Ejecuta los comandos desde `backend/` (es un proyecto Gradle independiente, ADR-009):

```powershell
.\gradlew.bat build          # compila y empaqueta
.\gradlew.bat test           # tests; necesita Docker Desktop para Testcontainers
.\gradlew.bat run            # arranca el servidor con backend/.env si existe
```

El proyecto usa JDK 25 mediante toolchain; Gradle lo descarga si hace falta. Los tests de integración usan PostgreSQL real con Testcontainers (ADR-019), así que Docker Desktop debe estar abierto.

## Código

- Paquetes por funcionalidad bajo `es.ulpgc.pamn.carteleracine.backend` y rutas bajo `/api/v1` (ADR-010).
- Solo el backend accede a PostgreSQL. No expongas entidades de base de datos: usa DTOs inmutables.
- Errores 4xx/5xx en `application/problem+json` (`ProblemDetail`, ADR-020).
- Migraciones Flyway en `src/main/resources/db/migration/`: se añade una nueva `V<n>__<descripcion>.sql`; nunca se edita una ya aplicada.
- No subas secretos ni `backend/.env`; solo se versiona `.env.example` (RNF-10).
- Las tareas se entregan en bloques de ~50 líneas, con explicación previa y tests.
