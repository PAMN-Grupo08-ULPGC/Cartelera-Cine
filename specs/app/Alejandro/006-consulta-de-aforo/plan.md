# Plan técnico app/Alejandro/006: Consulta de aforo

> **Estado**: Gate 2 aprobado (2026-12-12)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-12)
> **Issue**: #50
> **Arquitectura**: MVVM con `StateFlow`, Retrofit, Navigation Compose y DI manual con `AppContainer` (ADR-008 y ADR-025). Sin librerías nuevas de terceros y sin cambios en `docs/spec/openapi.yaml` (sigue en la versión 1.4.0). Una dependencia AndroidX ya presente de forma transitiva se declara de forma explícita para el refresco ligado al ciclo de vida (§8, decisión 2).

## 1. Contrato

No se añade ni modifica ninguna ruta, DTO ni código de estado. Se usan las rutas ya acordadas:

- `GET /cinemas` → `List<Cinema>` (`id`, `name`, `address`, `latitude`, `longitude`).
- `GET /cinemas/{cinemaId}/showtimes?date=YYYY-MM-DD` → `List<CinemaShowtime>` (`id`, `movieTitle`, `hallName`, `startsAt`); lista vacía si no hay sesiones. `400`, `401`, `403` y `404` con `ProblemDetail`.
- `GET /showtimes/{showtimeId}/occupancy` → `Occupancy` (`showtimeId`, `capacity`, `soldCount`, `validatedCount`). `401`, `403` y `404` con `ProblemDetail`.

`Occupancy` no incluye película, cine, sala ni hora. El contexto se reutiliza del resultado de la validación o de la lista de sesiones (spec §4 y decisión 1 del Gate 1). Si en el futuro se quiere que lo devuelva el servidor, el cambio del contrato se propone en un PR aparte y lo aprueban los dos miembros.

## 2. Capa de datos

- **DTO** en `data/remote/dto/OccupancyDtos.kt`, con `@Serializable` y los nombres del contrato:
  - `CinemaShowtime(id: String, movieTitle: String, hallName: String, startsAt: String)`.
  - `Occupancy(showtimeId: String, capacity: Int, soldCount: Int, validatedCount: Int)`.
- **`ApiService`**:
  - `@GET("cinemas/{cinemaId}/showtimes") suspend fun getCinemaShowtimes(@Path("cinemaId") cinemaId: String, @Query("date") date: String? = null): List<CinemaShowtime>`.
  - `@GET("showtimes/{showtimeId}/occupancy") suspend fun getShowtimeOccupancy(@Path("showtimeId") showtimeId: String): Occupancy`.
- **`data/occupancy/OccupancyRepository.kt`**:
  - Depende de `ApiService` y de `CatalogRepository` (para el cine activo guardado).
  - `suspend fun cinemas(): CinemasResult`:
    - Lee el cine activo con `CatalogRepository.activeCinema()`.
    - Pide `GET /cinemas`; si no hay cine activo o ya no está en la lista, usa el primero.
    - `CinemasResult.Loaded(cinemas, selected)` o `CinemasResult.Failed(error)`; sin cines es `Failed(NOT_FOUND)`.
  - `suspend fun showtimes(cinemaId: String, date: LocalDate): ShowtimesResult`:
    - `Loaded(showtimes)` (incluida la lista vacía) o `Failed(error)`.
  - `suspend fun occupancy(showtimeId: String): OccupancyResult`:
    - `Loaded(occupancy)` o `Failed(error)`.
  - **Mapeo de errores** común: `IOException` → `NETWORK`; `401` → `UNAUTHORIZED`; `403` → `FORBIDDEN`; `404` → `NOT_FOUND`; `400`, `5xx` y el resto → `UNEXPECTED`. Se propaga `CancellationException`.
  - **Sin caché**: la pantalla no funciona sin conexión; HU-11 pide aviso y reintentar.
- **`AppContainer`**: nuevo `occupancyRepository = OccupancyRepository(apiService, catalogRepository)`.

## 3. Contexto entre pantallas

El aforo necesita el contexto que no viene en `Occupancy`. Se pasa sin cambiar el contrato ni añadir un almacén global:

- **`ui/worker/occupancy/OccupancyContext.kt`**:
  - `data class OccupancyContext(movieTitle, cinemaName, hallName, startsAt)`.
  - Claves propias en `SavedStateHandle` para guardar y leer las cuatro cadenas (`saveOccupancyContext()` y `readOccupancyContext()`).
