# Plan 006: Cuentas de trabajador (backend)

> **Estado**: Aprobado en Gate 2 (2026-12-04) por el implementador, con el permiso del usuario para avanzar sin preguntar.  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Issue**: #13  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-012, ADR-014, ADR-018, ADR-020, ADR-021 (`MEMORY.md`) y las specs 002 y 005

Todo lo de este plan está en `backend/`. No cambia el contrato ni la base de datos.

---

## 1. Dependencias nuevas

Ninguna.

---

## 2. Estructura de paquetes

```
backend/src/main/kotlin/.../backend/
├── admin/                        (nuevo)
│   ├── WorkerDtos.kt             CreateWorkerRequest, UpdateWorkerRequest y WorkerResponse (nombres del contrato)
│   ├── WorkerRepository.kt       leer, crear, modificar, dar de baja y reactivar cuentas WORKER
│   ├── WorkerService.kt          las cinco operaciones, en una transacción cada una
│   ├── WorkerWelcomeEmail.kt     texto del correo de alta (decisión 2)
│   └── WorkerRoutes.kt           /admin/workers dentro de authorizedFor(Role.ADMIN)
├── auth/
│   ├── PasswordResetRepository.kt  replaceUnusedCodes se parte en deleteUnusedCodes + insertCode, que reutiliza el alta
│   └── UsersTable.kt             + createdAt
└── Application.kt                una segunda cola, de correos ya compuestos, y las rutas nuevas
```

---

## 3. Diseño por requisito

### Orden de bloqueo
El mismo que la recuperación de contraseña: **códigos → `users` → `sessions`**. Toda operación que toque códigos de una cuenta los borra **antes** de actualizar la fila de `users`. Así la baja nunca se cruza en ciclo con un cambio de contraseña, que bloquea su código y luego la cuenta (escenario 11).

### Alta (`POST /admin/workers`)
1. Validación del DTO (ADR-020).
2. Una transacción: `INSERT … ON CONFLICT DO NOTHING` de la cuenta (`role = WORKER`, sin contraseña, activa, `created_at` del `Clock`); si no se inserta → `409` con el error en `email`, sin excepción SQL (Exposed no reintenta). Después, `insertCode` con un código nuevo de 30 minutos.
3. Tras el commit, el correo de bienvenida compuesto va a la cola de correos y la respuesta es `201` con el trabajador.

### Lista y consulta (`GET`)
- `SELECT … FROM users WHERE role = 'WORKER' ORDER BY name, email`. `hasPassword` es `password_hash IS NOT NULL`; el hash nunca sale del repositorio.
- Consulta por id con `role = 'WORKER'`; si no hay fila o el id no es UUID → `404`.

### Modificar (`PATCH`)
Una transacción:
1. Lee el trabajador (sin bloqueo) → `404` si no existe.
2. Si el correo cambia de verdad (comparado ya normalizado): comprueba que no lo usa otra cuenta → `409`; borra sus códigos sin usar (decisión 3).
3. `UPDATE users SET … , updated_at WHERE id = ? AND role = 'WORKER'` con los campos enviados (`is_active = true` si se reactiva).
4. Si el correo cambió y no tiene contraseña: `insertCode` con un código nuevo; el correo de bienvenida sale tras el commit.

Si otra petición registra el mismo correo justo entre la comprobación y el `UPDATE`, la restricción `UNIQUE` lanza una excepción SQL y Exposed reintenta la transacción, que ya ve el correo ocupado y responde `409`. Es un caso muy improbable (dos personas eligiendo el mismo correo en el mismo instante) y acaba bien; se anota como riesgo.

### Baja (`DELETE`)
Una transacción: borrar los códigos sin usar → `UPDATE users SET is_active = false … WHERE id = ? AND role = 'WORKER'` (si no hay fila → `404`) → borrar todas sus sesiones. `204` también si ya estaba de baja.

### Correo de bienvenida (decisión 2)
Asunto «Tu cuenta de trabajador de Cartelera de Cine»; nombre, enlace con el código (`PasswordResetEmail.linkFor`), el código suelto, los 30 minutos y «si el enlace caduca, pide otro desde ¿Olvidaste tu contraseña?». La cola de correos es una `EmailQueue<EmailMessage>` que solo los envía, con el mismo tamaño máximo y la misma parada ordenada que la de la spec 005.

### Respuestas y errores
- `WorkerResponse(id, name, email, isActive, hasPassword, createdAt)`, con `createdAt` en ISO-8601 UTC.
- Reutiliza `EmailAlreadyRegisteredException` (`409`) y `NotFound` (`404`).
- `UpdateWorkerRequest` con los tres campos opcionales: cuerpo sin ninguno → `400` en el campo `body`; `isActive: false` → `400` en `isActive`.

---

## 4. Tests (arnés de la spec, sección 6)

Con `testApp { }`, un `RecordingEmailSender` y la sesión de administrador de `BookingFixtures.sessionFor(Role.ADMIN, clock)`.

| Clase | Escenarios |
|---|---|
| `CreateWorkerTest` | 1, 2 (con la ruta de la spec 005), 3 (cliente y trabajador), 4 (alta) |
| `WorkerQueryTest` | 5 |
| `UpdateWorkerTest` | 6, 8, 4 (cuerpo vacío e `isActive: false`) y los casos límite del mismo correo y de reactivar una cuenta activa |
| `DeactivateWorkerTest` | 7, y el id del administrador o de un cliente → `404` |
| `WorkerAccessTest` | 9: las cinco operaciones sin token, con cliente y con trabajador |
| `ConcurrentWorkerTest` | 10 y 11, en varias rondas, sin reintentos de Exposed |
| `WorkerDtosTest`, `WorkerWelcomeEmailTest` (unitarios) | validaciones y texto del correo |

---

## 5. Cambios en el contrato

Ninguno: las cinco rutas, sus cuerpos y sus respuestas ya están en `docs/spec/openapi.yaml`.

## 6. Base de datos

No hay migración nueva. `users` ya tiene `role`, `is_active`, `password_hash` nulo para los trabajadores sin contraseña (con su `CHECK`), `created_at` y `updated_at`.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Bloqueo mutuo entre la baja y un cambio de contraseña | El mismo orden códigos → `users` → `sessions` en las dos. Lo comprueba el escenario 11 |
| Dos altas con el mismo correo | `ON CONFLICT DO NOTHING`: una `201`, otra `409`, sin excepción SQL. Lo comprueba el escenario 10 |
| Cambio de correo a la vez que otra cuenta lo registra | La restricción `UNIQUE` lo impide; Exposed reintenta una vez y responde `409`. Se acepta, pero tiene dos costes (observación N2 de la validación): rompe la regla de no reintentar de `backend/AGENTS.md` y Exposed escribe en el registro, en `WARN`, el mensaje de PostgreSQL, que incluye la dirección (`Key (email)=(…)`, contra RNF-05). Si hiciera falta cerrarlo: `pg_advisory_xact_lock` sobre el correo antes de comprobarlo |
| Baja o cambio de contraseña a la vez que un `PATCH` | El `PATCH` relee la fila con `FOR NO KEY UPDATE` después de borrar los códigos (mismo orden) y decide con ella si envía la bienvenida (observación N1). Queda un caso: si la baja borró los códigos antes y espera a la fila, el código nuevo del `PATCH` sobrevive; no sirve mientras la cuenta siga de baja |
| El administrador toca cuentas que no son de trabajador | Todas las consultas filtran `role = 'WORKER'` (decisión 6) |
| Un enlace pendiente sirve tras la baja o tras corregir el correo | Ambos borran los códigos sin usar (decisiones 3 y 4) |
