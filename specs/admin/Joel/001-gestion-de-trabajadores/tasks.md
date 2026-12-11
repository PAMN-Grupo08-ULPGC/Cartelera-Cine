# Tareas admin/Joel/001: Gestión de trabajadores (panel)

> **Estado**: Gate 3 aprobado (2026-12-11).  
> **Fecha**: 2026-12-11  
> **Spec**: [`spec.md`](spec.md) · **Plan**: [`plan.md`](plan.md) · **Issue**: #13  
> **Rama**: `feature/13-panel-trabajadores`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Los comandos se lanzan desde `admin/`.
- Una tarea está terminada cuando `npx ng test --watch=false` y `npx ng build` pasan y se cumple su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #13».

---

## Panel Angular

### T3.1 Crear el proyecto
- **Archivos**: proyecto generado con `ng new` y `ng add @angular/material` en `admin/` (sección 3 del plan), `proxy.conf.json`, `angular.json`, `src/index.html` (`lang="es"`), `.gitignore`.
- **Hecho**: `ng build` y `ng test` pasan con el componente inicial, y `admin/AGENTS.md` se conserva. No se suben `node_modules/` ni `dist/`.
- **Commit**: `chore: crear el proyecto Angular del panel`

### T3.2 Integración continua del panel
- **Archivos**: `.github/workflows/admin.yml`.
- **Hecho**: con Node 24, ejecuta `npm ci`, los tests y la compilación cuando cambia `admin/`; se comprueba en el PR.
- **Commit**: `chore: añadir la integración continua del panel`

### T3.3 Modelos del contrato y errores
- **Archivos**: `core/api/api-models.ts`, `core/api/problem.ts`, `problem.spec.ts`.
- **Hecho**: los modelos copian los esquemas sin `any`, y los tests leen un `ProblemDetail`, sus `errors` por campo y el caso sin conexión.
- **Commit**: `feat: añadir los modelos de la API del panel`

### T3.4 Sesión del administrador
- **Archivos**: `core/auth/session-store.ts`, `core/auth/auth-service.ts` y sus tests.
- **Hecho**: los tests cubren guardar, recuperar y borrar la sesión, el acceso correcto, las credenciales incorrectas, el rol sin permiso (cierra la sesión en el servidor) y el cierre de sesión sin red.
- **Commit**: `feat: iniciar y cerrar la sesión del administrador`

### T3.5 Interceptor y guardas
- **Archivos**: `core/auth/auth-interceptor.ts`, `core/auth/auth-guards.ts`, `app.config.ts`, `app.routes.ts` y sus tests.
- **Hecho**: los tests comprueban que se añade el token solo a `/api`, que un `401` borra la sesión y lleva a `/login?caducada=1`, y los dos guardas.
- **Commit**: `feat: proteger las rutas del panel`

### T3.6 Pantalla de inicio de sesión
- **Archivos**: `login/login-page.ts` (con su plantilla y estilos), `login-page.spec.ts`.
- **Hecho**: los tests cubren los escenarios 1 y 2, el aviso de sesión caducada y el doble envío.
- **Commit**: `feat: añadir el inicio de sesión del panel`

### T3.7 Llamadas de trabajadores
- **Archivos**: `workers/workers-api.ts`, `workers-api.spec.ts`.
- **Hecho**: los tests comprueban el método, la ruta y el cuerpo de las cinco llamadas.
- **Commit**: `feat: añadir las llamadas de trabajadores del panel`

### T3.8 Lista de trabajadores
- **Archivos**: `workers/workers-page.ts` (con su plantilla y estilos), `workers-page.spec.ts`.
- **Hecho**: muestra la tabla, la carga, la lista vacía, el error con reintento y «Cerrar sesión»; los tests cubren la lista vacía, el escenario 11 y el cierre de sesión (escenario 9).
- **Commit**: `feat: añadir la lista de trabajadores`

### T3.9 Alta y edición
- **Archivos**: `workers/worker-form-dialog.ts`, `workers-page.ts`, `worker-form-dialog.spec.ts`.
- **Hecho**: los tests cubren los escenarios 3 a 6 y 12, el doble envío, la edición sin cambios y el aviso de correo nuevo solo para trabajadores activos sin contraseña.
- **Commit**: `feat: dar de alta y editar trabajadores`

### T3.10 Baja y reactivación
- **Archivos**: `workers/deactivate-dialog.ts`, `workers-page.ts`, `workers-page.spec.ts`.
- **Hecho**: los tests cubren los escenarios 7 y 8, incluida la cancelación de la baja.
- **Commit**: `feat: dar de baja y reactivar trabajadores`

---

## Integración

### T4.1 Prueba con el backend local y validación
- Prueba con el backend local, el panel con `ng serve` y la app: los 12 escenarios y el CP-15 completo (sección 6 del plan).
- Accesibilidad: recorrido con el teclado y Lighthouse.
- Se actualizan `admin/AGENTS.md`, `MEMORY.md` (ADR-026 y estado) y el resultado en este archivo.
- **Commit**: `docs: cerrar la spec del panel de gestión de trabajadores`
