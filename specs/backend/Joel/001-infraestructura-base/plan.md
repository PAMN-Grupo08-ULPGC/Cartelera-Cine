# Plan 001: Infraestructura base del backend

> **Estado**: Aprobado en Gate 2 (2026-12-01). Tareas aprobadas en Gate 3 (2026-12-01); implementado y validado (2026-12-03).  
> **Fecha**: 2026-12-01  
> **Spec**: [`spec.md`](spec.md) (aprobada en Gate 1) · **Issue**: #58  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-009, ADR-010, ADR-012 a ADR-021 (`MEMORY.md`)

Todo lo de este plan está en `backend/`. No toca la app ni el panel.

---

## 1. Dependencias nuevas

Versiones comprobadas en Maven Central el 2026-12-01. Todas funcionan con JDK 25 y se añaden a `gradle/libs.versions.toml`.

| Librería | Versión | Para qué | ADR |
|---|---|---|---|
| `exposed-core`, `exposed-jdbc`, `exposed-java-time` | 1.6.1 | Tablas y consultas con el DSL; `exposed-java-time` mapea `timestamptz` a `java.time` | 013 |
| `HikariCP` | 7.1.0 | Pool de conexiones | 013 |
| `flyway-core`, `flyway-database-postgresql` | 13.13.0 | Migraciones al arrancar | 013 |
| `postgresql` (driver JDBC) | 42.7.15 | Conexión a PostgreSQL | 007 |
| `password4j` | 1.8.4 | Argon2id | 015 |
| `ktor-server-auth` | 3.6.2 (la de Ktor) | Token Bearer | 014 |
| `ktor-server-status-pages` | 3.6.2 | Errores → `ProblemDetail` | 020 |
| `ktor-server-request-validation` | 3.6.2 | Validación de los DTO de entrada | 020 |
| `ktor-server-call-logging` | 3.6.2 | Registro de peticiones (INF-12) | — |
| `testcontainers-postgresql` (solo tests) | 2.0.5 | PostgreSQL real y desechable en los tests | 019 |

Se usa `java.time` (`Instant`, `Clock`) en lugar de `kotlinx-datetime`: viene con el JDK y `Clock` permite fijar la hora en los tests sin otra librería (INF-11).

---

## 2. Estructura de paquetes

Paquetes por funcionalidad (ADR-010) bajo `es.ulpgc.pamn.carteleracine.backend`. Solo se crea lo que usa esta spec. Las tablas de cines, reservas, etc. llegan con su HU.

```
backend/
├── compose.yaml                      PostgreSQL local (INF-03)
├── .env.example                      variables documentadas, valores ficticios (INF-02)
└── src/
    ├── main/kotlin/.../backend/
    │   ├── Application.kt            module(): monta todo en orden; configureApplication(clock)
    │   ├── config/AppConfig.kt       lee y valida la configuración (INF-02)
    │   ├── database/
    │   │   ├── DatabaseFactory.kt    pool + Flyway + Exposed (INF-01, INF-04)
    │   │   └── DbQuery.kt            dbQuery { }: transacción fuera del hilo de la petición (RNF-02)
    │   ├── errors/
    │   │   ├── ProblemDetail.kt      DTO RFC 7807 y constantes de los type
    │   │   ├── ApiException.kt       excepción base de los errores de negocio (status + type)
    │   │   └── ErrorHandling.kt      StatusPages: 400/404/405/500 → problem+json (INF-05)
    │   ├── auth/
    │   │   ├── Role.kt               enum CUSTOMER, WORKER, ADMIN
    │   │   ├── UsersTable.kt         tabla users (Exposed)
    │   │   ├── SessionsTable.kt      tabla sessions (Exposed)
    │   │   ├── PasswordHasher.kt     Argon2id: hash y verify (INF-08)
    │   │   ├── SessionTokens.kt      genera el token y calcula su SHA-256
    │   │   ├── SessionRepository.kt crear sesión y buscar usuario por token (INF-06)
    │   │   ├── Authentication.kt     proveedor Bearer + authorizedFor(roles) (INF-06, INF-07)
    │   │   └── AdminBootstrap.kt     crea el ADMIN inicial (INF-09)
    │   └── health/HealthRoutes.kt    comprueba la base de datos (INF-13)
    ├── main/resources/
    │   ├── application.yaml          valores leídos del entorno con defecto local
    │   ├── db/migration/V1__esquema_inicial.sql   (ya existe)
    │   └── db/seed/afterMigrate.sql  datos de prueba (INF-10)
    └── test/kotlin/.../backend/
        ├── support/                  TestDatabase (contenedor compartido), TestClock, testApp { }
        └── una clase de test por bloque: errors, auth, health, database, bootstrap, seed
```

