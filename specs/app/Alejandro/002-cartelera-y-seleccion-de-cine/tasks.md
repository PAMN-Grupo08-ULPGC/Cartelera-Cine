# Tareas app/Alejandro/002: Cartelera y selección de cine

> **Estado**: Gate 3 aprobado (2026-12-09)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issues**: #15 y #23 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/15-cartelera-y-cine`, desde `develop`.

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel ni los archivos de la spec 001 salvo la
  sustitución autorizada en T4.1.

---

## T3 · App Android

### T3.1 DTO y llamadas del catálogo
- **Qué**: `CatalogDtos.kt` con `Cinema` y `MovieSummary` según el contrato, y
  las funciones `getCinemas()` y `getMoviesByCinema(cinemaId)` en `ApiService`.
- **Hecho**: los DTO se decodifican desde los ejemplos del contrato y las rutas
  coinciden con `docs/spec/openapi.yaml`.
- **Pruebas**: decodificación de `Cinema` y `MovieSummary`; los campos extra se
  ignoran y un campo obligatorio ausente se detecta como incumplimiento del
  contrato, que T3.3 convierte en estado de error.

### T3.2 Caché local y cine seleccionado
- **Qué**: interfaz `CatalogCache` con la última cartelera, su cine, la lista de
  cines y el cine elegido; implementación en un fichero JSON de `filesDir` y
  doble en memoria para tests.
- **Hecho**: la caché se lee tras crear una instancia nueva (simula reabrir la
  app) y un fichero corrupto o ausente no rompe la app.
- **Pruebas**: escritura y lectura completa, fichero inexistente, fichero
  corrupto y cine guardado.

### T3.3 Repositorio del catálogo
- **Qué**: `CatalogRepository` que pide cines y cartelera, actualiza la caché y
  devuelve el origen de los datos (red o guardados).
- **Hecho**: con red se muestra lo recibido y se guarda; si falla, se usa la
  caché; sin caché, se informa de error; el cine activo respeta la precedencia
  de `plan.md` §3.
- **Pruebas**: éxito, fallo con caché, fallo sin caché, elección guardada y
  cambio de cine.

### T3.4 Ubicación y cine más cercano
- **Qué**: interfaz `LocationProvider`, implementación con `LocationManager`,
  permisos en el manifiesto y función pura de distancia haversine.
- **Hecho**: con coordenadas de prueba se elige el cine más cercano; si no hay
  permiso, ubicación o tiempo, se aplica el cine por defecto sin cerrar la app.
- **Pruebas**: distancia y orden con coordenadas fijas; permiso denegado,
  ubicación desactivada, tiempo agotado y lista de cines vacía.

### T3.5 Búsqueda, filtros y ViewModel
- **Qué**: normalización sin mayúsculas ni tildes, filtro combinado por texto y
  género, géneros derivados, `CatalogUiState` y `CatalogViewModel`.
- **Hecho**: se cumplen los escenarios 5 a 8 y 10 a 13 de la spec; al cambiar de
  cine se limpian búsqueda y género; reintentar recarga y quita el aviso.
- **Pruebas**: «Dune»/«duné»/«DUNE», combinación de filtros, sin coincidencias,
  cartelera vacía, caché, error y reintento.

### T3.6 Pantalla de cartelera
- **Qué**: `CatalogScreen` con selector de cine, búsqueda, géneros, tarjetas con
  póster (Coil), aviso de datos guardados, mensajes de vacío/sin coincidencias y
  error con reintentar; accesibilidad de RNF-09.
- **Hecho**: cada estado dibuja su contenido, los controles tienen 48 dp y
  descripciones, y el texto se lee con la fuente del sistema al máximo.
- **Pruebas**: selector visible, aviso de caché, mensajes de vacío y sin
  coincidencias, y carga del póster con marcador alternativo.
- **Dependencia**: añadir Coil al catálogo de versiones, única dependencia nueva.

### T3.7 Pruebas y compilación
- **Qué**: completar pruebas unitarias y de interfaz y comprobar la pantalla con
  Prism y con datos guardados.
- **Hecho**: `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` pasan desde la
  raíz y la pantalla responde a los estados de RNF-07.
- **Límite**: si una ruta no está en el backend de `develop`, se usa Prism.

---

## T4 · Integración

### T4.1 Integrar la pantalla en la navegación
- **Qué**: sustituir el `PlaceholderDestination` de `AppRoute.CATALOG` en
  `ui/navigation/AppNavigation.kt` por `CatalogScreen`, con el cambio mínimo
  autorizado en el Gate 2.
- **Hecho**: la app abre la cartelera real; un invitado que elige una película
  pasa por el inicio de sesión según la spec 001; el resto de destinos y el
  control por rol no cambian.
- **Pruebas**: apertura, navegación a detalle como invitado y conservación de los
  destinos de cliente y trabajador.
- **Límite**: solo esa sustitución; no se altera el mapa de destinos ni el
  historial de la spec 001.

### T4.2 Verificación sin conexión y con backend real
- **Qué**: comprobar CP-03, CP-04 y CP-12 con Prism, modo avión y, cuando las
  rutas estén en `develop`, con el backend real.
- **Hecho**: los tres casos se cumplen y sus resultados quedan anotados para
  actualizar la tabla de la memoria cuando se apruebe el cambio.
- **Pruebas**: cartelera sin sesión, caché en modo avión y selector con permiso
  denegado.
- **Límite**: la tabla CP de `docs/memoria/memoria.tex` no se modifica sin
  aprobación.
