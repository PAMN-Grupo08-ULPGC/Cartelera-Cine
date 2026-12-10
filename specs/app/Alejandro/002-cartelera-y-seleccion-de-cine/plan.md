# Plan técnico app/Alejandro/002: Cartelera y selección de cine

> **Estado**: Gate 2 aprobado (2026-12-09)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado)
> **Issues**: #15 y #23
> **Arquitectura**: MVVM, `StateFlow` + `UiState`, Retrofit y Navigation Compose
> (ADR-008 y ADR-025). Sin cambios en `docs/spec/openapi.yaml`.
> **Decisiones del equipo**: caché en fichero JSON interno, ubicación con
> `LocationManager` y pósteres con Coil (2026-12-09; ADR compartido pendiente,
> ver §8).

## 1. Contrato

No se modifica `docs/spec/openapi.yaml`. Se usan rutas ya definidas:

- `GET /cinemas` → `Cinema[]` (`id`, `name`, `address`, `latitude`, `longitude`),
  sin autenticación.
- `GET /cinemas/{cinemaId}/movies` → `MovieSummary[]` (`id`, `title`, `genre`,
  `durationMinutes`, `ageRating`, `posterUrl`), sin autenticación.
- La búsqueda y el filtro por género no viajan al backend: se aplican en la app.
- El detalle (`/cinemas/{cinemaId}/movies/{movieId}`) pertenece a la spec 003.

## 2. Capa de datos

- **DTO**: `data/remote/dto/CatalogDtos.kt` con `Cinema` y `MovieSummary`, campos
  idénticos al contrato y `@Serializable`.
- **ApiService**: `suspend fun getCinemas(): List<Cinema>` y
  `suspend fun getMoviesByCinema(cinemaId: String): List<MovieSummary>`.
- **CatalogRepository**: coordina red y caché y expone un resultado con origen de
  los datos (red o guardados). No conoce Compose ni el permiso de ubicación.
- **CatalogCache** (interfaz): guarda la última cartelera con su cine y la lista
  de cines. La implementación guarda un fichero JSON en el almacenamiento interno
  de la app (`filesDir`) con `kotlinx.serialization`, que ya está en el proyecto;
  así la caché sobrevive a cerrar la app sin añadir dependencias. En tests se usa
  un doble en memoria.
- **Cine seleccionado**: se guarda como parte de la caché y se expone desde el
  repositorio; así el detalle de la spec 003 podrá conocerlo sin cambiar la ruta
  `movie/{movieId}` de la spec 001.
- **Caché descartada**: si el cine de la cartelera guardada ya no está en la
  lista de cines, se descarta esa cartelera y se pide elegir otro cine (decisión
  9 de la spec).

## 3. Ubicación

- **LocationProvider** (interfaz): devuelve la posición actual o un fallo
  (permiso denegado, ubicación desactivada, tiempo agotado). La implementación
  usa `LocationManager` del sistema a través de `androidx.core`, sin Google Play
  Services; el permiso se declara en el manifiesto y se pide con el diálogo
  estándar de Android.
- **Selección del cine más cercano**: función pura con fórmula de distancia
  haversine, independiente de Android, para poder probarla con coordenadas fijas.
- **Precedencia** (spec, decisiones 2 a 5):
  1. Cine elegido manualmente y guardado.
  2. Si no hay elección guardada y hay ubicación: el más cercano.
  3. Si no hay ubicación: el primero de la lista, con el selector visible.
- **Permiso**: se pide la primera vez que hace falta; si se deniega, no se vuelve
  a insistir y se aplica el paso 3.

## 4. Lógica de presentación

- **CatalogUiState**: cine seleccionado, lista de cines, búsqueda escrita, género
  elegido, lista filtrada, aviso de datos guardados y estado de contenido
  (`Loading`, `Success`, `Empty`, `Error`).
- **CatalogViewModel**: recibe `CatalogRepository`, `CatalogCache`,
  `LocationProvider` y el almacén del cine seleccionado por constructor; expone
  `StateFlow<CatalogUiState>` y lanza las cargas en `viewModelScope`.