**Inyección de dependencias a mano (ADR-020).** `Application.module()` solo llama a `configureApplication(Clock.systemUTC())`. Esa función crea, en este orden: configuración → base de datos → repositorios → plugins → rutas, pasándolos por constructor. Los tests llaman a `configureApplication(testClock)` con su propio reloj y su configuración.

---

## 3. Diseño por requisito

### INF-01, INF-04 · Base de datos (`DatabaseFactory`)
1. Crea un `HikariDataSource` con la URL, el usuario, la contraseña y `maximumPoolSize` de la configuración. Si no puede conectar, Hikari lanza una excepción al crearse, el servidor no llega a escuchar y el registro muestra el motivo. La URL no lleva contraseña, así que no se filtra.
2. Ejecuta `Flyway.migrate()` con `classpath:db/migration` y, si `SEED_DATA_ENABLED=true`, también `classpath:db/seed`. Flyway usa un bloqueo de PostgreSQL, así que si dos instancias arrancan a la vez, la migración se aplica una sola vez. Flyway abre sus propias conexiones, fuera del pool: necesita varias a la vez (tres con el callback de datos de prueba) y no debe depender de `DB_POOL_SIZE`.
3. Conecta Exposed a ese mismo pool.

`dbQuery { }` ejecuta cada transacción con `withContext(Dispatchers.IO) { transaction(db) { … } }`. Así el hilo que atiende peticiones nunca se bloquea esperando a la base de datos (RNF-02).

### INF-02 · Configuración (`AppConfig`, `application.yaml`, `.env.example`)

| Variable | Defecto (solo local) | Obligatoria en producción |
|---|---|---|
| `PORT` | `8080` | No |
| `DB_URL` | `jdbc:postgresql://localhost:5432/cartelera` | Sí |
| `DB_USER` / `DB_PASSWORD` | `cartelera` / `cartelera` | Sí |
| `DB_POOL_SIZE` | `10` | No |
| `SEED_DATA_ENABLED` | `false` | No (nunca `true`) |
| `ADMIN_EMAIL` / `ADMIN_PASSWORD` | sin defecto | Para crear el primer ADMIN |

- `application.yaml` usa la sintaxis `"$VAR:defecto"` de Ktor. `AppConfig` lee esos valores y valida los formatos (por ejemplo, que `DB_POOL_SIZE` sea un número mayor que 0). Si algo no es válido, el arranque falla con un mensaje que nombra la variable. Las variables obligatorias sin defecto, como la clave del QR, llegarán con su HU y usarán el mismo mecanismo.
- `backend/.env.example` se versiona con valores ficticios y una línea de explicación por variable. `backend/.env` se añade al `.gitignore` (RNF-10).
- **Cómo llegan las variables en local**: la tarea `run` de Gradle lee `backend/.env` si existe y pasa sus valores al proceso (unas 10 líneas en `build.gradle.kts`). `compose.yaml` lee el mismo `.env`. Un solo fichero para todo.

### INF-03 · Base de datos local (`compose.yaml`)
Un servicio `postgres:18-alpine` con un volumen con nombre, el puerto 5432, las credenciales tomadas de `.env` (con los mismos defectos) y un `healthcheck` con `pg_isready`.
- Levantar: `docker compose up -d`.
- Empezar de cero: `docker compose down -v`.

### INF-05 · Errores (`ErrorHandling`)
- `ProblemDetail` es una `data class` `@Serializable` con `type`, `title`, `status` y los opcionales `detail`, `instance`, `errors`, `firstUsedAt` y `showtimeStartsAt`. Se serializa sin los campos nulos y se responde con `Content-Type: application/problem+json`.
- Las constantes de los `type` están en un único `object ProblemTypes`, para no repetir textos.
- `ApiException(status, type, title, …)` es la base de los errores de negocio que lanzarán las HU (`SeatsUnavailableException`, …). `StatusPages` la traduce sin código específico por error.
- Correspondencias de `StatusPages`:

