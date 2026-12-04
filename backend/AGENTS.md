# Reglas del subproyecto backend

Este documento concreta para `backend/` las reglas generales de `AGENTS.md`. Se aplica a cualquier persona que toque el servidor Ktor.

## Specs y propiedad

- Las specs de backend viven en `specs/backend/<persona>/<numero>-<nombre>/`.
- Cada persona escribe en su carpeta y no edita las specs de la otra. Si necesitas un cambio en una spec ajena, propónlo y coordínalo en un PR.
- `docs/spec/openapi.yaml` es el contrato común. No cambies una ruta, un DTO o un código de estado sin un PR propio aprobado por los dos miembros.
- Anota tus tareas y avances en tu `MEMORY.<persona>.local.md`.

## Comandos

Ejecuta los comandos desde `backend/` (es un proyecto Gradle independiente, ADR-009), con `.env` copiado de `.env.example` y Docker Desktop abierto:

```powershell
docker compose up -d         # PostgreSQL local
.\gradlew.bat run            # arranca el servidor con backend/.env si existe
.\gradlew.bat test           # tests; necesita Docker Desktop para Testcontainers
.\gradlew.bat build          # compila y empaqueta
docker compose down -v       # borra la base de datos local y empieza de cero
```

El proyecto usa JDK 25 mediante toolchain; Gradle lo descarga si hace falta. Los tests de integración usan PostgreSQL real con Testcontainers (ADR-019), así que Docker Desktop debe estar abierto.

## Código

- Paquetes por funcionalidad bajo `es.ulpgc.pamn.carteleracine.backend` y rutas bajo `/api/v1` (ADR-010).
- Código, tablas y columnas en inglés; comentarios, mensajes del registro y documentación en español.
- Solo el backend accede a PostgreSQL. No expongas entidades de base de datos: usa DTOs inmutables.
- Inyección de dependencias a mano (ADR-020): `configureApplication(clock)` crea configuración → base de datos → repositorios → plugins → rutas y las pasa por constructor.
- Todo acceso a la base de datos va dentro de `database.dbQuery { }`, que no bloquea el hilo de la petición (RNF-02). Excepción: las funciones que forman parte de una transacción mayor (`UserRepository.insertCustomer`, `SessionRepository.insertSession`, `PasswordResetRepository`, `WorkerRepository`) no abren la suya; quien las llama las mete en un único `dbQuery` para que todo se guarde o nada. `BookingRepository` entero sigue esta regla: sus funciones se ejecutan dentro de la transacción que abre `BookingService`.
- Un conflicto esperado no se resuelve con una excepción SQL: Exposed reintenta en silencio la transacción que la lanza. Se usa `ON CONFLICT DO NOTHING` (`insertIgnore`) o se bloquea antes la fila con `FOR UPDATE`. En los tests, `failedTransactionAttempts { }` comprueba que no hubo reintentos.
- Las transacciones que bloquean varias filas lo hacen siempre en el mismo orden global, para evitar bloqueos mutuos: `users` → `showtimes` → `bookings` → `booking_seats`. El cliente y las sesiones se bloquean con `FOR NO KEY UPDATE` (no frena las claves foráneas que las referencian); quien vaya a insertar asientos de una sesión bloquea antes esa sesión (`lockShowtimes`, por id); cancelar y limpiar solo borran asientos de reservas que ya tienen bloqueadas y nunca insertan después. La recuperación de contraseña bloquea su código (`lockUnusedCode`, `FOR UPDATE`) → `users` → `sessions`; el inicio de sesión crea la sesión después de `lockIfCredentialsUnchanged` (`FOR SHARE` sobre `users`), así que ninguna sesión abierta con la contraseña anterior sobrevive al cambio (y el inicio de sesión de un cliente espera a que acabe una reserva suya en curso); nada bloquea esas tablas en otro orden. La baja y el cambio de correo de un trabajador lo respetan: borran sus códigos sin usar antes de actualizar `users`, y la baja cierra sus sesiones al final. El pago solo bloquea su reserva (`findOwnBookingForUpdate`, el mismo bloqueo que la cancelación) y después inserta entradas, que solo referencian `booking_seats`: no vuelve a `users` ni a `showtimes`. Varias reservas se bloquean juntas y por id (`ORDER BY id FOR UPDATE`, como `lockPendingInOrder`), al cerrar una reserva se actualiza antes que borrar sus asientos, y los asientos se insertan ordenados por id.
- La hora sale siempre del `Clock` inyectado, nunca de `Instant.now()` ni de `now()` de PostgreSQL, para poder probarla. Excepción: el seed (`db/seed/afterMigrate.sql`) usa `now()` de PostgreSQL, porque INF-10 pide sesiones con fechas relativas al momento de cargarlo; el código de la aplicación no lo usa.
- Migraciones Flyway en `src/main/resources/db/migration/`: se añade una nueva `V<n>__<descripcion>.sql`; **nunca se edita una ya aplicada**. Las tablas de Exposed solo describen el esquema.
- Errores 4xx/5xx en `application/problem+json` (`ProblemDetail`, ADR-020): los de negocio son una subclase de `ApiException` con su `status` y su `type` en `ProblemTypes`; no se responde un error a mano.
- Nada sensible en el registro (RNF-05): ni contraseñas, ni tokens, ni correos. Excepción: `LogEmailSender`, el envío de desarrollo que se usa sin Gmail configurado, escribe el correo completo para poder probarlo en local.
- Los correos se envían con un `EmailSender` (ADR-018) y nunca dentro de una transacción ni haciendo esperar a la respuesta: el trabajo va a una `EmailQueue`, una cola acotada con una única tarea que lo procesa en orden. Al parar el servidor, lo que queda en la cola se pierde (el usuario puede volver a pedir el correo). En los tests, `testApp` usa un `RecordingEmailSender` y nunca Gmail.
- No subas secretos ni `backend/.env`; solo se versiona `.env.example` (RNF-10). La clave de los QR (`QR_SECRET`, al menos 32 caracteres) y la dirección del enlace de recuperación (`PASSWORD_RESET_URL`) son obligatorias: sin ellas el servidor no arranca. `GMAIL_ADDRESS` y `GMAIL_APP_PASSWORD` son opcionales pero van juntas.
- Las tareas se entregan en bloques de ~50 líneas, con explicación previa y tests.