- **Desde el resultado de validación**: `ValidationResultScreen` amplía su callback a `onAforo: (TicketValidation) -> Unit` (solo cambia la firma y la llamada del botón; el comportamiento es el mismo). `AppNavigation` construye el `OccupancyContext` con `movieTitle`, `cinemaName`, `hallName` y `startsAt`, lo guarda en el `SavedStateHandle` de la entrada actual y navega a `AppRoute.occupancy(showtimeId)`.
- **Desde la consulta general**: la pantalla de sesiones construye el `OccupancyContext` con la sesión elegida y el nombre del cine seleccionado; `AppNavigation` lo guarda igual y navega.
- **Lectura**: el destino `OCCUPANCY` lee el contexto del `previousBackStackEntry.savedStateHandle` (mismo patrón que `MOVIE_TITLE_KEY` en la spec 003). Si faltara (por ejemplo, una entrada directa a la ruta), la pantalla muestra las cifras sin cabecera de contexto y no se rompe.
- No se usa un `Bundle` ni un almacén nuevo: cuatro cadenas en `SavedStateHandle`, que sobrevive a la rotación y al proceso.

## 4. Lógica de presentación

### 4.1 Consulta general de sesiones

- **`OccupancySessionsUiState`**:
  - `status`: `LOADING`, `CONTENT`, `EMPTY` o `ERROR`.
  - `cinemas: List<Cinema>`, `selectedCinema: Cinema?`.
  - `selectedDate: LocalDate`, `today: LocalDate`, `zone: ZoneId`.
  - `sessions: List<CinemaShowtime>`, `isRefreshing: Boolean`.
  - `error: OccupancyError?` (`NETWORK`, `NOT_FOUND`, `UNEXPECTED`).
  - `navigation: SessionsNavigation?` (`LOGIN`, `ROLE_HOME`), consumido una sola vez.
- **`OccupancySessionsViewModel`**:
  - `load()`: pide cines y sesiones del cine activo para hoy.
  - `onCinemaSelected(cinemaId)`: mantiene el día y recarga las sesiones; no repite `GET /cinemas`.
  - `onPreviousDay()` / `onNextDay()`: mueve un día y recarga.
  - `retry()`: repite la última carga fallida.
  - `consumeNavigation()`.
  - En las recargas conserva la lista anterior y marca `isRefreshing`; solo muestra `LOADING` en la primera carga. Si la respuesta es vacía, `EMPTY` (no es error).
  - `401`/`403` publican navegación y no dejan la pantalla en error.
  - `Factory` con `viewModelFactory` y `application.container`.

### 4.2 Aforo de una sesión

- **`OccupancyUiState`**:
  - `context: OccupancyContext?`.
  - `status`: `LOADING`, `CONTENT`, `NOT_FOUND` o `ERROR`.
  - `capacity`, `soldCount`, `validatedCount` y `remaining` (calculado como `(soldCount - validatedCount).coerceAtLeast(0)`).
  - `lastUpdatedAt: Instant?`.
  - `isRefreshing: Boolean` y `refreshWarning: Boolean`.
  - `error: OccupancyError?`.
  - `navigation: OccupancyNavigation?` (`LOGIN`, `ROLE_HOME`).
- **`OccupancyViewModel(repository, showtimeId, context, now: () -> Instant = Instant::now)`**:
  - `start()`: si no hay petición en curso, actualiza de inmediato y arranca el ciclo de 30 s. Se llama al entrar en `ON_START`.
  - `stop()`: cancela el ciclo y espera; se llama en `ON_STOP`. Al volver a `ON_START`, actualiza de inmediato y reanuda.
  - `refresh()`: manual; si ya hay una petición en curso, no lanza otra y la indica como en curso.
  - `retry()`: reintenta tras un error inicial o un `404`.
  - **Concurrencia**: un único `Job` de petición; si está activo, se ignora cualquier nuevo intento. El ciclo automático salta el turno si hay una petición en curso.
  - **Éxito**: actualiza las cifras, `lastUpdatedAt = now()` y limpia el aviso.
  - **Fallo con cifras previas**: conserva las cifras y su hora, marca `refreshWarning` y sigue con el ciclo.
  - **Fallo sin cifras previas**: `ERROR` con reintentar.
  - **`404`**: pasa a `NOT_FOUND`, detiene el ciclo y no sigue reintentando.
  - **`401`/`403`**: publica navegación y detiene el ciclo.
  - `onCleared()` cancela el ciclo y la petición.
  - `Factory` con parámetros (`showtimeId`, `context`) y `application.container`.
  - El intervalo de 30 s vive en una constante del ViewModel (fácil de probar con un planificador falso).

### 4.3 Formato

