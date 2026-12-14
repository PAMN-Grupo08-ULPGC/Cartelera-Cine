# Plan técnico admin/Joel/001: Gestión de trabajadores (panel)

> **Estado**: Gate 2 aprobado (2026-12-11).  
> **Spec**: `specs/admin/Joel/001-gestion-de-trabajadores/spec.md`  
> **Arquitectura**: panel Angular que consume la API del backend (ADR-005), con las decisiones de la sección 1, que se registrarán como ADR-026.

---

## 1. Decisiones técnicas del panel (propuesta de ADR-026)

El equipo ha delegado estas decisiones en el implementador (2026-12-11).

| Decisión | Elección | Motivo |
|---|---|---|
| Versión | Angular 21 con Node 24 | Angular 22 exige Node 24.15 o superior; la 21 funciona con el Node 24 que ya está instalado y tiene soporte hasta mayo de 2027. |
| Estilo de componentes | Componentes *standalone*, *signals* para el estado y sin `zone.js` | Es lo que genera `ng new` hoy; sin módulos `NgModule` hay menos piezas que explicar. |
| Interfaz | Angular Material | Librería oficial del equipo de Angular. Sus campos, tablas y diálogos ya cumplen la accesibilidad de RNF-09: teclado, etiquetas y anuncios al lector de pantalla. |
| Formularios | Formularios reactivos tipados | Validan en el cliente con los mismos límites del contrato y muestran el error bajo cada campo. |
| Red | `HttpClient` con un interceptor funcional | Un solo sitio añade el token y trata el `401` de sesión caducada. |
| Tests | El ejecutor que trae `ng new` (Vitest), con `npx ng test --watch=false` | El comando ya fijado en `admin/AGENTS.md`; las llamadas se prueban con `HttpTestingController`. |
| Acceso al backend | Proxy del servidor de desarrollo: `/api` → `http://localhost:8080` | El navegador ve un solo origen, así que no hace falta CORS ni tocar el backend. En producción el panel se servirá desde el mismo origen que la API; se concreta cuando se decida el despliegue. |
| Sesión | Token y usuario en `localStorage` | Cumple la decisión 4 de la spec: sobrevive a la recarga y vale en otras pestañas. Se borra al cerrar sesión o con un `401`. Nunca se guarda la contraseña (RNF-05). Una cookie `HttpOnly` sería más segura frente a XSS, pero obligaría a cambiar el contrato y el backend; Angular escapa todo lo que pinta, y el panel no muestra HTML de terceros. |
| CI | Workflow `admin.yml`: `npm ci`, compilación y tests | Igual que la app y el backend (ADR-011), solo cuando cambia `admin/`. |

---

## 2. Contrato

No cambia `docs/spec/openapi.yaml`. Se usan `POST /auth/login`, `POST /auth/logout` y las cinco operaciones de `/admin/workers`, ya disponibles en `develop`.

Los modelos TypeScript copian los esquemas sin `any`: `User`, `Role`, `AuthSession`, `LoginRequest`, `Worker`, `CreateWorkerRequest`, `UpdateWorkerRequest` y `ProblemDetail`.

---

## 3. Creación del proyecto

```powershell
npx @angular/cli@21 new cartelera-admin --directory admin --style css --routing --ssr false --skip-git
npx ng add @angular/material@21
```

Se conserva `admin/AGENTS.md`. Se añaden `proxy.conf.json` (enlazado en `angular.json`, para `ng serve`) y el idioma `es` en `index.html`.

---

## 4. Estructura (`admin/src/app/`)

