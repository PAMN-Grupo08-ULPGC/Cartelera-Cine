# Plan técnico app/Alejandro/003: Detalle de película y sesiones

> **Estado**: Gate 2 aprobado (2026-12-10)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado)
> **Issue**: #16
> **Arquitectura**: MVVM, `StateFlow` + estado de pantalla, Retrofit y Navigation
> Compose (ADR-008 y ADR-025), DI manual con `AppContainer` (ADR-020). Sin cambios
> en `docs/spec/openapi.yaml` y sin dependencias nuevas.

## 1. Contrato

No se modifica `docs/spec/openapi.yaml`. Se usa una ruta ya definida:

- `GET /cinemas/{cinemaId}/movies/{movieId}` → `200 MovieDetail`, `401`, `403` y
  `404 ProblemDetail`. Requiere sesión de cliente; el interceptor ya envía el token.
- `MovieDetail` = campos de `MovieSummary` + `synopsis` + `showtimes[]`.
- `ShowtimeSummary` = `id`, `startsAt`, `hallName`, `priceCents`, `isSoldOut`.
- La pantalla de asientos (`GET /showtimes/{showtimeId}/seats`) pertenece a su
  propia spec; aquí solo se navega con `showtimeId`.

## 2. Capa de datos

- **DTO** en `data/remote/dto/CatalogDtos.kt`: `MovieDetail` y `ShowtimeSummary`
  con `@Serializable`, mismos nombres que el JSON y sin tipos opacos.
- **ApiService**: `suspend fun getMovieDetail(cinemaId: String, movieId: String):
  MovieDetail` con `@GET("cinemas/{cinemaId}/movies/{movieId}")` y `@Path`.
- **Cine activo**: se añade a `CatalogRepository` el método de solo lectura
  `suspend fun activeCinema(): Cinema?`, que resuelve el cine guardado o el
  primero disponible. Así la caché sigue encapsulada en la capa de catálogo
  (decisión A del Gate 2).
- **MovieDetailRepository** (`data/detail/`):
  - Depende de `ApiService` y de `CatalogRepository`.
  - `load(movieId)` resuelve el cine activo y pide el detalle al backend; si hay
    red, devuelve `Loaded(movie, cinema)`.
  - Si falla por red, busca esa película en la cartelera guardada del cine activo
    y devuelve `Offline(movieSummary, cinema)`; si no está guardada,
    `Failed(NETWORK)`.
  - `401/403/404` no caen a caché: se devuelven como errores propios para que la
    pantalla navegue o informe.
  - **MovieDetailResult**: `Loaded`, `Offline` y `Failed(error)`, con
    `MovieDetailError { NETWORK, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, UNEXPECTED }`.
  - El mapeo de `HttpException.code()` se hace aquí; el `ApiError` compartido no
    cambia.

## 3. Lógica de presentación

- **MovieDetailUiState**:
  - `status`: `LOADING`, `CONTENT`, `OFFLINE`, `EMPTY`, `ERROR`.
  - `movie: MovieDetail?`, `fallback: MovieSummary?`, `cinema: Cinema?`,
    `days: List<ShowtimeDay>`, `selectedDay`, `error`, `navigateToSeatMap: String?`.
- **Funciones puras y testeables**:
  - Agrupar sesiones por día con `ZoneId.systemDefault()`, ordenadas por `startsAt`.
  - Etiqueta del día: «Hoy», «Mañana» o día de la semana + fecha.
  - Formatear hora en 24 h y precio en euros (`7,50 €`) con formato español.
  - Separar sesiones seleccionables de las agotadas.
- **MovieDetailViewModel**:
  - Recibe `movieId` por `SavedStateHandle` y el repositorio por constructor;
    expone `StateFlow<MovieDetailUiState>`.
  - `init` carga; `retry()` recarga; `onDaySelected(day)` cambia el día visible.
  - `onShowtimeSelected(id)` ignora las agotadas y publica la navegación una sola
    vez; `consumeSeatMapNavigation()` la limpia (evita el doble toque).
  - `Factory` con `viewModelFactory`, `createSavedStateHandle()` y
    `application.container`.
  - Para las etiquetas «Hoy/Mañana» se inyecta un `java.time.Clock` (por defecto,
    el del sistema); en tests se usa uno fijo. `minSdk 28` ya tiene `java.time`.

## 4. Pantalla y navegación

- Nuevo paquete `ui/detail/`: `MovieDetailScreen.kt`, `MovieDetailViewModel.kt`,
  `MovieDetailUiState.kt` y `ShowtimeFormatting.kt`.
- La pantalla dibuja un contenido por estado: carga, detalle, vacío (sin sesiones),
  sin conexión, error y no disponible.
- Cabecera con volver y nombre del cine. Ficha con póster (Coil ya presente, con
  marcador si falla), título, género, duración, clasificación y sinopsis.
- Pestañas por día y tarjetas de sesión con hora, sala y precio; las agotadas se
  ven como «Agotada» y deshabilitadas.
- **Integración autorizada en el Gate 2**: sustituir el `PlaceholderDestination`
  de `AppRoute.MOVIE_DETAIL` en `ui/navigation/AppNavigation.kt` (archivo de la
  spec 001) por `MovieDetailScreen`. No se cambia `AppRoute`, el control de acceso
  por rol ni el resto del mapa de destinos.
- `onShowtimeSelected` navega con `AppRoute.seatMap(showtimeId)`; volver usa
  `popBackStack`.

## 5. Estados, errores y sin conexión

- **Carga**: indicador mientras se consulta el detalle.
- **Éxito**: ficha y sesiones.
- **Vacío**: ficha con «No hay sesiones disponibles».
- **Sin conexión**: datos básicos de la cartelera guardada, aviso y reintentar;
  sin datos guardados, error con reintentar.
- **Error de red**: mensaje con reintentar.
- **`404`**: «Esta película ya no está disponible en este cine» y volver a la
  cartelera.
- **`401`**: navegar al inicio de sesión; **`403`**: navegar al inicio del rol
  (defensivo, pues la ruta ya está restringida al cliente).
- La pantalla nunca se queda en blanco (RNF-07) y no bloquea el hilo principal
  (RNF-02).

## 6. Verificación

- **Unitarias**: decodificación de `MovieDetail` y `ShowtimeSummary`; agrupado y
  orden de sesiones; etiquetas de día con reloj fijo; formato de hora y precio;
  repositorio con éxito, sin conexión, sin caché y `401/403/404`; estados del
  ViewModel, reintento, día seleccionado, sesión agotada que no navega y
  navegación consumida una vez.
- **Interfaz**: carga, contenido, vacío, sin conexión, error con reintento, sesión
  agotada deshabilitada y navegación con el `showtimeId`; accesibilidad (48 dp,
  descripciones, fuente máxima).
- **Casos de prueba de la memoria**: CP-03.
- **Comandos**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug` y
  `.\gradlew.bat connectedAndroidTest` con emulador.
- Mientras la ruta no esté en el backend de `develop`, se prueba con Prism.

## 7. Decisiones del equipo y límites

- Se respetan las decisiones ya tomadas: MVVM, `StateFlow`, Retrofit, Navigation
  Compose, DI manual y Coil. No se añaden librerías.
- Decisión A aprobada en el Gate 2 (2026-12-10): el cine activo se lee con
  `CatalogRepository.activeCinema()` en lugar de inyectar la caché en el detalle.
- No se modifica la API, la base de datos, la sesión de la spec 001 ni las specs
  de Joel.
- La pantalla se integra en `AppNavigation.kt` con la autorización del Gate 2.
