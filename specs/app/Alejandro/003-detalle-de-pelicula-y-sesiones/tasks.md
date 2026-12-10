# Tareas app/Alejandro/003: Detalle de película y sesiones

> **Estado**: Gate 3 aprobado (2026-12-10)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #16 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/16-detalle-de-pelicula-y-sesiones`, desde `develop`.

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel ni `docs/spec/openapi.yaml`. Los archivos de la
  spec 001 solo se tocan en T4.1, con la autorización del Gate 2.

---

## T3 · App Android

### T3.1 DTO y llamada del detalle
- **Qué**: `MovieDetail` y `ShowtimeSummary` en `data/remote/dto/CatalogDtos.kt`
  según el contrato, y `getMovieDetail(cinemaId, movieId)` en `ApiService`.
- **Hecho**: los DTO se decodifican desde los ejemplos del contrato y la ruta
  coincide con `docs/spec/openapi.yaml`.
- **Pruebas**: decodificación de `MovieDetail` con sesiones; campos extra
  ignorados; campo obligatorio ausente detectado como incumplimiento del contrato.
- **Dependencia**: ninguna.

### T3.2 Cine activo y repositorio del detalle
- **Qué**: `CatalogRepository.activeCinema()` (solo lectura) y
  `MovieDetailRepository` con `MovieDetailResult` y `MovieDetailError`.
- **Hecho**: con red devuelve el detalle; sin conexión usa la película de la
  cartelera guardada del cine activo; sin datos guardados informa de error;
  `401/403/404` no caen a caché.
- **Pruebas**: éxito, sin conexión con y sin caché, `401`, `403`, `404`, error
  inesperado y ausencia de cine activo.
- **Límite**: el cambio en `CatalogRepository` está autorizado por la decisión A
  del Gate 2.

### T3.3 Formateo y agrupado de sesiones
- **Qué**: funciones puras en `ui/detail/ShowtimeFormatting.kt`: agrupar por día,
  ordenar, etiquetar «Hoy/Mañana/día + fecha», hora en 24 h, precio en euros y
  separar agotadas.
- **Hecho**: con un reloj fijo se obtienen los días y horas esperados; el cambio
  de día y de mes no rompe el agrupado.
- **Pruebas**: varios días, sesiones desordenadas, sesión a medianoche, precio 0,
  precio con céntimos, todas agotadas y zona horaria del sistema.
- **Dependencia**: T3.1.

### T3.4 Estado y ViewModel del detalle
- **Qué**: `MovieDetailUiState` y `MovieDetailViewModel` con `SavedStateHandle`,
  `retry`, selección de día, bloqueo de agotadas y navegación de un solo uso.
- **Hecho**: se cumplen los escenarios 1 a 5 y 7 a 10 de la spec; reintentar
  recarga; una sesión agotada no navega; la navegación se consume una vez.
- **Pruebas**: carga, éxito, vacío, sin conexión, error y reintento; `401/403/404`;
  cambio de día; doble toque; película con todas las sesiones agotadas.
- **Dependencia**: T3.2 y T3.3.

### T3.5 Pantalla de detalle
- **Qué**: `MovieDetailScreen` con cabecera (volver y cine), ficha, póster con
  Coil y marcador, pestañas por día, tarjetas de sesión y estados de
  carga/vacío/sin conexión/error/no disponible; accesibilidad de RNF-09.
- **Hecho**: cada estado dibuja su contenido; las agotadas se ven y se anuncian
  como tales; controles de 48 dp y texto legible con la fuente máxima.
- **Pruebas**: contenido, vacío, sin conexión, error con reintentar, sesión
  agotada deshabilitada y callback de navegación.
- **Dependencia**: T3.4.

### T3.6 Pruebas y compilación
- **Qué**: completar las pruebas unitarias y de interfaz y comprobar la pantalla
  con Prism.
- **Hecho**: `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` pasan desde la
  raíz.
- **Límite**: si la ruta no está en el backend de `develop`, se usa Prism.

---

## T4 · Integración

### T4.1 Integrar el detalle en la navegación
- **Qué**: sustituir el `PlaceholderDestination` de `AppRoute.MOVIE_DETAIL` en
  `ui/navigation/AppNavigation.kt` por `MovieDetailScreen`, con
  `onShowtimeSelected` → `AppRoute.seatMap(showtimeId)` y volver con
  `popBackStack`.
- **Hecho**: la película abre el detalle real; el invitado sigue pasando por el
  inicio de sesión (spec 001); la sesión elegida abre la ruta de asientos; el
  resto de destinos y el control por rol no cambian.
- **Pruebas**: apertura del detalle, invitado → inicio de sesión, navegación a
  asientos y conservación de los destinos de cliente y trabajador.
- **Límite**: solo esa sustitución, autorizada en el Gate 2.

### T4.2 Verificación con Prism y backend real
- **Qué**: comprobar CP-03 y los escenarios de carga, vacío, error y sin conexión
  con Prism y modo avión; con el backend real cuando la ruta esté en `develop`.
- **Hecho**: los casos se cumplen y los resultados quedan anotados en
  `MEMORY.Alejandro.local.md` para actualizar la tabla de la memoria cuando se
  apruebe.
- **Pruebas**: `connectedAndroidTest` con emulador y prueba manual de CP-03.
- **Límite**: la tabla CP de `docs/memoria/memoria.tex` no se modifica sin
  aprobación.