| Archivo | Contenido |
|---|---|
| `core/api/api-models.ts` | Los modelos del contrato. |
| `core/api/problem.ts` | Lee un `ProblemDetail` de una respuesta de error y dice si es un tipo concreto; distingue «sin conexión» (`status 0`). |
| `core/auth/session-store.ts` | La sesión en un *signal*, guardada y leída de `localStorage`. |
| `core/auth/auth-service.ts` | `login` (si el rol no es `ADMIN`, cierra esa sesión en el servidor y devuelve «sin acceso») y `logout` (olvida la sesión aunque falle la red). |
| `core/auth/auth-interceptor.ts` | Añade `Authorization: Bearer` a `/api` y, con un `401` fuera del inicio de sesión, borra la sesión y va a `/login?caducada=1`. |
| `core/auth/auth-guards.ts` | `adminGuard` (sin sesión → `/login`) y `guestGuard` (con sesión → `/trabajadores`). |
| `login/login-page.ts` | Formulario de acceso: escenarios 1 y 2, aviso de sesión caducada. |
| `workers/workers-api.ts` | Las cinco llamadas de `/admin/workers`. |
| `workers/workers-page.ts` | Barra con «Cerrar sesión», tabla de trabajadores, estados de carga, vacío y error con reintento, y acciones por fila. |
| `workers/worker-form-dialog.ts` | Diálogo de alta y edición (decisión 2): validación, errores del servidor bajo el campo y envío único. |
| `workers/deactivate-dialog.ts` | Confirmación de la baja con el nombre del trabajador. |
| `app.routes.ts` | `/login`, `/trabajadores` y la ruta vacía hacia `/trabajadores`. |

**Estado.** Cada página guarda su estado en *signals*: lista, `isLoading`, error y `isSubmitting`, que desactiva el botón y evita la doble pulsación. Los avisos de éxito van en un `MatSnackBar`, con `aria-live` para el lector de pantalla.

**Errores.**
- `400`: marca los campos que señala `errors`.
- `409 email-already-registered`: error bajo el correo.
- `404`: aviso de que el trabajador ya no existe, se cierra el diálogo y se recarga la lista (escenario 12).
- Sin conexión o `5xx`: aviso con «Reintentar», y el diálogo sigue abierto con lo escrito.

**Detalles de la spec.**
- Editar sin cambios no envía nada. El `PATCH` lleva solo los campos que han cambiado.
- El aviso de correo nuevo sale cuando cambia el correo de un trabajador activo y sin contraseña (spec 006, decisiones 3 y 7).
- Al cerrar sesión se navega con `replaceUrl`, y el `adminGuard` impide volver atrás a la lista (escenario 9).
- Junto a los trabajadores sin contraseña, un texto indica que pueden pedir el correo desde «¿Has olvidado tu contraseña?» en la app (decisión 3).

---

## 5. Tests (`*.spec.ts`)

- `session-store.spec.ts`: guarda, recupera y borra la sesión.
- `auth-service.spec.ts`: acceso correcto, credenciales incorrectas, rol sin permiso (cierra la sesión en el servidor) y cierre de sesión sin red.
- `auth-interceptor.spec.ts`: añade el token y, con un `401`, borra la sesión y redirige.
- `auth-guards.spec.ts`: los dos guardas.
- `workers-api.spec.ts`: cada llamada con su método, ruta y cuerpo.
- `login-page.spec.ts`: escenarios 1 y 2.
- `worker-form-dialog.spec.ts`: escenarios 3 a 6, doble envío y edición sin cambios.
- `workers-page.spec.ts`: lista vacía, escenarios 7, 8, 11 y 12.

---

## 6. Integración

Con el backend local (`docker compose up` y `gradlew run`) y `npx ng serve`, en `http://localhost:4200`:
1. Entrar con `ADMIN_EMAIL` y `ADMIN_PASSWORD` del `.env`.
2. CP-15: dar de alta un trabajador, poner su contraseña con el código que aparece en el registro del servidor, iniciar sesión en la app, darlo de baja desde el panel y comprobar que ya no puede entrar.
3. Recorrer la tabla con el teclado y revisar la accesibilidad con Lighthouse.

Se actualizan `admin/AGENTS.md` (estructura y comandos), el `README` si ya describe cómo arrancar las partes, y `MEMORY.md` con el ADR-026.
