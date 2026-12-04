# Tareas 006: Cuentas de trabajador (backend)

> **Estado**: Aprobado en Gate 3 (2026-12-04) por el implementador, con el permiso del usuario para avanzar sin preguntar. Implementada y validada (T2.1–T4.2, 2026-12-04).  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issue**: #13  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/13-cuentas-trabajador`, que sale de `feature/51-recuperacion-contrasena` (spec 005), encadenada sobre las specs 002 a 004. Cuando las anteriores estén en `develop`, se actualiza contra `develop` y el PR va a `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #13».
- Los tests no se conectan nunca a Gmail: usan el `RecordingEmailSender` de la spec 005.

---

## T1 · Persistencia

Sin tareas: la V1 ya tiene todo lo que hace falta (plan, sección 6).

---

## T2 · Backend Ktor

### T2.1 DTO, correo de bienvenida y piezas compartidas
- **Archivos**: `admin/WorkerDtos.kt`, `admin/WorkerWelcomeEmail.kt`, `auth/UsersTable.kt` (`createdAt`), `auth/PasswordResetRepository.kt` (`deleteUnusedCodes` e `insertCode`), `WorkerDtosTest`, `WorkerWelcomeEmailTest`.
- **Hecho**: las reglas de los dos cuerpos (nombre, correo, cuerpo vacío, `isActive: false`) dan error en su campo; el correo de bienvenida lleva el nombre, el enlace, el código, los 30 minutos y cómo pedir otro; los tests de la spec 005 siguen en verde.
- **Commit**: `feat: añadir los DTO y el correo de bienvenida de los trabajadores`

### T2.2 Alta, lista y consulta
- **Archivos**: `admin/WorkerRepository.kt`, `admin/WorkerService.kt`, `admin/WorkerRoutes.kt`, `Application.kt` (cola de correos y rutas), `CreateWorkerTest`, `WorkerQueryTest`.
- **Hecho**: pasan los escenarios 1, 2, 3, 4 (alta) y 5.
- **Commit**: `feat: dar de alta y consultar trabajadores`

### T2.3 Modificar, reactivar y dar de baja
- **Archivos**: `admin/WorkerRepository.kt`, `admin/WorkerService.kt`, `admin/WorkerRoutes.kt`, `UpdateWorkerTest`, `DeactivateWorkerTest`.
- **Hecho**: pasan los escenarios 4 (`PATCH`), 6, 7 y 8 y los casos límite de la sección 5.
- **Commit**: `feat: modificar, reactivar y dar de baja trabajadores`

### T2.4 Acceso y concurrencia
- **Archivos**: `WorkerAccessTest`, `ConcurrentWorkerTest`.
- **Hecho**: pasan los escenarios 9, 10 y 11 en varias rondas sin reintentos de Exposed. Una prueba de mutación (borrar los códigos después de actualizar `users` en la baja) confirma que el escenario 11 detecta el orden de bloqueo equivocado, o se anota por qué no.
- **Commit**: `test: comprobar el acceso y las altas y bajas simultáneas de trabajadores`
- **Resultado de la mutación**: con el orden equivocado (borrar los códigos después de actualizar `users`) el escenario 11 sigue pasando, porque el cambio de contraseña calcula Argon2 antes de abrir su transacción y las dos casi nunca coinciden dentro. Con una pausa de 300 ms en la baja, entre las dos sentencias, PostgreSQL detecta `deadlock detected`, Exposed reintenta y el test falla en la comprobación de reintentos. Con el orden correcto y la misma pausa, el test pasa. Por tanto, el test detecta el orden equivocado cuando las transacciones coinciden, pero no lo fuerza.

---

## T3 · Contrato

Sin tareas: no cambia (plan, sección 5).

---

## T4 · Integración

### T4.1 Prueba de punta a punta y documentación
- **Qué**: con el servidor local y el envío de desarrollo, como administrador: alta de un trabajador, lectura del correo en el registro, el trabajador pone su contraseña e inicia sesión, cambio de nombre, baja (su sesión y su inicio de sesión dan `401`) y reactivación. Actualizar `backend/AGENTS.md`, `README.md` y `specs/backend/Joel/README.md`.
- **Commit**: `docs: actualizar el estado tras la spec 006`
- **Resultado** (2026-12-04, servidor local con el envío de desarrollo): alta `201` con el nombre recortado y el correo en minúsculas; el correo de bienvenida aparece en el registro con su enlace; el trabajador pone su contraseña (`204`) e inicia sesión (`200`, rol `WORKER`); con su token, el panel responde `403`, y sin token `401`; cambio de nombre `200` con `hasPassword` true; dos bajas `204`; después, su sesión y su inicio de sesión dan `401`; reactivación `200` y vuelve a iniciar sesión (`200`).

### T4.2 Validación
- **Qué**: `/sdd-validate` con un Revisor independiente; se corrigen sus observaciones.
- **Commit**: `docs: marcar la spec 006 como validada`
- **Resultado**: la primera revisión la rechazó por una observación bloqueante (B1: las decisiones 3 y 7 no tenían test; el mutante «enviar siempre la bienvenida al cambiar el correo» sobrevivía), con cinco no bloqueantes. Corregidas: dos tests nuevos (B1); el `PATCH` relee la fila con `FOR NO KEY UPDATE` tras borrar los códigos y decide con ella (N1); riesgo del `UNIQUE` anotado en el plan (N2); un solo `PasswordResetRepository` (N3); código generado solo si hace falta (N4); `jsonList()` en los tests (N5). N6 aceptada. Segunda revisión: **APROBADA**, con 194 tests en verde. CP-15 queda cubierto en el servidor por los escenarios 1, 2 y 7.