| Origen | Respuesta |
|---|---|
| `ApiException` | su `status` y su `type` |
| Ruta sin coincidencia (`status(404)`) | `404 not-found` |
| Método no admitido (`status(405)`) | `405 method-not-allowed` |
| JSON mal formado, campo que falta o que sobra, tipo incorrecto (`BadRequestException` con la `SerializationException` de causa) | `400 validation-failed`; `errors` con el campo cuando se puede extraer |
| `RequestValidationException` (límites de los DTO) | `400 validation-failed` con `errors` por campo |
| Cualquier otra `Throwable` | `500 internal-error`; se registra la traza completa y la respuesta solo lleva `type`, `title` y `status` |

- El JSON de entrada usa `ignoreUnknownKeys = false` (es el valor por defecto de kotlinx.serialization), así que los campos desconocidos dan `400`, como decidisteis en la clarificación.

### INF-06, INF-07 · Autenticación y roles (`auth/`)
- **Token** (`SessionTokens`): 32 bytes de `SecureRandom` en Base64 URL-safe (43 caracteres). Se guarda su SHA-256 en hexadecimal (`char(64)`, V1). `SessionRepository.create(userId)` devuelve el token en claro una sola vez, con `expires_at = clock.instant() + 30 días`. Esta spec no lo usa desde ninguna ruta: lo usarán los tests y después el login de HU-03.
- **Proveedor Bearer** (`install(Authentication) { bearer("session") { … } }`): calcula el SHA-256 del token recibido y busca la sesión con una sola consulta (`sessions` ⋈ `users`), con la condición `expires_at > now AND is_active`. `now` viene del `Clock`, así que la caducidad incluye el instante exacto del límite. Si la encuentra, el `Principal` es `UserPrincipal(userId, role)`. Si no, el desafío responde `401 unauthenticated` en `problem+json`.
- **Roles**: `fun Route.authorizedFor(vararg roles: Role, build: Route.() -> Unit)` envuelve `authenticate("session")` y un plugin de ruta que, en el hook `AuthenticationChecked`, responde `403 forbidden` si el rol no está en la lista. La operación no llega a ejecutarse. Uso en las HU:
  ```kotlin
  authorizedFor(Role.WORKER) { post("/ticket-validations") { … } }
  ```
- **Rutas públicas**: no se envuelven en `authenticate`, así que el token se ignora sin consultarlo (escenario 9b).

### INF-08 · Contraseñas (`PasswordHasher`)
Argon2id con los parámetros mínimos recomendados por OWASP: 19 MiB de memoria, 2 iteraciones, paralelismo 1, sal de 16 bytes y hash de 32 bytes. Se fijan en el código, no en un fichero de propiedades. El hash resultante (formato PHC, `$argon2id$v=19$m=19456,t=2,p=1$…`) lleva los parámetros dentro, así que se podrán subir en el futuro sin invalidar las contraseñas guardadas. `verify(password, hash)` devuelve `Boolean`.

### INF-09 · ADMIN inicial (`AdminBootstrap`)
Se ejecuta al arrancar, después de Flyway, dentro de una transacción:
- si ya existe algún ADMIN → no hace nada;
- si no existe y faltan las variables → escribe un aviso en el registro;
- si la contraseña tiene menos de 8 caracteres → no crea la cuenta y lo indica en el registro;
- en otro caso → inserta el ADMIN con el correo en minúsculas y la contraseña con hash.

Si dos instancias arrancan a la vez, el `UNIQUE (email)` impide que haya dos ADMIN con ese correo.

### INF-10 · Datos de prueba (`db/seed/afterMigrate.sql`)
`afterMigrate.sql` es un *callback* de Flyway: se ejecuta después de cada `migrate()`, pero solo cuando la carpeta `db/seed` está activada. Es idempotente:
- **Catálogo** con UUID fijos e `INSERT … ON CONFLICT DO NOTHING`:
  - 3 cines reales (OCINE Premium 7 Palmas, Yelmo Cines Las Arenas y Yelmo Cines Premium Alisios), con su dirección y sus coordenadas comprobadas al implementar;
  - 2 salas por cine, con cuadrícula y pasillo central; los asientos se generan con `generate_series`;
  - 6 películas con título real, sinopsis escrita por el equipo y un cartel de relleno (`https://placehold.co/300x450?text=…`).
- **Sesiones** de hoy y los 7 días siguientes (`date_trunc('day', now())` + horas fijas), con `ON CONFLICT (hall_id, starts_at) DO NOTHING`. Cada arranque rellena los días que falten, así que la base de datos local nunca se queda sin sesiones futuras.
- **Cuentas de prueba**: `cliente@cartelera.test` (CUSTOMER) y `trabajador@cartelera.test` (WORKER). Sus contraseñas ficticias van en `.env.example`. El hash Argon2id se calcula una vez al implementar y se escribe en el SQL. El dominio `.test` está reservado y no puede ser un correo real.

