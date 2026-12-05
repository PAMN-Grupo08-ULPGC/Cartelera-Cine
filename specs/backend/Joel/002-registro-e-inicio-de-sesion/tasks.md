# Tareas 002: Registro, inicio y cierre de sesión (backend)

> **Estado**: Aprobado en Gate 3 (2026-12-03). Implementada: T2.1–T4.1 hechas; spec validada por el Revisor (T4.2, 2026-12-03); pendiente del PR.  
> **Fecha**: 2026-12-03  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issues**: #12 y #14  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/14-autenticacion-backend`, que sale de `feature/58-admin-health-registro` porque necesita la spec 001. Cuando los PR #64 y #65 estén en `develop`, se actualiza contra `develop` y el PR va a `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo: primero la explicación y el código propuesto, y después de vuestra aprobación se escribe.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #12» o «Relacionado con #14».
- Para los tests con base de datos, Docker Desktop tiene que estar abierto.

> **Progreso**: T2.1–T4.2 completadas. Pendiente: el PR a `develop`, cuando la spec 001 esté fusionada.

---

## T1 · Persistencia

Sin tareas: el esquema de la V1 ya tiene `users` y `sessions` tal como los necesita esta spec (plan, sección 6).

---

## T2 · Backend Ktor

### T2.1 Reglas de validación nuevas
- **Archivos**: `errors/Validation.kt`, `FieldRulesTest`.
- **Qué**: `minLength`, `notBlank` y `email` en `FieldRules`, con el mismo estilo que `maxLength`.
- **Hecho**: los tests unitarios cubren los límites exactos (7, 8, 128 y 129 caracteres), un texto solo con espacios y correos válidos y no válidos (sin arroba, sin punto en el dominio, con espacios).
- **Commit**: `feat: añadir las reglas de longitud mínima, texto vacío y correo`

### T2.2 DTO del registro y del inicio de sesión
- **Archivos**: `auth/AuthDtos.kt`, `RegisterRequestTest` (unitario).
- **Qué**: `RegisterRequest` (con `validate()` sobre los valores normalizados), `LoginRequest`, `AuthSession`, `UserResponse` y `normalizeEmail`.
- **Hecho**: los tests unitarios comprueban que un nombre solo con espacios, un correo sin formato o una contraseña de 7 caracteres dan un error en su campo, y que el correo se normaliza a minúsculas y sin espacios.
- **Spec**: RF-01 (validaciones), escenario 2.
- **Commit**: `feat: añadir los DTO de registro e inicio de sesión`

### T2.3 Repositorio de usuarios y errores de autenticación
- **Archivos**: `auth/UserRepository.kt`, `auth/AuthErrors.kt`, `auth/SessionRepository.kt` (crear la sesión dentro de una transacción ya abierta y `delete`), `UserRepositoryTest`.
- **Qué**: crear un cliente con `ON CONFLICT DO NOTHING` (devuelve `null` si el correo ya existe), buscar por correo y por id. `InvalidCredentialsException` (`401`) y `EmailAlreadyRegisteredException` (`409` con `errors` en `email`).
- **Hecho**: los tests contra PostgreSQL real crean un cliente, lo encuentran por correo y por id, y un segundo alta con el mismo correo lanza `EmailAlreadyRegisteredException`.
- **Commit**: `feat: añadir el repositorio de usuarios y los errores de autenticación`

### T2.4 Registro (`POST /auth/register`)
- **Archivos**: `auth/AuthService.kt` (`register`), `auth/AuthRoutes.kt`, `Application.kt`, `RegisterTest`.
- **Qué**: hash fuera de la transacción, usuario y sesión en la misma transacción y respuesta `201`. Montar `authRoutes` en `configureApplication`.
- **Hecho**: pasan los escenarios 1, 2, 3, 4 y 11 (dos registros a la vez → un `201` y un `409`) y los casos límite de espacios, mayúsculas y longitudes; la contraseña guardada no es la enviada.
- **Spec**: RF-01, RNF-03, RNF-05.
- **Commit**: `feat: registrar clientes con la sesión iniciada`