## Estructura

```
es.ulpgc.pamn.carteleracine.backend
├── Application.kt        configureApplication(clock): montaje del servidor y registro de peticiones
├── config/               AppConfig: variables de entorno validadas
├── database/             conexión, Flyway y dbQuery
├── errors/               ProblemDetail, ApiException, Validatable y StatusPages
├── auth/                 contraseñas, sesiones, autenticación por rol, ADMIN inicial, registro, inicio y cierre de sesión, perfil y recuperación de contraseña (`/auth/*`, `/me`)
├── admin/                cuentas de trabajador del panel: alta con correo de bienvenida, lista, consulta, modificación, baja y reactivación (`/admin/workers`), solo para `ADMIN`
├── email/                EmailSender (Gmail por SMTP o el registro en desarrollo) y la cola de envíos (ADR-018)
├── health/               /health
├── catalog/              tablas de cines, salas, asientos, películas y sesiones (las amplía la cartelera)
├── bookings/             mapa de asientos, reserva, cancelación, pago y liberación de reservas caducadas (`/showtimes/{id}/seats`, `/bookings`, `/bookings/{id}/payment`)
└── tickets/              tabla y DTO de las entradas y firma del QR (`QrCodeSigner`, ADR-017); los amplían «Mis entradas» y la validación
```

Cada HU añade su paquete (`movies/`, `bookings/`…) con sus rutas, su repositorio y sus DTO.

## Cómo se añade una ruta

1. **Contrato primero**: la ruta y sus DTO tienen que estar en `docs/spec/openapi.yaml`.
2. **DTO**: `@Serializable` con los mismos nombres que el JSON. Si tiene límites, implementa `Validatable` con `fieldRules { maxLength(…); minimum(…) }`.
3. **Repositorio**: recibe `Database` (y `Clock` si lo necesita) por constructor y usa `dbQuery`.
4. **Ruta**: pública, o dentro de `authorizedFor(Role.…) { }`; el usuario está en `call.principal<UserPrincipal>()`.
5. **Tests**: con `testApp { }` contra PostgreSQL real (`TestDatabase`), un `TestClock` si hay horas, y las cuentas del seed (`cliente@` y `trabajador@cartelera.test`). Para reservas, `BookingFixtures` da a cada test su propio reloj y su propia sesión, para que no choquen entre sí ni con el seed.
