# Tareas 005: Recuperación de contraseña (backend)

> **Estado**: Aprobado en Gate 3 (2026-12-04). Implementada y validada (T2.1–T4.2, 2026-12-04).  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issue**: #51  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/51-recuperacion-contrasena`, que sale de `feature/18-pago-reserva` (spec 004, PR #70), encadenada sobre las specs 002 y 003 (PR #67 y #68). Cuando las anteriores estén en `develop`, se actualiza contra `develop` y el PR va a `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo: primero la explicación y el código propuesto, y después de vuestra aprobación se escribe.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #51».
- Para los tests con base de datos, Docker Desktop tiene que estar abierto.
- Los tests no se conectan nunca a Gmail: usan un `RecordingEmailSender` que guarda los correos.

---

## T1 · Persistencia

Sin tareas: la V1 ya tiene `password_reset_tokens` con su índice por `user_id` (plan, sección 6).

---

## T2 · Backend Ktor

### T2.1 Configuración del correo y del enlace
- **Archivos**: `config/AppConfig.kt`, `application.yaml`, `.env.example`, `support/TestApp.kt`, `AppConfigTest`.
- **Qué**: `PASSWORD_RESET_URL` obligatoria y con esquema; `GMAIL_ADDRESS` y `GMAIL_APP_PASSWORD` opcionales pero juntas, en un `EmailConfig` que no muestra la contraseña en `toString()`. `testApp` pasa una dirección de prueba. `.env.example` añade la dirección ficticia y las de Gmail comentadas, con una nota para crear la contraseña de aplicación.
- **Hecho**: sin `PASSWORD_RESET_URL`, o con un valor sin esquema, o con solo una variable de Gmail, `toAppConfig()` lanza `InvalidConfigException` con el nombre de la variable y sin su valor; sin ninguna de Gmail, la configuración queda sin correo; `toString()` no muestra la contraseña de aplicación; todos los tests existentes siguen en verde.
- **Spec**: decisiones 1 y 4, RNF-10.
- **Commit**: `feat: leer la configuración del correo y del enlace de recuperación`

### T2.2 Envío de correo
- **Archivos**: `gradle/libs.versions.toml`, `build.gradle.kts`, `email/EmailSender.kt`, `email/SmtpEmailSender.kt`, `email/LogEmailSender.kt`, `SmtpEmailSenderTest` y `LogEmailSenderTest` (unitarios).
- **Qué**: Angus Mail 2.0.5; la interfaz `EmailSender` y `EmailMessage`; el envío por SMTP de Gmail (STARTTLS obligatorio, autenticación y tiempos máximos de 10 s, en `Dispatchers.IO`) y el de desarrollo, que escribe el correo en el registro con el prefijo `[correo de desarrollo]`.
- **Hecho**: el mensaje SMTP que se construye tiene el remitente, el destinatario, el asunto y el cuerpo en UTF-8 (con tildes y eñes), sin conectarse a Gmail; el envío de desarrollo escribe el correo en el registro; `toString()` de `EmailMessage` no muestra el destinatario ni el cuerpo.
- **Spec**: ADR-018, decisión 4.
- **Commit**: `feat: enviar correos por SMTP de Gmail o al registro en desarrollo`

### T2.3 Texto del correo, tabla, DTO y error
- **Archivos**: `auth/PasswordResetEmail.kt`, `auth/PasswordResetTokensTable.kt`, `auth/AuthDtos.kt`, `auth/AuthErrors.kt`, `PasswordResetEmailTest` (unitario), `PasswordResetDtosTest` (unitario).
- **Qué**: el correo de recuperación (asunto, nombre, enlace con `?token=` o `&token=`, código, 30 minutos y la línea para quien no lo pidió); la tabla de V1; `PasswordResetRequest` y `PasswordReset` con sus reglas de validación y un `toString()` sin datos; `ResetLinkInvalidException` (`410`, `/problems/reset-link-invalid`).
- **Hecho**: el enlace se compone bien con y sin `?` en la dirección base; el texto lleva todo lo de la decisión 5; un correo mal formado, un código vacío o una contraseña de 7 o 129 caracteres dan errores de validación en su campo.
- **Spec**: decisiones 1 y 5; sección 2 (validaciones).
- **Commit**: `feat: añadir el correo, la tabla, los DTO y el error de la recuperación`