### T2.5 Inicio de sesión (`POST /auth/login`)
- **Archivos**: `auth/AuthService.kt` (`login` y hash ficticio), `auth/AuthRoutes.kt`, `LoginTest`.
- **Qué**: verificar siempre una contraseña (la real o la ficticia) y crear la sesión solo si coincide y la cuenta está activa.
- **Hecho**: pasan los escenarios 5, 6 y 7 (el trabajador dado de baja y el que no tiene contraseña se crean con una consulta directa en el test) y el test de tiempo: un correo inexistente tarda al menos la mitad que una contraseña incorrecta, de media en varios intentos.
- **Spec**: RF-02, RNF-05.
- **Commit**: `feat: iniciar sesión con correo y contraseña`

### T2.6 Perfil y cierre de sesión (`GET /me` y `POST /auth/logout`)
- **Archivos**: `auth/Authentication.kt` (huella del token en `UserPrincipal`), `auth/AuthRoutes.kt`, `MeTest`, `LogoutTest`.
- **Qué**: `/me` devuelve el usuario de la sesión; `/auth/logout` borra solo la sesión del token enviado.
- **Hecho**: pasan los escenarios 8, 9 (la sesión B sigue funcionando después de cerrar la A) y 10, y cerrar dos veces da `401` la segunda vez. Los tests de autenticación de la spec 001 siguen pasando.
- **Spec**: RF-03.
- **Commit**: `feat: consultar el perfil y cerrar la sesión`

---

## T4 · Integración

### T4.1 Prueba de punta a punta y documentación
- **Archivos**: `backend/AGENTS.md` (estructura del paquete `auth/`), `README.md` (estado), `specs/backend/Joel/README.md`.
- **Qué**: con el servidor arrancado en local, recorrer a mano registro → `/me` → cierre de sesión → `/me` (`401`) e inicio de sesión con el cliente y el trabajador de prueba. Anotar el resultado y actualizar la documentación.
- **Hecho**: el recorrido funciona contra el servidor real y la documentación refleja las rutas nuevas. CP-01 y CP-02 de la memoria quedan pendientes de la app.
- **Resultado (2026-12-03)**: con el servidor local y la base de datos de Docker: registro → `201`; mismo correo → `409` con `errors` en `email`; `/me` → `200`; cierre de sesión → `204`; `/me` con ese token → `401`; inicio de sesión del cliente → `200` y del trabajador con el correo en mayúsculas → `200` con rol `WORKER`; contraseña incorrecta → `401` `invalid-credentials`. El registro del servidor solo muestra método, ruta, estado y duración: ningún correo, contraseña ni token.
- **Commit**: `docs: actualizar el estado tras la spec 002`

### T4.2 Validación
- **Qué**: `/sdd-validate`: el Revisor comprueba cada escenario de la spec contra los tests y el código.
- **Hecho**: dictamen «Aprobado» y la spec marcada como validada.
- **Resultado (2026-12-03)**: APROBADO por un Revisor independiente, con 69 tests en verde y sin fallos bloqueantes. Sus observaciones se corrigieron antes de marcar la spec como validada (commits `1f554a1` y `0a91278`):
  1. Un carácter nulo en el nombre o el correo daba `500` porque PostgreSQL lo rechaza: ahora `400` en el registro y `401` en el inicio de sesión. Una prueba de mutación confirmó que el test nuevo detecta el `500`.
  2. La contraseña del inicio de sesión no tenía límite: más de 128 caracteres → `401` sin calcular el hash.
  3. `insertCustomer` e `insertSession` no usan `dbQuery` porque forman parte de la transacción del registro: documentado como excepción en `backend/AGENTS.md`.
  4. `toString()` de `RegisterRequest` y `LoginRequest` ya no muestra la contraseña ni el correo.
  5. Más cobertura: correo con espacios en el inicio de sesión, rol `ADMIN` y `type` en el escenario 4, cuenta `WORKER` existente en el escenario 3, ninguna sesión en el escenario 7 y recuento de sesiones por cuenta (no global) en `LoginTest`.

  Con las correcciones, 74 tests en verde. CP-01 y CP-02 de la memoria quedan pendientes de la app.
- **Commit**: `docs: marcar la spec 002 como validada`
