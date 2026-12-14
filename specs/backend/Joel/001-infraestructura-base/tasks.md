# Tareas 001: Infraestructura base del backend

> **Estado**: Aprobado en Gate 3 (2026-12-01). Implementada: T1.1–T4.1 hechas; spec validada por el Revisor (T4.2, 2026-12-03); pendiente el PR final.  
> **Fecha**: 2026-12-01  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issue**: #58  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Ramas**: `feature/58-infraestructura-base` (T1.1–T2.6; T2.2–T2.6 en el PR #64) y `feature/58-admin-health-registro` (T2.7–T4.2) → PR a `develop`

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo: primero la explicación y el código propuesto, y después de vuestra aprobación se escribe.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #58».
- Para los tests con base de datos, Docker Desktop tiene que estar abierto.

> **Progreso**: T1.1–T2.1 completadas y en `develop`; T2.2–T2.6 completadas, en revisión (PR #64); T2.7–T4.2 completadas. Pendiente: el PR final de T2.7–T4.2.

---

## T1 · Persistencia y entorno

### T1.1 Dependencias y lectura de `.env`
- **Archivos**: `backend/gradle/libs.versions.toml`, `backend/build.gradle.kts`.
- **Qué**: añadir las librerías y versiones de la sección 1 del plan. Hacer que la tarea `run` cargue `backend/.env` si existe.
- **Hecho**: `./gradlew build` compila y el `HealthRoutesTest` actual sigue pasando.
- **Commit**: `chore: añadir las dependencias de la infraestructura base`

### T1.2 Base de datos local y variables de ejemplo
- **Archivos**: `backend/compose.yaml`, `backend/.env.example`, `.gitignore`.
- **Qué**: PostgreSQL 18 con volumen, `healthcheck` y credenciales tomadas de `.env`. Fichero de ejemplo con todas las variables del plan (INF-02) y valores ficticios. `backend/.env` ignorado por Git.
- **Hecho**: `docker compose up -d` deja el contenedor en estado `healthy`, `docker compose down -v` lo borra y `git status` no muestra `.env`.
- **Spec**: INF-02, INF-03, escenario 12.
- **Commit**: `chore: añadir la base de datos local con Docker Compose`

### T1.3 Configuración (`AppConfig`)
- **Archivos**: `config/AppConfig.kt`, `application.yaml`, `AppConfigTest`.
- **Qué**: leer y validar las variables, con mensajes de error que nombran la variable. Escribir un aviso en el registro si `SEED_DATA_ENABLED=true`.
- **Hecho**: los tests unitarios cubren los valores por defecto, un valor no válido (`DB_POOL_SIZE=0` o `abc`) y las credenciales del ADMIN opcionales.
- **Spec**: INF-02.
- **Commit**: `feat: leer y validar la configuración del backend`

### T1.4 Soporte de tests
- **Archivos**: `test/.../support/TestDatabase.kt`, `TestClock.kt`, `TestDatabaseTest.kt`.
- **Qué**: un contenedor PostgreSQL compartido entre todos los tests, con un mensaje claro si Docker no está arrancado. Un reloj que se puede fijar y avanzar. (El atajo `testApp { }` pasa a T1.5, porque necesita `configureApplication`.)
- **Hecho**: un test mínimo conecta al contenedor y ejecuta `SELECT 1`.
- **Spec**: sección 6 (arnés).
- **Commit**: `test: añadir el soporte de tests con PostgreSQL real`

### T1.5 Conexión, migraciones y `dbQuery`
- **Archivos**: `database/DatabaseFactory.kt`, `database/DbQuery.kt`, `Application.kt` (`configureApplication(clock)`), `test/.../support/TestApp.kt`, `DatabaseTest`, `StartupFailureTest`. El `HealthRoutesTest` se adapta a `testApp`.
- **Qué**: pool + Flyway + Exposed, y la inyección de dependencias a mano en el orden del plan.
- **Hecho**: pasan los escenarios 1 (base de datos vacía → tablas creadas), 2 (reinicio sin volver a migrar) y 3 (base de datos inalcanzable → el servidor no arranca).
- **Spec**: INF-01, INF-04, RNF-02.
- **Commit**: `feat: conectar el backend a PostgreSQL y aplicar las migraciones`

### T1.6 Datos de prueba: catálogo
- **Archivos**: `db/seed/afterMigrate.sql`, `DatabaseTest`.
- **Qué**: 3 cines reales (con la dirección y las coordenadas comprobadas), 2 salas por cine con pasillo central, asientos generados, 6 películas con sinopsis propias y sesiones de hoy y los 7 días siguientes. Todo idempotente. Probablemente sean 2 bloques: catálogo y sesiones.
- **Hecho**: el escenario 11 pasa (con datos activados hay catálogo y sesiones futuras; sin activarlos, nada), y un segundo arranque no duplica filas.
- **Spec**: INF-10.
- **Commit**: `feat: añadir los datos de prueba del catálogo`

---

## T2 · Backend Ktor

### T2.1 Errores uniformes
- **Archivos**: `errors/ProblemDetail.kt` (DTO y `ProblemTypes`), `errors/ApiException.kt`, `errors/ErrorHandling.kt`, ruta de prueba `/test/boom`, `ErrorHandlingTest`.
- **Qué**: `StatusPages` con las correspondencias de la tabla del plan y la respuesta en `application/problem+json`.
- **Hecho**: pasan los escenarios 4 (`404`), 5 (JSON mal formado, campo que falta y campo desconocido → `400` con `errors`), 5b (`405`) y 6 (`500` sin detalles internos y con la traza en el registro). El 5b se prueba con `DELETE /api/v1/health` hasta que exista `/cinemas` (HU-04); entonces se cambiará a esa ruta.
- **Spec**: INF-05.
- **Commit**: `feat: responder todos los errores en formato ProblemDetail`

### T2.2 Validación de límites de los DTO
- **Archivos**: `ErrorHandling.kt` (instalación de `RequestValidation`), `errors/Validation.kt` (`Validatable` y `fieldRules`, añadido al implementar), un DTO y una ruta de prueba en `src/test`, `ErrorHandlingTest`.
- **Qué**: dejar listo el mecanismo con el que cada HU declara sus límites (longitud, mínimo, etc.) y que produce el `400` con `errors` por campo.
- **Hecho**: un DTO de prueba con un campo de más de 100 caracteres recibe `400 validation-failed` con ese campo en `errors`.
- **Spec**: INF-05.
- **Commit**: `feat: validar los límites de los datos de entrada`

### T2.3 Contraseñas y tokens
- **Archivos**: `auth/PasswordHasher.kt`, `auth/SessionTokens.kt`, `PasswordHasherTest`, `SessionTokensTest`.
- **Qué**: Argon2id con los parámetros del plan. Un token de 32 bytes aleatorios y su SHA-256 en hexadecimal.
- **Hecho**: el hash empieza por `$argon2id$v=19$m=19456,t=2,p=1$`; la contraseña correcta verifica y una incorrecta no; dos hashes de la misma contraseña son distintos por la sal; el token tiene 43 caracteres y su huella 64 caracteres hexadecimales.
- **Spec**: INF-06, INF-08.
- **Commit**: `feat: añadir el hash de contraseñas y la generación de tokens`

### T2.4 Datos de prueba: cuentas
- **Archivos**: `db/seed/afterMigrate.sql`, `backend/.env.example`, `PasswordHasherTest`.
- **Qué**: añadir `cliente@cartelera.test` y `trabajador@cartelera.test`, con el hash calculado con `PasswordHasher` y las contraseñas ficticias documentadas en el ejemplo.
- **Hecho**: un test verifica cada contraseña documentada contra el hash que hay en el SQL.
- **Spec**: INF-10.
- **Commit**: `feat: añadir las cuentas de prueba de cliente y trabajador`

### T2.5 Usuarios y sesiones
- **Archivos**: `auth/Role.kt`, `auth/UsersTable.kt`, `auth/SessionsTable.kt`, `auth/SessionRepository.kt`, `SessionRepositoryTest`.
- **Qué**: crear una sesión (30 días) y buscar el usuario a partir de un token: solo si la sesión no ha caducado y el usuario está activo.
- **Hecho**: devuelve el usuario con un token válido, y nada con un token inventado, con una sesión caducada justo en el instante límite o con un usuario dado de baja.
- **Spec**: INF-06, INF-11.
- **Commit**: `feat: guardar y comprobar las sesiones de usuario`

### T2.6 Autenticación y roles
- **Archivos**: `auth/Authentication.kt`, rutas de prueba por rol en `src/test`, `AuthenticationTest`.
- **Qué**: proveedor Bearer con el desafío `401` en `problem+json`, y `authorizedFor(roles)` con el `403`.
- **Hecho**:
  - pasan los escenarios 7 (sin token, token inventado, sesión caducada, trabajador dado de baja → `401`), 8 (rol no permitido → `403` sin ejecutar la operación), 9 (rol permitido → se ejecuta y conoce al usuario) y 9b (token caducado en una ruta pública → como invitado);
  - pasan los casos límite de la cabecera `Authorization` (`Basic`, `Bearer` sin token, espacios de más).
- **Spec**: INF-06, INF-07.
- **Commit**: `feat: autenticar por token y autorizar por rol`

### T2.7 ADMIN inicial
- **Archivos**: `auth/AdminBootstrap.kt`, `Application.kt`, `AdminBootstrapTest`.
- **Qué**: crear el primer ADMIN desde las variables de entorno.
- **Hecho**: pasa el escenario 10 (dos arranques: un solo ADMIN y la contraseña del primero), y también los casos de correo en mayúsculas, contraseña de menos de 8 caracteres y variables ausentes (aviso en el registro).
- **Spec**: INF-08, INF-09.
- **Commit**: `feat: crear la cuenta de administrador inicial al arrancar`

### T2.8 Estado del servicio con base de datos
- **Archivos**: `health/HealthRoutes.kt`, `HealthTest`. Se borra `HealthRoutesTest`.
- **Qué**: `SELECT 1` con 2 segundos de límite → `200` o `503 service-unavailable`.
- **Hecho**: pasa el escenario 11b: `200`; el contenedor se pausa → `503`; se reanuda → `200`, sin reiniciar el servidor.
- **Spec**: INF-13.
- **Commit**: `feat: comprobar la base de datos en el estado del servicio`

### T2.9 Registro de peticiones
- **Archivos**: `Application.kt` (`CallLogging`), `CallLoggingTest`.
- **Qué**: una línea `MÉTODO ruta -> estado (ms)` por petición.
- **Hecho**: un test captura el registro y comprueba el formato, y que el token de una petición autenticada no aparece en ninguna línea.
- **Spec**: INF-12.
- **Commit**: `feat: registrar las peticiones sin datos sensibles`

---

## T3 · App Android / Panel Angular

No aplica: esta spec no tiene interfaz.

---

## T4 · Integración y cierre

### T4.1 Prueba local de punta a punta y documentación
- **Archivos**: `README.md` (cómo arrancar el backend en local) y `backend/AGENTS.md` (reglas del subproyecto, previstas en `AGENTS.md` §2).
- **Qué**: arrancar el backend como lo hará cada miembro (`.env` copiado del ejemplo, `docker compose up -d`, `./gradlew run`) y comprobar a mano:
  - `/health` → `200`;
  - una ruta inexistente → `404`;
  - un método no admitido → `405`;
  - en la base de datos: el ADMIN creado, los datos de prueba y las sesiones de los próximos 7 días;
  - en el registro: líneas sin datos sensibles.
- **Hecho**: todo lo anterior se cumple y el README explica los pasos.
- **Commit**: `docs: explicar cómo arrancar el backend en local`

### T4.2 Validación y PR
- **Qué**:
  - `/sdd-validate`: el Revisor comprueba cada escenario de la spec contra su test, la conformidad con el contrato 1.1.0 y que `git ls-files` no contiene ningún `.env` (escenario 12);
  - actualizar `MEMORY.md` (spec 001 validada, próximo hito);
  - abrir el PR a `develop` con `Closes #58`, la etiqueta `enhancement`, el milestone M2 y el otro miembro como revisor.
- **Hecho**: CI en verde en el PR y validación sin fallos.
- **Commit**: `docs: marcar la spec 001 como validada`