- **`OccupancyFormatting.kt`** (funciones puras):
  - Hora de la sesión con `startsAt` y la zona del dispositivo (mismo formato que el resto de la app).
  - Etiqueta del día: «Hoy», «Mañana» o día de la semana con fecha.
  - Hora de la última actualización con minutos y segundos (`HH:mm:ss`).
  - Porcentaje de ocupación no se muestra: la spec pide cifras, no un porcentaje.

## 5. Pantallas y navegación

- Nuevo paquete `ui/worker/occupancy/`:
  - `OccupancySessionsScreen.kt`, `OccupancySessionsViewModel.kt`, `OccupancySessionsUiState.kt`.
  - `OccupancyScreen.kt`, `OccupancyViewModel.kt`, `OccupancyUiState.kt`.
  - `OccupancyContext.kt` y `OccupancyFormatting.kt`.
- **Rutas** en `AppRoute.kt`:
  - `WORKER_OCCUPANCY = "worker/occupancy"` (consulta general) y `fun workerOccupancy()`.
  - Se mantiene `OCCUPANCY = "worker/occupancy/{showtimeId}"` para el detalle.
- **`NavigationAccess.kt`**: `route == AppRoute.WORKER_OCCUPANCY` se añade a la condición de trabajador, junto a `WORKER_SCAN`, `VALIDATION_RESULT` y `hasPathArgument(OCCUPANCY)`. El control por rol no cambia.
- **`AppNavigation.kt`**:
  - `WORKER_SCAN` recibe `onAforo = { navigateTo(AppRoute.WORKER_OCCUPANCY) }`.
  - `WORKER_OCCUPANCY` abre `OccupancySessionsScreen` con vuelta atrás, selección de sesión (`OccupancyContext`), inicio de sesión y rol.
  - `OCCUPANCY` lee el contexto del `previousBackStackEntry` y abre `OccupancyScreen` con su ViewModel.
  - Se sustituye el `PlaceholderDestination("Aforo")`.
- **`WorkerScanScreen.kt`**: nueva acción «Aforo» (botón con icono y texto) que llama a `onAforo`. Es un cambio mínimo y autorizado en el Gate 2; no cambia el escaneo ni el permiso de cámara. Se añade su texto a `strings.xml`.
- **Pantalla de consulta**:
  - Barra superior con «Aforo» y vuelta atrás.
  - Selector de cine (mismo patrón visual que el de la cartelera) y selector de día con flechas anterior/siguiente y etiqueta.
  - Lista de sesiones con película, sala y hora; cada fila es seleccionable y mide al menos 48 dp.
  - Estados de carga, contenido, vacío («No hay sesiones este día»), error/red con reintentar y 404 de cine.
- **Pantalla de aforo**:
  - Barra superior con «Aforo», vuelta atrás y acción de actualizar (icono con descripción).
  - Cabecera con película, cine, sala y hora de la sesión (si hay contexto).
  - Cifras grandes y etiquetadas: capacidad, vendidas, validadas y por llegar.
  - Hora de la última actualización, aviso discreto de fallo (`refreshWarning`) y estado de actualización en curso.
  - `PullToRefreshBox` de Material 3 para el gesto de tirar para actualizar; el botón de la barra hace la misma acción.
  - Estados de carga, contenido, `404` y error/red con reintentar.
- El refresco se enlaza al ciclo de vida de la pantalla: `ON_START` → `start()`, `ON_STOP` → `stop()` (decisión 2 del Gate 2). Al salir del destino, `onCleared()` cancela todo.

## 6. Estados y errores

| Situación | Consulta de sesiones | Aforo |
| :--- | :--- | :--- |
| Carga inicial | Indicador de carga. | Indicador de carga. |
| `200` con datos | Lista ordenada por hora. | Cifras y hora de actualización. |
| `200` con lista vacía | «No hay sesiones este día», no es error. | No aplica. |
| `401` | Navega al inicio de sesión. | Navega al inicio de sesión. |
| `403` | Navega al inicio del rol. | Navega al inicio del rol. |
| `404` | «Cine no disponible» y elegir otro. | «Sesión no encontrada», vuelta atrás y fin del refresco. |
| Red / `5xx` | Error con reintentar. | Error con reintentar si no hay cifras; si las hay, aviso discreto y reintento automático. |
| Fallo durante el refresco | No aplica (no hay refresco automático). | Conserva cifras y hora, aviso discreto y siguiente ciclo. |

- Nunca se deja la pantalla en blanco (RNF-07) y la red no bloquea el hilo principal (RNF-02).
- Accesibilidad (RNF-09): descripciones de contenido en cifras, acciones y avisos; aviso de fallo anunciado; 48 dp; contraste; texto legible con la fuente máxima.

## 7. Verificación