### T2.4 Pedir el correo (`POST /auth/password-reset-requests`)
- **Archivos**: `email/EmailQueue.kt`, `auth/PasswordResetRepository.kt` (crear el código e invalidar los anteriores), `auth/PasswordResetService.kt`, `auth/PasswordResetRoutes.kt`, `Application.kt`, `support/RecordingEmailSender.kt`, `support/TestApp.kt`, `PasswordResetRequestTest`.
- **Qué**: la cola acotada con su tarea de fondo, que se cancela al parar el servidor; la ruta responde `202` al momento; la tarea busca la cuenta activa, borra sus códigos sin usar, crea el nuevo de 30 minutos y, tras el commit, envía el correo. `Application.kt` elige el `EmailSender` según la configuración y avisa si es el de desarrollo; `testApp` acepta un `EmailSender`.
- **Hecho**: pasan los escenarios 1, 2 (respuestas idénticas y ningún correo), 7 (correo mal formado), 8 (cuenta de baja: `202` sin correo) y 11 (trabajador sin contraseña recibe el correo). En la base de datos solo queda la huella del código, no el código.
- **Spec**: RF-15, escenarios 1, 2, 7, 8 y 11, decisiones 2 y 3.
- **Commit**: `feat: pedir el correo de recuperación de contraseña`

### T2.5 Poner la contraseña nueva (`POST /auth/password-resets`)
- **Archivos**: `auth/PasswordResetRepository.kt` (gastar el código, cambiar la contraseña y cerrar las sesiones), `auth/PasswordResetService.kt`, `auth/PasswordResetRoutes.kt`, `PasswordResetTest`.
- **Qué**: el hash antes de la transacción y, dentro, el código bloqueado con `FOR UPDATE`, marcado como usado, la contraseña cambiada solo si la cuenta está activa y todas las sesiones borradas; `204` o `410`.
- **Hecho**: pasan los escenarios 3 (la anterior da `401` y las dos sesiones también), 4, 5 (también en el instante exacto de `expiresAt`), 6, 7 (contraseña corta o sin código; el código sigue sirviendo), 8 (código anterior a la baja) y 10 (solo sirve el último correo).
- **Spec**: RF-15, escenarios 3–8 y 10.
- **Commit**: `feat: poner una contraseña nueva con el código del correo`

### T2.6 Concurrencia y registro
- **Archivos**: `ConcurrentPasswordResetTest`, `PasswordResetLogTest`.
- **Qué**: dos cambios a la vez con el mismo código, en varias rondas; y una petición y un cambio completos capturando todo el registro, con un envío que simula el real.
- **Hecho**: en cada ronda un `204` y un `410`, la contraseña guardada es la del `204` y Exposed no reintenta ninguna transacción; el registro no contiene el código, la contraseña ni el correo. Una prueba de mutación (quitar el `FOR UPDATE` y la condición `used_at IS NULL`) confirma que el test de concurrencia detecta el fallo.
- **Spec**: escenarios 9 y 12, RNF-05.
- **Commit**: `test: comprobar el código usado a la vez y el registro de la recuperación`

---

## T3 · Contrato

Sin tareas: no cambia (plan, sección 5).

---

## T4 · Integración