### INF-11 · Hora
Todo lo que depende de la hora recibe un `java.time.Clock`. Los tests usan un `TestClock` (subclase de `Clock`) que se puede fijar y avanzar.

### INF-12 · Registro (`CallLogging`)
Formato `GET /api/v1/health -> 200 (3 ms)`. Usa la ruta sin la query y nunca registra cabeceras. `logback.xml` no cambia.

### INF-13 · `/health`
Ejecuta `SELECT 1` con un tiempo límite de 2 segundos dentro de `dbQuery`. Si funciona → `200 {"status":"UP"}`. Si falla o tarda demasiado → `503 service-unavailable`. Como el pool vuelve a conectar solo, cuando PostgreSQL vuelve, `/health` vuelve a dar `200` sin reiniciar el servidor (escenario 11b).

---

## 4. Tests (arnés de la spec, sección 6)

- **`TestDatabase`**: un único `PostgreSQLContainer("postgres:18-alpine")` para toda la ejecución de tests, arrancado la primera vez que se usa, con `SEED_DATA_ENABLED=true`. Arrancar un contenedor por clase multiplicaría el tiempo.
- **`testApp { }`**: atajo sobre `testApplication` que configura la base de datos del contenedor y un `TestClock`. También registra las rutas de prueba (`/test/customer`, `/test/worker`, `/test/admin` y `/test/boom`, que lanza una excepción), que solo existen en `src/test`.
- **Aislamiento**: cada test crea sus propios usuarios con un correo único, en lugar de vaciar las tablas. Es más rápido y deja intactos los datos de prueba.
- **Correspondencia con la spec**:

| Clase | Escenarios |
|---|---|
| `DatabaseTest` | 1, 2 y 11 (el 11 usa una segunda base de datos del mismo contenedor, sin datos de prueba) |
| `StartupFailureTest` | 3: URL a un puerto cerrado → el arranque lanza una excepción |
| `ErrorHandlingTest` | 4, 5, 5b y 6 |
| `AuthenticationTest` | 7, 8, 9 y 9b; los casos límite de la cabecera `Authorization`; la caducidad en el instante exacto; la baja con la sesión abierta |
| `AdminBootstrapTest` | 10 y los casos límite del ADMIN |
| `HealthTest` | 1 y 11b (este último, parando y reanudando el contenedor) |
| `PasswordHasherTest`, `SessionTokensTest` | unitarios, sin base de datos |

- El escenario 12 (secretos) se comprueba en la revisión del PR: `git ls-files` no debe contener ningún `.env`.
- El `HealthRoutesTest` actual se sustituye por `HealthTest`, porque `/health` ahora necesita base de datos.
- **CI**: `backend.yml` no cambia. Los runners `ubuntu-latest` traen Docker, que es lo que necesita Testcontainers. En Windows, para ejecutar los tests hace falta Docker Desktop abierto.

---

## 5. Cambios en el contrato (`docs/spec/openapi.yaml`, versión 1.0.0 → 1.1.0)

Ya preparados en la rama, pendientes de vuestra aprobación en este Gate:
- `/health`: añade la respuesta `503` (`ProblemDetail`) y la descripción «Solo responde 200 si la base de datos contesta».
- `ProblemDetail`: añade `method-not-allowed` (405), `internal-error` (500) y `service-unavailable` (503). Precisa que `not-found` cubre también las rutas que no existen.
- Descripción general: los campos desconocidos dan `400`, y en las operaciones públicas el token no válido se ignora.

## 6. Base de datos

El esquema no cambia: la V1 ya tiene `users` y `sessions` tal como los necesita esta spec. La única novedad es `db/seed/afterMigrate.sql`, que no es una migración del esquema y nunca se carga en producción.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Maven Central responde `429` en la CI (ya pasó en el PR #57) | Volver a lanzar el job. Si se repite a menudo, activar la caché de dependencias de `setup-gradle`, que ya está en el workflow |
| Testcontainers no encuentra Docker en Windows | `TestDatabase` falla con un mensaje claro («arranca Docker Desktop»), no con una traza de Testcontainers |
| El hash de las cuentas de prueba no coincide con los parámetros de `PasswordHasher` | `PasswordHasherTest` verifica la contraseña documentada contra el hash del SQL |
| `afterMigrate.sql` se activa en producción por error | Por defecto es `false`. Además, `AppConfig` escribe un aviso destacado en el registro cuando está activado |
