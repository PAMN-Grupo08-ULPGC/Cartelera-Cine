# Reglas del subproyecto panel de administración

Este documento concreta para `admin/` las reglas generales de `AGENTS.md`. El proyecto Angular todavía no existe: se creará cuando se aprueben las primeras specs de administración (ADR-005).

## Specs y propiedad

- Las specs del panel viven en `specs/admin/<persona>/<numero>-<nombre>/`.
- Cada persona escribe en su carpeta y no edita las specs de la otra. Si necesitas un cambio en una spec ajena, propónlo y coordínalo en un PR.
- `docs/spec/openapi.yaml` es el contrato común. No inventes rutas, DTOs ni códigos de estado fuera del contrato.
- Anota tus tareas y avances en tu `MEMORY.<persona>.local.md`.

## Reglas

- No decidas librerías, versiones ni estructura del proyecto Angular sin aprobación de los dos miembros.
- Cuando exista el proyecto, los modelos TypeScript reflejarán los esquemas de `docs/spec/openapi.yaml` sin usar `any`.
- Las operaciones del panel exigirán el rol de administrador y los errores se tratarán según `ProblemDetail`.
- Los tests se ejecutarán con `npx ng test --watch=false`.
- No subas secretos ni credenciales.
- Las tareas se entregan en bloques de ~50 líneas, con explicación previa y tests.