### T4.1 Prueba de punta a punta y documentación
- **Archivos**: `backend/AGENTS.md` (paquete `email/`, la cola y el orden de bloqueo), `README.md` (las variables nuevas y cómo crear la contraseña de aplicación), `specs/backend/Joel/README.md`.
- **Qué**: con el servidor arrancado en local, primero con el envío de desarrollo y después con Gmail, si el usuario pone en su `.env` la cuenta y la contraseña de aplicación: pedir el correo de una cuenta del seed y de un correo que no existe (`202` las dos), abrir el correo recibido, cambiar la contraseña (`204`), iniciar sesión con la nueva y no con la anterior, y repetir el cambio con el mismo código (`410`). Anotar el resultado y actualizar la documentación.
- **Hecho**: el recorrido funciona contra el servidor real; el registro no muestra el código ni la contraseña de aplicación con Gmail configurado; la documentación refleja las rutas y las variables nuevas. CP-14 completo queda pendiente de la app.
- **Commit**: `docs: actualizar el estado tras la spec 005`
- **Resultado (2026-12-04)**: con el servidor local, la base de datos de Docker y el envío de desarrollo (Gmail sin configurar; el arranque lo avisa): registro de una cuenta nueva → `201`; petición del correo para un correo inexistente y para el registrado → `202` las dos, sin cuerpo; en el registro aparece un único correo, el de la cuenta registrada, con su nombre, el enlace con el código de 43 caracteres, el código suelto, los 30 minutos y la línea para quien no lo pidió; cambio con ese código → `204`; inicio de sesión con la nueva → `200` y con la anterior → `401`; la sesión abierta antes del cambio → `401` en `/me`; el mismo código otra vez → `410` `reset-link-invalid`; contraseña corta → `400`. El registro de peticiones no muestra el código ni la contraseña. El envío real por Gmail queda sin probar hasta que haya una cuenta del proyecto con contraseña de aplicación en `.env`.

### T4.2 Validación
- **Qué**: `/sdd-validate`: el Revisor comprueba cada escenario de la spec contra los tests y el código, la cola de fondo y el par de cambios con el mismo código.
- **Hecho**: el Revisor aprueba la spec, o se corrigen sus observaciones y se vuelve a validar.
- **Resultado (2026-12-04)**: RECHAZADO a la primera por un Revisor independiente, con 165 tests en verde, por una sola observación bloqueante; APROBADO en la segunda ronda, con 169 tests en verde. Comprobó cada escenario contra su test y recorrió el cambio de contraseña contra otro cambio con el mismo código, una petición nueva de correo, el inicio de sesión y las reservas, sin bloqueos mutuos ni reintentos. Observaciones y cómo se resolvieron:
  1. **Bloqueante**: el test del escenario 11 solo comprobaba que llegaba el correo; ahora el trabajador pone su primera contraseña (`204`) e inicia sesión (`200`).
  2. El inicio de sesión verificaba la contraseña fuera de la transacción y creaba la sesión después: si coincidía con un cambio de contraseña, esa sesión podía crearse tras el borrado de todas y sobrevivir. Ahora se crea tras bloquear la cuenta con `FOR SHARE` y comprobar que la contraseña verificada sigue siendo la guardada (`fix: no dejar viva una sesión abierta con la contraseña anterior`). Un test nuevo lo reproduce: sin el arreglo falla en la primera o segunda ronda. Efecto secundario aceptado: el inicio de sesión de un cliente espera a que termine una reserva suya en curso, que dura milisegundos.
  3. La cola de correos no tenía tests propios: ahora se comprueban el orden, que un fallo no detiene los siguientes ni deja datos personales en el registro, y el descarte cuando se llena.
  4. Lo que queda en la cola al parar el servidor se pierde: documentado en `Application.kt` y `backend/AGENTS.md` (el usuario puede volver a pedir el correo).
  5. El escenario 12 no probaba un fallo de envío: un test nuevo comprueba que un fallo con la dirección en el mensaje no la deja en el registro.

  CP-14 queda cubierto en el servidor (escenarios 1, 2 y 4); en la memoria sigue «Pendiente» hasta probarlo desde la app con el correo real.
- **Commit**: `docs: marcar la spec 005 como validada`
