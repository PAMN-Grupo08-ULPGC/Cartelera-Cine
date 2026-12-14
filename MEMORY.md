# Memoria del Proyecto — Cartelera de Cine

> Este documento persiste el estado vivo del proyecto, decisiones de arquitectura (ADRs), modelo de datos y roadmap bajo las metodologías Spec-Driven Development (SDD) y Outcome-Driven Development (ODD).
>
> No confundir con la memoria académica del trabajo (`docs/memoria/memoria.tex`), que es la que se entrega.

---

## 1. Estado Actual y Fases
- **Fase actual**: Implementación (milestone `M2 - Implementación`). El análisis está cerrado en `docs/memoria/memoria.tex` (actores, RF, RNF, HU y casos de uso CU-01/CU-02); proyecto Android base en `app/` y esqueleto del backend en `backend/` con `GET /api/v1/health` (issue #11). Contrato de la API v1 acordado en `docs/spec/openapi.yaml` para todas las HU (ADR-012). La spec `backend/Joel/001-infraestructura-base` está fusionada en `develop` (PR #64 y #65, `Closes #58`), igual que el contrato 1.2.0 (PR #66). Las specs `backend/Joel/002-registro-e-inicio-de-sesion` y `backend/Joel/003-reserva-de-asientos` están implementadas y validadas, a la espera de revisión en los PR #67 y #68 (el #68 va encadenado sobre el #67). La spec `backend/Joel/004-pago-de-la-reserva` también está implementada y validada, en el PR #70 (encadenado sobre el #68), y su ajuste del contrato (1.3.0, `403` al pagar) está en el PR #69. Las specs `backend/Joel/005-recuperacion-de-contrasena` (rama `feature/51-recuperacion-contrasena`, encadenada sobre la 004) y `backend/Joel/006-cuentas-de-trabajador` (rama `feature/13-cuentas-trabajador`, encadenada sobre la 005) están implementadas y validadas, en los PR #71 y #72 (encadenados sobre el #70). Con ellas termina la parte de backend de Joel.
  - Actores: Invitado (ACT-01), Cliente (ACT-02), Trabajador (ACT-03), Servicio externo (ACT-04) y Administrador (ACT-05).
  - Requisitos RF-01 a RF-17, RNF-01 a RNF-10, historias HU-01 a HU-13 y casos de prueba CP-01 a CP-15.
  - Cifras fijadas: aviso previo 1 hora antes (RF-12), enlace de recuperación de contraseña de 30 minutos y un solo uso (RF-15), prueba de carga con 100 usuarios (RNF-04).
  - Prototipos de Figma en `docs/memoria/figuras/mockups/`.
  - Pendiente de reflejar en la memoria por el contrato: CU-02 3b pasa a «entrada fuera de horario» (se acepta desde 30 minutos antes del inicio hasta el final de la película) y el registro no verifica el correo (limitación conocida).
- **Próximo hito**: Fusionar los PR #67, #68 y #70, por ese orden, y el #69 del contrato; después los #71 y #72 de las specs 005 y 006; luego, las specs de `app` y `admin` que falten (entre ellas, el panel de HU-02 sobre `/admin/workers`). Pendiente para una spec de infraestructura: fijar el aislamiento READ COMMITTED en la configuración (observación de las validaciones de las specs 003 y 004).
- **Última actualización**: 2026-12-04

---

## 2. Registro de Decisiones Arquitectónicas (ADRs)

| ID | Fecha | Decisión | Contexto / Motivo | Estado |
| :--- | :--- | :--- | :--- | :--- |
| **ADR-000** | — | App Android nativa en Kotlin | Impuesto por la asignatura (PAMN). | Aprobado |
| **ADR-004** | 2026-11-17 | Backend propio en Kotlin con Ktor | Mismo lenguaje en la app y en el servidor; decidido por el equipo. | Aprobado |
| **ADR-005** | 2026-11-17 | Panel de administración web en Angular para gestionar trabajadores | Los trabajadores no se registran desde la app; el administrador los da de alta, consulta, modifica y da de baja (CRUD básico, RF-16). El panel usa la API del backend sobre la misma base de datos, así que los cambios son inmediatos (un trabajador nuevo puede iniciar sesión en cuanto pone su contraseña). | Aprobado |
| **ADR-006** | 2026-11-17 | Envío de correos con una cuenta de Gmail | Recuperación de contraseña (RF-15) y alta de trabajadores (RF-16). Se concreta en ADR-018. Las credenciales nunca se suben al repositorio (RNF-10). | Aprobado |
| **ADR-007** | 2026-11-17 | Base de datos PostgreSQL | Única base de datos del sistema. Solo el backend Ktor accede a ella; la app y el panel trabajan sobre ella a través de la API. | Aprobado |
| **ADR-008** | 2026-11-17 | Arquitectura MVVM en la app Android | Separa interfaz, lógica de presentación y datos (RNF-01) y facilita los estados de carga, éxito, vacío y error (RNF-07). | Aprobado |
| **ADR-001** | 2026-11-17 | Un único repositorio en GitHub para documentación, specs y código | Versionar specs, contratos y código juntos sin divergencias. | Aprobado |
| **ADR-002** | 2026-11-17 | Metodología SDD Contract-First | OpenAPI único (`docs/spec/openapi.yaml`) como contrato vinculante entre la app, el panel y el backend. | Aprobado |
| **ADR-003** | 2026-11-17 | Entregas incrementales asistidas por IA (~50 líneas) | Control total del usuario y aprendizaje didáctico, necesario para explicar el código en la defensa. | Aprobado |
| **ADR-009** | 2026-11-30 | Backend como proyecto Gradle independiente en `backend/`, con JDK 25 | Desacopla las versiones de Kotlin y del JDK del backend de las de la app (la app usa Kotlin 2.2.10 y Java 11). Gradle descarga el JDK 25 si no está instalado. | Aprobado |
| **ADR-010** | 2026-11-30 | Estructura del backend: paquetes por funcionalidad, rutas bajo `/api/v1` y puerto en la variable `PORT` | Cada funcionalidad agrupa sus rutas, modelos y lógica (por ejemplo `health/`), lo que facilita repartir el trabajo por HU. El prefijo versionado coincide con `docs/spec/openapi.yaml`, y `PORT` (8080 por defecto) permite desplegar sin tocar el código. | Aprobado |
| **ADR-011** | 2026-11-30 | Integración continua con GitHub Actions | Cada PR y cada push a `main` compila y ejecuta los tests del backend y de la app (`.github/workflows/`), y guarda el JAR y el APK de debug como artefactos. El despliegue continuo se añadirá cuando se decida dónde alojar el backend. | Aprobado |
| **ADR-012** | 2026-12-01 | Contrato de la API v1 (`docs/spec/openapi.yaml`) para todas las HU | Acordado por los dos miembros antes de las specs para poder trabajar en paralelo. Convenciones: UUID, fechas ISO-8601 en UTC, importes en céntimos, errores RFC 7807 con un `type` por error de negocio, token Bearer con roles CUSTOMER, WORKER y ADMIN, y prefijo `/api/v1` en la URL del servidor. Decisiones de negocio: cualquier trabajador valida entradas de cualquier cine y sesión, desde 30 minutos antes del inicio hasta el final de la película; una sola reserva sin pagar por cliente, reservada todo o nada; el pago repetido devuelve la misma compra y no envía datos de tarjeta; el mapa de asientos usa una cuadrícula con pasillos; el cine más cercano lo calcula la app; el registro no verifica el correo; el aviso previo se guarda solo en el móvil. Cada `/sdd-plan` detalla o corrige las rutas de su funcionalidad. | Aprobado |
| **ADR-013** | 2026-12-01 | Acceso a PostgreSQL con Exposed (DSL), pool de conexiones HikariCP y migraciones con Flyway | El DSL de Exposed se parece al SQL y es fácil de explicar; el pool aguanta muchas peticiones a la vez (RNF-04); las migraciones versionadas mantienen igual la base de datos de los dos miembros. Se descartan JDBC a mano (código repetitivo), un ORM completo (demasiada magia para la defensa) y H2 para tests (no se comporta como PostgreSQL con bloqueos y concurrencia). | Aprobado |
| **ADR-014** | 2026-12-01 | Autenticación con token opaco aleatorio (32 bytes) del que se guarda solo el hash SHA-256 en una tabla `sessions`, con su caducidad; el rol se comprueba en cada ruta | El contrato exige que `logout` invalide el token en el servidor (RF-03). Un JWT obligaría igualmente a consultar la base de datos para revocarlo, así que no aporta nada. Sin rol permitido, `403 /problems/forbidden`. | Aprobado |
| **ADR-015** | 2026-12-01 | Contraseñas con Argon2id (librería Password4j) | Primera opción de OWASP y librería en Java puro, sin dependencias nativas (RNF-05). bcrypt se descarta porque ignora lo que pasa de 72 bytes y el contrato admite contraseñas de hasta 128 caracteres. | Aprobado |
| **ADR-016** | 2026-12-01 | La base de datos garantiza la concurrencia: `UNIQUE (showtime_id, seat_id)` en `booking_seats` y reserva en una sola transacción todo o nada; pago y validación con `UPDATE` condicional | Al reservar, en la misma transacción se borran las reservas caducadas de esos asientos, se cancela la reserva sin pagar anterior del cliente y se insertan los asientos; si otro cliente ganó la carrera, la restricción rechaza el `INSERT` y se responde `409 seats-unavailable`. Un asiento con reserva sin pagar y caducada cuenta como libre, y una tarea periódica borra las caducadas (RF-11). Pago (`... WHERE status = 'PENDING' AND expires_at > now()`) y validación (`... WHERE used_at IS NULL`) solo tienen éxito una vez. Ningún asiento se vende dos veces aunque haya fallos en el código (RNF-03, RF-07, CU-01, CU-02). | Aprobado |
| **ADR-017** | 2026-12-01 | QR con formato `v1.<ticketId>.<firma>`, firmado con HMAC-SHA256 del JDK y comparado en tiempo constante | Un QR alterado se rechaza (`422 ticket-invalid`) sin consultar la base de datos (RNF-05). La clave secreta se lee de una variable de entorno y el prefijo de versión permite cambiarla. | Aprobado |
| **ADR-018** | 2026-12-01 | Correo por SMTP de Gmail con contraseña de aplicación y Jakarta Mail, detrás de una interfaz `EmailSender` con una implementación que solo escribe en el log para desarrollo y tests | Concreta el ADR-006. La API de Gmail exige OAuth y, en modo de pruebas, sus tokens caducan a los 7 días. La contraseña de aplicación requiere la verificación en dos pasos en la cuenta y nunca se sube al repositorio (RNF-10). | Aprobado |
| **ADR-019** | 2026-12-01 | PostgreSQL local con Docker Compose, Testcontainers en los tests, configuración por variables de entorno con `.env.example` y un `Clock` inyectado en los servicios | Los dos miembros usan la misma versión de la base de datos; los tests se ejecutan contra PostgreSQL real, también en la CI; los valores por defecto apuntan al Docker local y los secretos solo se leen del entorno (RNF-10); con el reloj inyectado se prueban los 8 minutos de la reserva y la ventana de 30 minutos del QR sin esperar. | Aprobado |
| **ADR-020** | 2026-12-01 | Errores con el plugin `StatusPages` traducidos a `ProblemDetail` y validación de entrada con `RequestValidation`; inyección de dependencias a mano por constructor | Cumple el estándar de errores de la constitución (§5) desde un único punto. Para el tamaño del backend, una librería de inyección de dependencias solo añadiría otra pieza que explicar. | Aprobado |
| **ADR-021** | 2026-12-01 | Modelo de datos inicial con 11 tablas: `users`, `sessions`, `password_reset_tokens`, `cinemas`, `halls`, `seats`, `movies`, `showtimes`, `bookings`, `booking_seats` y `tickets` | Una compra es una reserva `PAID`, sin tabla `purchases`. Se calculan, no se guardan: el estado del asiento, el fin de la sesión y el QR. Un índice único parcial garantiza una sola reserva `PENDING` por cliente, y `cinemas.time_zone` da el día local del aforo. La cuenta ADMIN se crea al arrancar con `ADMIN_EMAIL` y `ADMIN_PASSWORD` si no existe ninguna. Los datos de prueba van en una carpeta de Flyway que solo se activa en local y en los tests. Cambiar la contraseña cierra todas las sesiones, y los tokens de sesión duran 30 días. | Aprobado |
| **ADR-022** | 2026-12-01 | Flujo de ramas Gitflow: `main` (versiones publicadas con etiqueta `vX.Y.Z`, SemVer), `develop` (integración y rama por defecto), ramas de trabajo desde `develop`, `release/X.Y.Z` y `hotfix/X.Y.Z` | Separa lo entregable de lo que está en desarrollo y deja en el historial cada funcionalidad y cada versión (merge commits, sin squash). `main` y `develop` están protegidas en GitHub: PR obligatorio con una aprobación, sin `push --force` ni borrado, también para administradores. No se exige la CI en verde porque sus workflows solo se lanzan cuando cambia su parte y bloquearían los PR de documentación. La versión entregada será `v1.0.0`. | Aprobado |
| **ADR-023** | 2026-12-02 | Specs separadas por capa: `specs/backend/`, `specs/app/` y `specs/admin/`, cada carpeta con su propia numeración | Los dos miembros trabajan en paralelo, uno en el backend y otro en la app, sin editar los mismos archivos de spec. Cada capa la mantiene quien la tiene asignada. Una HU que toca varias capas tiene una spec en cada una, que citan las mismas HU y se enlazan entre sí; la frontera común es `docs/spec/openapi.yaml`, y sus cambios van en un PR propio aprobado por los dos. Se descartan una sola spec por HU con backend y app (conflictos continuos en `plan.md` y `tasks.md`) y las carpetas por persona (ordenan por autor y no por contenido, y habría que moverlas si se reasigna el trabajo). | Aprobado; la organización de carpetas queda actualizada por el ADR-024 |
| **ADR-024** | 2026-12-02 | Specs por capa y por persona: `specs/backend/<persona>/`, `specs/app/<persona>/` y `specs/admin/<persona>/`, cada persona con su propia numeración | Los dos miembros trabajan en todas las capas y necesitan escribir specs sin editar los archivos del otro. Cada spec vive en la carpeta de quien la trabaja, con `spec.md`, `plan.md` y `tasks.md`; el otro la revisa en el PR. Se mantiene la separación por capa del ADR-023, con la capa de la app en `specs/app/`, y se añaden las carpetas personales que el ADR-023 había descartado. La frontera común sigue siendo `docs/spec/openapi.yaml`, y sus cambios van en un PR propio aprobado por los dos. Cada miembro tiene un `MEMORY.<nombre>.local.md` personal, excluido de Git. | Aprobado |
| **ADR-025** | 2026-12-03 | Librerías de la app: Navigation Compose, `ViewModel` con `StateFlow` y un `UiState` común, Retrofit con kotlinx.serialization, e inyección de dependencias a mano con un `AppContainer`; servidor simulado del contrato con Prism para desarrollar la app sin backend | Son las librerías estándar de Android y las que se ven en la asignatura. Igual que en el backend (ADR-020), una librería de inyección solo añadiría otra pieza que explicar. Prism genera respuestas a partir de `docs/spec/openapi.yaml`, así que la app avanza aunque las rutas del backend aún no estén en `develop`; la URL se cambia en `local.properties` (`api.baseUrl`). La sesión se guarda de momento solo en memoria, detrás de la interfaz `SessionStore`, hasta que se decida el almacenamiento local. | Aprobado |
| **ADR-026** | 2026-12-11 | Panel de administración con Angular 21 y Node 24, con el tema oscuro y los colores de los prototipos de la app: componentes *standalone*, estado con *signals* y sin `zone.js`, Angular Material, formularios reactivos tipados, `HttpClient` con un interceptor funcional y tests con Vitest; proxy de desarrollo (`/api` → `localhost:8080`), sesión en `localStorage` y CI en `.github/workflows/admin.yml` | Delegado por el equipo en el implementador (spec `admin/Joel/001`). Angular 22 exige Node 24.15 o superior; la 21 funciona con el Node instalado y tiene soporte hasta mayo de 2027. Material es la librería oficial y sus componentes cumplen la accesibilidad de RNF-09. Con el proxy el navegador ve un solo origen y el backend no necesita CORS; en producción el panel se servirá desde el mismo origen que la API, cuando se decida el despliegue. La sesión en `localStorage` sobrevive a la recarga; una cookie `HttpOnly` sería más segura frente a XSS, pero obligaría a cambiar el contrato y el backend. | Aprobado |
| **ADR-027** | 2026-12-14 | Despliegue con capa gratuita para la demo: PostgreSQL en Neon, backend en Render (Web Service con Docker, `backend/Dockerfile` y `render.yaml`) y panel en Netlify (`netlify.toml`) | Gratis, sin tarjeta y con HTTPS, que la app exige en release. Netlify reenvía `/api/*` al backend, así que el panel no necesita CORS. Se descarta la base de datos de Render porque la gratuita se borra a los 30 días. Es un entorno de demostración: carga los datos de prueba, el backend se duerme tras 15 minutos sin uso y, como Render gratuito no permite SMTP, los correos van al registro. Guía en `docs/despliegue.md`. | Propuesto |

---

## 3. Topología de Servicios y Contratos
- **App**: Android nativa (Kotlin) con arquitectura MVVM y Jetpack Compose, en `app/`. Red con Retrofit, navegación con Navigation Compose, inyección a mano y servidor simulado con Prism (ADR-025); estructura en `app/AGENTS.md`. Almacenamiento local (sesión y caché sin conexión) por decidir.
- **Backend**: Ktor 3.6.2 con Kotlin 2.4.21 y JDK 25, en `backend/` (ADR-009). Paquetes por funcionalidad, rutas bajo `/api/v1` y puerto en `PORT` (ADR-010). Acceso a datos con Exposed, HikariCP y Flyway (ADR-013); token opaco con sesiones en base de datos (ADR-014); contraseñas con Argon2id (ADR-015); QR firmado con HMAC (ADR-017); errores con `StatusPages` e inyección de dependencias a mano (ADR-020). Despliegue por decidir en equipo.
- **Panel de administración**: Angular 21 con Angular Material (ADR-026), en `admin/`: inicio de sesión del administrador y CRUD de trabajadores sobre `/admin/workers`. En desarrollo usa un proxy hacia el backend; estructura y comandos en `admin/AGENTS.md`.
- **Base de Datos**: PostgreSQL, accesible solo desde el backend. En local con Docker Compose y en los tests con Testcontainers (ADR-019). Concurrencia garantizada por restricciones y transacciones (ADR-016).
- **Correo**: SMTP de Gmail con contraseña de aplicación (ADR-018).
- **Contrato OpenAPI Global**: `docs/spec/openapi.yaml`, v1 completa para todas las HU: 21 rutas agrupadas en health, auth, cinemas, bookings, tickets, staff y admin (ADR-012).
- **Esquema de la base de datos**: migraciones de Flyway en `backend/src/main/resources/db/migration/` (ADR-013), con el modelo del ADR-021.
- **Datos de prueba reales**: `docs/datos-reales/` (script de recogida; los datos generados no se versionan).

---

## 4. MCPs Configurados
- Ninguno configurado en el proyecto todavía.

---

## 5. Registro de Especificaciones y Roadmap SDD
Especificaciones en curso:
- [x] **backend/Joel/001-infraestructura-base**: base técnica del backend (RNF-01, 03, 04, 05, 07, 10; issue #58) — *Fase: Validada y fusionada (PR #64 y #65)*
- [ ] **backend/Joel/002-registro-e-inicio-de-sesion**: registro, inicio y cierre de sesión y perfil (HU-01, HU-03; RF-01, 02, 03; issues #12 y #14) — *Fase: Validada (PR #67 en revisión)*
- [ ] **backend/Joel/003-reserva-de-asientos**: mapa de asientos, reserva todo o nada, cancelación y liberación de reservas caducadas (HU-06; RF-07, RF-11, RNF-03; issues #17 y #22) — *Fase: Validada (PR #68 en revisión, encadenado sobre el #67)*
- [ ] **backend/Joel/004-pago-de-la-reserva**: pago simulado, una entrada por asiento con QR firmado, pago repetido sin duplicados y 410 si caducó (HU-07; RF-08, RNF-03, RNF-05; issue #18) — *Fase: Validada (PR #70 en revisión, encadenado sobre el #68; contrato en el PR #69)*
- [ ] **backend/Joel/005-recuperacion-de-contrasena**: correo de recuperación con la misma respuesta exista o no la cuenta, código de 30 minutos y un solo uso, contraseña nueva que cierra todas las sesiones, envío por Gmail o al registro en desarrollo (HU-12; RF-15, RNF-05; issue #51) — *Fase: Validada (PR #71 en revisión, encadenado sobre el #70)*
- [ ] **backend/Joel/006-cuentas-de-trabajador**: alta de trabajadores con correo de bienvenida, lista, consulta, modificación, baja y reactivación desde el panel (HU-02; RF-16, CP-15; issue #13) — *Fase: Validada (PR #72 en revisión, encadenado sobre el #71)*

Candidatas a spec a partir de las historias de usuario de la memoria (numeración y orden por confirmar):
- [ ] **HU-01**: Registro de cliente (RF-01) — *Fase: Backend validado (spec 002); falta la app*
- [ ] **HU-02**: Cuentas de trabajador creadas por el administrador desde el panel (RF-16) — *Fase: Backend validado (spec 006); falta el panel*
- [ ] **HU-03**: Inicio y cierre de sesión (RF-02, RF-03) — *Fase: Backend validado (spec 002); falta la app*
- [ ] **HU-04**: Consulta y búsqueda en cartelera, también sin sesión (RF-04, RF-05) — *Fase: Pendiente*
- [ ] **HU-05**: Detalle de película y sesiones (RF-06) — *Fase: Pendiente*
- [ ] **HU-06**: Selección y reserva de asientos (RF-07, RF-11, CU-01) — *Fase: Backend validado (spec 003); falta la app*
- [ ] **HU-07**: Pago de la reserva (RF-08, CU-01) — *Fase: Backend validado (spec 004); falta la app*
- [ ] **HU-08**: Mis entradas e historial (RF-09) — *Fase: Pendiente*
- [ ] **HU-09**: Validación de entradas por QR (RF-10, CU-02) — *Fase: Pendiente*
- [ ] **HU-10**: Aviso una hora antes de la película, activable por entrada (RF-12) — *Fase: Pendiente*
- [ ] **HU-11**: Consulta de aforo (RF-14) — *Fase: Pendiente*
- [ ] **HU-12**: Recuperación de contraseña por correo (RF-15) — *Fase: Backend validado (spec 005); falta la app*
- [ ] **HU-13**: Compartir entrada como imagen (RF-17) — *Fase: Pendiente*
- RF-13 (cine más cercano y cambio de cine) no tiene historia propia todavía.

Notas sobre los prototipos: el panel de administración de RF-16 es una página web sencilla y no tiene prototipo; el botón «Acceso de empleado · Demo» del inicio de sesión es provisional, solo para probar durante el desarrollo; el campo de código de trabajador del registro se eliminará; el aviso previo es de 1 hora aunque el prototipo diga 30 minutos.

Fases posibles: Borrador / Gate 1 / Plan / Implementación / Validada.

---

## 6. Reparto y Carpetas de Trabajo

- **Equipo**: Joel Morera Apaza y Alejandro Celis Hernández Delgado. Los dos trabajan en todas las capas; el reparto es por tarea y spec, no por capa.
- **Specs**: cada persona escribe en su carpeta de cada capa (`specs/backend/<persona>/`, `specs/app/<persona>/`, `specs/admin/<persona>/`) y numera sus specs por su cuenta. Nadie edita las specs de la otra persona.
- **Capa de la app**: las specs viven en `specs/app/<persona>/` y el código sigue en `app/`.
- **Memoria personal**: `MEMORY.Alejandro.local.md` y `MEMORY.Joel.local.md`, excluidos de Git por `*.local.md`. `MEMORY.md` sigue siendo el estado global.
- **Contrato**: `docs/spec/openapi.yaml` es la frontera común; sus cambios van en un PR propio aprobado por los dos.
- **Reglas de capa**: `backend/AGENTS.md`, `app/AGENTS.md` y `admin/AGENTS.md`.
- **Detalle de la estructura**: `specs/README.md`.

### Reparto de historias (acordado el 2026-12-03)
Cada persona lleva sus historias de punta a punta (backend, app o panel y tests). Las issues están asignadas en GitHub.
- **Joel**: cuentas y compra. HU-01 Registro (#12), HU-03 Inicio y cierre de sesión (#14), HU-06 Reserva de asientos (#17), HU-07 Pago (#18), HU-12 Recuperación de contraseña (#51) y HU-02 Panel de administración (#13). También diseña en la app el menú de cuenta y las pantallas de inicio de sesión y registro, y termina la spec `backend/Joel/001-infraestructura-base` (#58).
- **Alejandro**: cartelera, entradas y trabajador. Estructura base y navegación de la app (#10), HU-04 Cartelera (#15), RF-13 Cine más cercano (#23), HU-05 Detalle de película (#16), HU-08 Mis entradas (#19), HU-09 Validación por QR (#20), HU-11 Aforo (#50), HU-10 Aviso previo (#21) y HU-13 Compartir entrada (#52).
- **Puntos de unión**: Alejandro deja en la navegación (#10) el sitio de las pantallas de cuenta, inicio de sesión y registro, que hace Joel. Hasta que HU-03 esté en `develop`, la app usa el servidor simulado del contrato (`app/AGENTS.md`). Cada uno revisa los PR del otro para poder defender todo el sistema.
