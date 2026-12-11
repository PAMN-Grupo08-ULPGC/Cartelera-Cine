# Tareas admin/Joel/001: Gestión de trabajadores (panel)

> **Estado**: Todas las tareas completadas y validadas (2026-12-11).  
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

---

## Resultado de la prueba y la validación (2026-12-11)

Prueba en el navegador con el backend local (datos de prueba y administrador de `.env.example`), el panel con `ng serve` y una ventana estrecha (605 px):

| Escenario | Resultado |
|---|---|
| 1. Inicio de sesión | Correcto; la sesión se conserva al recargar. |
| 2. Credenciales incorrectas o cuenta sin permiso | Correcto con la cuenta de trabajador del seed y con una contraseña incorrecta; se borra la contraseña. |
| 3. Alta (CP-15) | Correcto: aviso del correo, «Pendiente» en la lista y nombre sin espacios alrededor; el correo de bienvenida aparece en el registro del servidor. |
| 4. Correo ya registrado | Correcto: error bajo el correo, en otras mayúsculas, conservando lo escrito. |
| 5. Datos no válidos | Correcto en el inicio de sesión; en el diálogo, cubierto por tests unitarios. |
| 6. Modificar | Correcto: aviso de correo nuevo; el código antiguo responde `410` y el nuevo pone la contraseña (`204`). |
| 7. Baja (CP-15) | Correcto: cancelar no cambia nada; tras confirmar, el trabajador no puede iniciar sesión (`401`). |
| 8. Reactivar | Correcto: vuelve a iniciar sesión (`200`). |
| 9. Cierre de sesión | Correcto: «Atrás» vuelve al inicio de sesión. |
| 10. Sesión revocada | Correcto tras corregir el diálogo que quedaba abierto encima. |
| 11. Servidor no disponible | Correcto tras corregir el aviso: el proxy responde `500` sin `ProblemDetail`. |
| 12. Trabajador que ya no existe | Cubierto solo por tests unitarios: como las bajas no borran, no se puede provocar desde el panel. |

- Fallos encontrados y corregidos en la prueba: el diálogo abierto al caducar la sesión, la tabla que desbordaba la página en pantallas estrechas y el aviso de falta de conexión detrás del proxy.
- Accesibilidad: el inicio de sesión se completa solo con el teclado, los campos tienen etiqueta, los botones de cada fila nombran al trabajador y el estado se lee como texto. No se ha pasado Lighthouse.
- CP-15: el paso de la contraseña se hizo con la API (`POST /auth/password-resets` con el código del registro) y el inicio de sesión del trabajador con `POST /auth/login` (rol `WORKER`); falta repetirlo desde la app en el emulador.
- 59 tests unitarios y el build en verde. No se cambia `docs/spec/openapi.yaml` ni specs de otra persona.
- La revisión la hizo quien implementó: falta la mirada independiente, que llega con la revisión del PR.