- **Unitarias**:
  - DTOs: decodificación de `CinemaShowtime` y `Occupancy` desde los ejemplos del contrato; campos extra ignorados.
  - Repositorio: cines con y sin cine activo, lista vacía de sesiones, `200`, `401`, `403`, `404`, red y `5xx`.
  - Consulta de sesiones: carga inicial, cambio de cine (mantiene el día), día anterior/siguiente, lista vacía, errores, `401/403` y conservación de la lista al recargar.
  - Aforo: carga, cálculo de «por llegar» (incluido el 0 si es negativo), refresco manual, guardia de concurrencia, ciclo automático de 30 s con `advanceTimeBy`, parada y reanudación, fallo con y sin cifras, `404` que detiene el ciclo, `401/403` y `lastUpdatedAt`.
  - Formato de horas, etiquetas de día y hora de actualización.
  - Contexto en `SavedStateHandle` (si el entorno de test lo permite; si no, se cubre en la prueba instrumentada de navegación).
- **Interfaz** (`androidTest`):
  - Consulta con sesiones, cambio de cine y día, lista vacía y error con reintento.
  - Aforo con contexto desde validación y desde sesiones, cifras, aviso de fallo, botón de actualizar y accesibilidad.
  - Acceso: cliente e invitado bloqueados; trabajador llega al aforo.
- **Manual**: con Prism se comprueban las respuestas de las rutas del contrato. El login simulado devuelve siempre un cliente, así que el recorrido manual completo de las pantallas de trabajador queda cubierto por los tests instrumentados con API falsa y se repetirá con el backend real y una cuenta de trabajador cuando las rutas estén en `develop`.
- **Comandos**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug` y `.\gradlew.bat connectedAndroidTest` con el AVD `Pixel_10`, usando el script de `%TEMP%` para evitar los bloqueos de OneDrive.

## 8. Decisiones que necesitan aprobación (Gate 2)

1. **Cómo se pasa el contexto de la sesión al aforo**:
   - **Opción A (recomendada)**: cambiar el callback de `ValidationResultScreen` a `(TicketValidation) -> Unit` y guardar las cuatro cadenas del contexto en el `SavedStateHandle` de la entrada de origen; el aforo las lee de la entrada anterior. Sin almacén global, sobrevive a rotación y proceso, y sigue el patrón de `MOVIE_TITLE_KEY` de la spec 003. Toca mínimamente la pantalla de la spec 005 (solo la firma del callback y la llamada del botón).
   - **Opción B**: un `OccupancyContextStore` en `AppContainer`, como `CheckoutStore`. Es fácil de probar, pero es estado global que hay que limpiar y se pierde al cerrar la app.
   - **Opción C**: pasar el contexto como parámetros de la ruta. Evita tocar la spec 005, pero llena la URL de texto libre y complica el escapado de títulos.

2. **Dependencia para el refresco ligado al ciclo de vida**:
   - **Opción A (recomendada)**: declarar `androidx.lifecycle:lifecycle-runtime-compose:2.11.0` (ya está en el grafo por otras dependencias) y usar `LifecycleStartEffect` para `start()`/`stop()`. Es una dependencia AndroidX oficial, no de terceros, y deja el ciclo de vida explícito.
   - **Opción B**: no declarar nada y usar `DisposableEffect` con un `LifecycleEventObserver`. Evita tocar Gradle, pero requiere más código manual y depender de `LocalLifecycleOwner`.

3. **Sitio del botón «Aforo» en la pantalla de escaneo**:
   - **Opción A (recomendada)**: botón con icono y texto en la esquina superior derecha, sobre la vista de la cámara, con 48 dp y descripción de contenido. No tapa la instrucción central ni la zona de lectura del QR.
   - **Opción B**: barra inferior con el botón «Aforo». Más visible, pero ocupa la parte baja de la vista de la cámara.
   - **Opción C**: barra superior con título y acción. Más ordenada, pero añade una barra sobre la cámara y cambia más la pantalla de la spec 005.

4. **Selector de cine**:
   - **Opción A (recomendada)**: un selector local en la pantalla de consulta con el mismo patrón visual que el de la cartelera. No se toca la spec 002, que ya está terminada.
   - **Opción B**: extraer el `CinemaSelector` de la cartelera a un componente compartido y reutilizarlo. Evita duplicar unas 30 líneas, pero reabre código de una spec cerrada.

5. **Cambio de cine o de día en la consulta**: se conserva la lista anterior con un indicador fino de recarga en lugar de vaciar la pantalla; solo la primera carga muestra el estado de carga completo. Se elige así para no parpadear al cambiar de día o de cine. No requiere cambios en el contrato.
