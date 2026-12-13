# Tareas app/Alejandro/006: Consulta de aforo

> **Estado**: Gate 3 aprobado (2026-12-13)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #50 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/50-consulta-de-aforo`, desde `develop` (`dd0cd5c`).

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel ni `docs/memoria/memoria.tex` sin aprobación.
- El contrato no cambia: se usan las rutas ya definidas en
  `docs/spec/openapi.yaml` (versión 1.4.0).
- Los archivos de las specs 001 y 005 solo se tocan en T3.1 y T4.1, con la
  autorización del Gate 2.
- Mientras las rutas no estén en el backend de `develop`, se usan datos de
  prueba que siguen el contrato y Prism.

---

## T3 · App Android

### T3.1 Dependencia de ciclo de vida, DTOs y llamadas a la API
- **Qué**: declarar `androidx.lifecycle:lifecycle-runtime-compose:2.11.0` en
  `gradle/libs.versions.toml` y `app/build.gradle.kts` (decisión 2A del Gate 2).
  Crear `data/remote/dto/OccupancyDtos.kt` con `CinemaShowtime` y `Occupancy`,
  y añadir a `ApiService` las llamadas `getCinemaShowtimes(cinemaId, date)` y
  `getShowtimeOccupancy(showtimeId)`.
- **Hecho**: los DTO se decodifican desde los ejemplos del contrato, las rutas
  y los parámetros coinciden con `docs/spec/openapi.yaml` y `assembleDebug`
  compila con la dependencia nueva.
- **Pruebas**: decodificación de ambos DTO, campos extra ignorados y campo
  obligatorio ausente detectado como incumplimiento del contrato.
- **Dependencia**: ninguna.
- **Límite**: solo la dependencia, los DTO y las dos llamadas.

### T3.2 Repositorio de aforo y `AppContainer`
- **Qué**: `data/occupancy/OccupancyRepository.kt` con `CinemasResult`,
  `ShowtimesResult`, `OccupancyResult` y `OccupancyError` (`NETWORK`,
  `UNAUTHORIZED`, `FORBIDDEN`, `NOT_FOUND`, `UNEXPECTED`). Lee el cine activo
  con `CatalogRepository.activeCinema()` y, si no existe o ya no está en la
  lista, usa el primero de `GET /cinemas`. Sin caché. Registrar el repositorio
  en `AppContainer`.
- **Hecho**: cines con y sin cine activo, lista de sesiones vacía y aforo se
  mapean a sus resultados; `401`, `403`, `404`, red y `5xx` se distinguen;
  `CancellationException` se propaga.
- **Pruebas**: cada caso con `FakeApiService`, cine activo ausente y lista de
  cines vacía.
- **Dependencia**: T3.1.
- **Límite**: sin cambios en `CatalogRepository` ni en el contrato.

### T3.3 Contexto de sesión entre pantallas
- **Qué**: `ui/worker/occupancy/OccupancyContext.kt` con
  `OccupancyContext(movieTitle, cinemaName, hallName, startsAt)` y las funciones
  `saveOccupancyContext()` y `readOccupancyContext()` sobre `SavedStateHandle`,
  con claves propias para las cuatro cadenas.
- **Hecho**: se guarda y se recupera el contexto completo; si falta, se obtiene
  `null` sin excepción.
- **Pruebas**: ida y vuelta del contexto y lectura de un estado vacío; si el
  entorno de test JVM no permite `SavedStateHandle`, se cubre en la prueba
  instrumentada de navegación de T4.1.
- **Dependencia**: ninguna.
- **Límite**: no se cambia todavía la navegación ni las pantallas existentes.

### T3.4 Estado y ViewModel de la consulta general
- **Qué**: `OccupancySessionsUiState` y `OccupancySessionsViewModel` con
  `load()`, `onCinemaSelected`, `onPreviousDay`, `onNextDay`, `retry`,
  `consumeNavigation` y `Factory`. El cine activo queda preseleccionado, el día
  por defecto es hoy y las recargas conservan la lista anterior con
  `isRefreshing`; la lista vacía es `EMPTY`, no un error. `401`/`403` publican
  navegación.
- **Hecho**: se cumplen los escenarios 3 a 7 de la spec a nivel de estado; al
  cambiar de cine se mantiene el día; nunca hay dos cargas de sesiones a la vez.
- **Pruebas**: carga inicial, cambio de cine, día anterior/siguiente, lista
  vacía, errores, `401/403`, conservación de la lista y `retry`.
- **Dependencia**: T3.2 y T3.3.
- **Límite**: sin componentes visuales todavía.

### T3.5 Pantalla de consulta general
- **Qué**: `OccupancySessionsScreen` con barra superior, vuelta atrás, selector
  de cine local (patrón de la cartelera), selector de día con flechas y lista de
  sesiones con película, sala y hora. Estados de carga, contenido, vacío,
  error/red y 404 de cine. Textos en `strings.xml` y accesibilidad RNF-09.
- **Hecho**: se cumplen los escenarios 3 a 7 y la parte de consulta del
  escenario 18; nunca se queda en blanco y cada fila es seleccionable con al
  menos 48 dp.
- **Pruebas**: interfaz con sesiones, cambio de cine y día, lista vacía, error
  con reintento y accesibilidad.
