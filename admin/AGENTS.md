# Reglas del subproyecto panel de administración

Este documento concreta para `admin/` las reglas generales de `AGENTS.md`. El panel es un proyecto Angular 21 con Angular Material (ADR-005 y ADR-026), creado en la spec `specs/admin/Joel/001-gestion-de-trabajadores/`.

## Comandos

Desde `admin/`, con Node 24:

```powershell
npm ci
npx ng serve                 # http://localhost:4200; /api va al backend local por proxy.conf.json
npx ng test --watch=false    # tests con Vitest
npx ng build                 # compila en dist/cartelera-admin/
```

## Estructura (`src/app/`)

- `core/api/`: modelos del contrato (`api-models.ts`), ruta base (`api-config.ts`) y lectura de `ProblemDetail` (`problem.ts`).
- `core/auth/`: sesión en `localStorage` (`session-store.ts`), inicio y cierre de sesión (`auth-service.ts`), interceptor del token y de la sesión caducada, y guardas de ruta.
- `login/`: pantalla de inicio de sesión.
- `workers/`: llamadas de `/admin/workers`, lista de trabajadores y diálogos de alta, edición y baja.

Cada página se carga bajo demanda (`loadComponent` en `app.routes.ts`). El estado de las pantallas va en *signals* y los formularios son reactivos tipados.

## Specs y propiedad

- Las specs del panel viven en `specs/admin/<persona>/<numero>-<nombre>/`.
- Cada persona escribe en su carpeta y no edita las specs de la otra. Si necesitas un cambio en una spec ajena, propónlo y coordínalo en un PR.
- `docs/spec/openapi.yaml` es el contrato común. No inventes rutas, DTOs ni códigos de estado fuera del contrato.
- Anota tus tareas y avances en tu `MEMORY.<persona>.local.md`.

## Reglas

- Las librerías y la estructura son las del ADR-026; para añadir otra librería, pide antes la aprobación.
- Los modelos TypeScript reflejan los esquemas de `docs/spec/openapi.yaml` sin usar `any`.
- Las operaciones del panel exigen el rol de administrador y los errores se tratan según `ProblemDetail` (`core/api/problem.ts`).
- Los tests se ejecutan con `npx ng test --watch=false`.
- No subas secretos ni credenciales.
- Las tareas se entregan en bloques de ~50 líneas, con explicación previa y tests.