- **Funciones puras y testeables**:
  - Normalizar texto (minúsculas y sin tildes) para buscar por título.
  - Combinar texto y género (todas las condiciones deben cumplirse).
  - Obtener los géneros presentes en la cartelera cargada.
  - Limpiar búsqueda y género al cambiar de cine.
- **Flujos**:
  - Abrir: resolver cine según §3 y cargar cartelera.
  - Cambiar cine: limpiar filtros, mostrar carga y recargar.
  - Escribir o elegir género: filtrar en memoria, sin llamada de red.
  - Reintentar o recuperar conexión: recargar y quitar el aviso de caché.

## 5. Pantalla y navegación

- Nuevo paquete `ui/catalog/` con `CatalogScreen.kt` y `CatalogViewModel.kt`,
  siguiendo el patrón descrito en `app/AGENTS.md`.
- `CatalogScreen` dibuja un contenido por estado: carga, cartelera, cartelera
  vacía, sin coincidencias, datos guardados con aviso y error con reintentar.
- Cada película se muestra en una tarjeta con póster, título, género, duración y
  clasificación. Los pósteres se cargan con Coil desde `posterUrl`, con descripción
  de contenido y un marcador mientras cargan o si fallan.
- Mantener `AppRoute.CATALOG` sin cambios para no alterar el mapa de destinos.
- **Autorizado en el Gate 2**: sustituir el `PlaceholderDestination` de
  `AppRoute.CATALOG` en `ui/navigation/AppNavigation.kt` (archivo de la spec 001)
  por `CatalogScreen`. El cambio se limita a esa sustitución y no altera el resto
  del mapa de destinos ni el control de acceso por rol.
- Al seleccionar una película se navega con `AppRoute.movieDetail(movieId)`; el
  cine activo se toma del repositorio, no de un objeto completo en la ruta.
- El flujo de invitado que selecciona una película ya lo resuelve la spec 001
  (escenario 3): esta pantalla solo emite la navegación.

## 6. Estados, errores y sin conexión

- **Carga**: indicador mientras se consultan cines y cartelera.
- **Éxito**: cartelera del cine con selector y filtros.
- **Vacío**: mensaje propio cuando el cine no tiene sesiones futuras.
- **Sin coincidencias**: «No hay películas que coincidan», con acción de limpiar.
- **Guardado**: última cartelera con aviso de que son datos sin conexión, e
  indicación del cine al que pertenecen.
- **Error**: sin caché ni conexión, mensaje con reintentar.
- **Fallo con caché**: se conserva lo mostrado, se avisa y se ofrece reintentar.
- La pantalla nunca se queda en blanco (RNF-07) y no bloquea el hilo principal
  (RNF-02).

## 7. Verificación

- **Unitarias**: normalización de títulos, combinación de filtros, géneros
  derivados, cine más cercano con coordenadas fijas, precedencia de cine,
  escritura y lectura de la caché JSON y transiciones de estado con repositorio,
  caché y ubicación falsos (red, caché, error y reintento).
- **Interfaz**: selector de cine, aviso de datos guardados, mensajes de vacío y
  sin coincidencias, y accesibilidad (48 dp, descripciones, fuente máxima).
- **Casos de prueba de la memoria**: CP-03, CP-04 y CP-12.
- **Comandos**: `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` desde la raíz.
- Mientras las rutas no estén en el backend de `develop`, se prueba con Prism
  según `app/AGENTS.md`.

## 8. Decisiones del equipo y límites

- **Decisiones tomadas el 2026-12-09**:
  - Caché local en un fichero JSON del almacenamiento interno con
    `kotlinx.serialization` (sin dependencias nuevas).
  - Ubicación con `LocationManager` del sistema, sin Google Play Services.
  - Pósteres con Coil para Compose (única dependencia nueva).
- Queda pendiente el ADR compartido en `MEMORY.md`, que se sube cuando Joel
  confirme las tres decisiones; mientras tanto se registran en este plan y en
  `MEMORY.Alejandro.local.md`.
- No se modifica la API, la base de datos, la sesión de la spec 001 ni las specs
  de Joel.
- La pantalla real se integra en `AppNavigation.kt` con la autorización del Gate 2
  (§5).
- La spec 003 consume el cine activo que expone el repositorio; no cambia esta
  spec la ruta de detalle.