- **Dependencia**: T3.4.
- **Límite**: el callback de selección entrega un `OccupancyContext`; la
  navegación se conecta en T4.1.

### T3.6 Estado, ViewModel y formato del aforo
- **Qué**: `OccupancyUiState`, `OccupancyViewModel` y `OccupancyFormatting.kt`.
  Carga inicial, `refresh` manual, `start`/`stop` del ciclo de 30 s, guardia de
  concurrencia, `remaining = (soldCount - validatedCount).coerceAtLeast(0)`,
  `lastUpdatedAt`, aviso de fallo conservando cifras, `404` que detiene el
  ciclo, `401/403` con navegación y `Factory` con parámetros. Formato de hora de
  sesión, etiqueta de día y hora de actualización con segundos.
- **Hecho**: se cumplen los escenarios 1, 2, 8 a 13, 15 y 16 a nivel de estado;
  no hay dos peticiones simultáneas y el ciclo se detiene y reanuda.
- **Pruebas**: carga, refresco manual, ciclo con reloj falso, parada y
  reanudación, fallo con y sin cifras, `404`, `401/403`, cálculo de «por llegar»
  y formato.
- **Dependencia**: T3.2 y T3.3.
- **Límite**: el intervalo es una constante del ViewModel; no se añaden
  librerías.

### T3.7 Pantalla de aforo
- **Qué**: `OccupancyScreen` con barra superior, actualizar, contexto de la
  sesión, cifras de capacidad, vendidas, validadas y por llegar, hora de la
  última actualización, aviso discreto de fallo, `PullToRefreshBox` para el
  gesto y estados de carga, contenido, `404` y error con reintentar. El
  refresco se enlaza al ciclo de vida con `LifecycleStartEffect` (`ON_START` →
  `start()`, `ON_STOP` → `stop()`). Textos y accesibilidad RNF-09.
- **Hecho**: se cumplen los escenarios 1, 2, 8 a 18 en la interfaz; las cifras
  se distinguen por texto y no solo por color; el botón y el gesto hacen la
  misma actualización.
- **Pruebas**: interfaz de aforo con contexto desde validación y desde la lista,
  cifras, aviso de fallo, actualización manual, `404`, error con reintento y
  accesibilidad.
- **Dependencia**: T3.6.

### T3.8 Pruebas completas y compilación
- **Qué**: completar las pruebas unitarias y de interfaz y comprobar las
  pantallas con datos del contrato.
- **Hecho**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug`,
  `.\gradlew.bat assembleDebugAndroidTest` y
  `.\gradlew.bat connectedAndroidTest` pasan con el AVD `Pixel_10`.
- **Pruebas**: los comandos anteriores con el script de `%TEMP%` para evitar los
  bloqueos de OneDrive.
- **Dependencia**: T3.1 a T3.7.
- **Límite**: si las rutas no están en el backend de `develop`, se usa Prism
  para las respuestas y una API falsa para las pantallas de trabajador.

---

## T4 · Integración

### T4.1 Integrar consulta y aforo en la navegación
- **Qué**:
  - `AppRoute`: añadir `WORKER_OCCUPANCY = "worker/occupancy"` y
    `workerOccupancy()`; mantener `OCCUPANCY = "worker/occupancy/{showtimeId}"`.
  - `NavigationAccess`: añadir la ruta nueva a la condición de rol `WORKER`.
  - `AppNavigation`: conectar `WORKER_SCAN` → `WORKER_OCCUPANCY`, sustituir el
    placeholder de aforo, leer el contexto del `previousBackStackEntry` y
    guardarlo al navegar desde la validación y desde la lista.
  - `WorkerScanScreen`: añadir el botón «Aforo» con `onAforo` (decisión 3A).
  - `ValidationResultScreen`: cambiar el callback a `(TicketValidation) -> Unit`
    para entregar el contexto (decisión 1A).
- **Hecho**: el trabajador entra al aforo desde el escaneo y desde el resultado
  de validación, la consulta abre el detalle de una sesión y la vuelta atrás
  funciona; cliente e invitado siguen bloqueados; el resto de destinos y las
  pruebas existentes no cambian.
- **Pruebas**: navegación trabajador → consulta → detalle, resultado → detalle,
  bloqueo de cliente e invitado y suite existente.
- **Dependencia**: T3.1 a T3.7.
- **Límite**: solo esos archivos y los cambios mínimos autorizados en las specs
  001 y 005.

### T4.2 Verificación manual y casos de prueba
- **Qué**: comprobar con Prism las respuestas de `GET /cinemas`,
  `GET /cinemas/{cinemaId}/showtimes` y `GET /showtimeId/occupancy`, recorrer la
  consulta y el aforo en el AVD `Pixel_10` y revisar los estados de error y la
  accesibilidad. Anotar los resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: los recorridos funcionan con los datos del contrato y los
  resultados quedan anotados. Se propone `CP-16` para la tabla de la memoria
  (aforo, validación y actualización de validadas), pendiente de acuerdo con
  Joel.
- **Pruebas**: `connectedAndroidTest` en el AVD y prueba manual con Prism.
- **Límite**: el login simulado devuelve un cliente; el recorrido manual de las
  pantallas de trabajador se cubre con los tests instrumentados y se repetirá
  con el backend real y una cuenta de trabajador. No se modifica
  `docs/memoria/memoria.tex` sin aprobación.
