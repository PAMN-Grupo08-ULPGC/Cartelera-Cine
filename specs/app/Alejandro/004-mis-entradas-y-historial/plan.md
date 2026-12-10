# Plan técnico app/Alejandro/004: Mis entradas e historial

> **Estado**: Borrador (fase `/sdd-plan`; pendiente de Gate 2)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado)
> **Issue**: #19
> **Arquitectura**: MVVM, `StateFlow` + estado de pantalla, Retrofit y Navigation
> Compose (ADR-008 y ADR-025), DI manual con `AppContainer` (ADR-020). Sin cambios
> en `docs/spec/openapi.yaml`. Una dependencia nueva solo si se aprueba (§8).

## 1. Contrato

No se modifica `docs/spec/openapi.yaml`. Se usan rutas ya definidas:

- `GET /me/tickets` → `200 [Ticket]`, `401` y `403 ProblemDetail`. Incluye las
  entradas `USED` y viene ordenada de la sesión más próxima a la más lejana.
- `GET /me/purchases` → `200 [Purchase]`, `401` y `403`. Viene de la más reciente
  a la más antigua.
- `Ticket` = `id`, `movieTitle`, `posterUrl`, `cinemaName`, `hallName`,
  `startsAt`, `seat` (`SeatLabel`), `qrCode`, `status` y `usedAt` opcional.
- `Purchase` = `id`, `purchasedAt`, `movieTitle`, `cinemaName`, `startsAt`,
  `totalCents` y `tickets[]`.
- `TicketStatus` = `VALID` o `USED`.
- El `qrCode` llega del servidor; la app solo lo dibuja. La validación es HU-09.

## 2. Capa de datos

- **DTO** en `data/remote/dto/TicketDtos.kt`: `Ticket`, `Purchase` y
  `TicketStatus` con `@Serializable`, mismos nombres que el JSON y sin tipos
  opacos. `SeatLabel` se reutiliza de `BookingDtos.kt`.
- **ApiService**:
  - `suspend fun getMyTickets(): List<Ticket>` con `@GET("me/tickets")`.
  - `suspend fun getMyPurchases(): List<Purchase>` con `@GET("me/purchases")`.
  - El `AuthInterceptor` ya envía el token.
- **TicketCache** (`data/tickets/`): interfaz `load(): CachedTickets?` y
  `save(CachedTickets)`, con `CachedTickets(tickets: List<Ticket>)`. Se implementa
  con `JsonTicketCache` en un fichero `tickets.json`, igual que
  `JsonCatalogCache` (misma tecnología ya usada en la spec 002).
- **TicketRepository** (`data/tickets/`):
  - Depende de `ApiService` y `TicketCache`.
  - `loadUpcoming(): TicketsResult`: pide la lista; si hay red la guarda en caché
    y devuelve `Loaded(tickets, fromCache = false)`. Si falla por red, devuelve la
    caché como `Loaded(tickets, fromCache = true)`; si no hay caché,
    `Failed(NETWORK)`. `401/403` no caen a caché.
  - `loadPurchases(): PurchasesResult`: pide el historial y guarda sus entradas en
    la caché; si falla por red, `Failed(NETWORK)` (el historial no se muestra sin
    conexión, decisión 1 del Gate 1).
  - `cachedTicket(id)`: entrada guardada por id. Al cargar próximas o historial se
    guardan sus entradas, de modo que el detalle de una compra del historial
    también se puede abrir.
  - `findTicket(id)`: primero busca en caché; si no está, recarga próximas e
    historial y vuelve a buscar; si sigue sin estar, `Failed(NOT_FOUND)`.
  - **Resultados**: `TicketsResult.Loaded(tickets, fromCache)` /
    `Failed(error)` y `PurchasesResult.Loaded(purchases)` / `Failed(error)`, con
    `TicketError { NETWORK, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, UNEXPECTED }`.
  - El mapeo de `HttpException.code()` se hace aquí, como en
    `MovieDetailRepository`.

## 3. Lógica de presentación

- **MyTicketsUiState**:
  - `tab`: `UPCOMING` o `HISTORY` (empieza en `UPCOMING`, decisión 4).
  - `upcoming: TicketListState` con `status` (`LOADING`, `CONTENT`, `EMPTY`,
    `OFFLINE`, `ERROR`), `tickets`, `fromCache` y `error`.
  - `history: PurchaseListState` con `status` (`LOADING`, `CONTENT`, `EMPTY`,
    `ERROR`), `purchases` y `error`.
- **MyTicketsViewModel**:
  - Carga «Próximas» en `init` y el historial la primera vez que se abre su
    pestaña (carga perezosa).
  - `selectTab(tab)`, `retryUpcoming()` y `retryHistory()`.
  - `401` publica una navegación al inicio de sesión y `403` al inicio del rol,
    que la pantalla consume una sola vez (igual que en el detalle de película).
  - `Factory` con `viewModelFactory` y `application.container`.
- **TicketDetailUiState**: `status` (`LOADING`, `CONTENT`, `ERROR`), `ticket` y
  `error`.
- **TicketDetailViewModel**:
  - Recibe `ticketId` por `SavedStateHandle` y el repositorio por constructor.
  - `init` llama a `findTicket(id)`; `retry()` repite la búsqueda.
  - `401/403` navegan como en la lista; `NOT_FOUND` muestra error con volver.
- **Funciones puras y testeables** (`TicketFormatting.kt`):
  - Fecha y hora de la sesión con `ZoneId.systemDefault()` (por ejemplo
    «10 dic 2026 · 20:30»).
  - Fecha de compra del historial.
  - Precio en euros con formato español (`7,50 €`) y suma de entradas.
  - Etiqueta de estado: «Válida» / «Usada».

## 4. Pantalla y navegación

- Nuevo paquete `ui/tickets/`: `MyTicketsScreen.kt`, `MyTicketsViewModel.kt`,
  `MyTicketsUiState.kt`, `TicketDetailScreen.kt`, `TicketDetailViewModel.kt`,
  `TicketFormatting.kt` y `QrCodeView.kt`.
- «Mis entradas»: dos pestañas. «Próximas» con tarjetas de entrada (póster con
  marcador si falla, película, cine, sala, fecha y hora, asiento y estado).
  «Historial» con tarjetas de compra (película, fecha de compra, número de
  entradas e importe); al tocar una compra se despliegan sus entradas.
- Detalle de entrada: datos completos, estado y QR grande; aviso si la entrada ya
  se usó, con la fecha. Si viene de la caché, se avisa de que puede no estar
  actualizada.
- **Integración autorizada en el Gate 2**: sustituir los
  `PlaceholderDestination` de `AppRoute.UPCOMING_TICKETS`,
  `AppRoute.PURCHASE_HISTORY` y `AppRoute.TICKET_DETAIL` en
  `ui/navigation/AppNavigation.kt` (archivo de la spec 001). No se cambia
  `AppRoute`, el control de acceso por rol ni el resto del mapa de destinos.
  Ambas rutas de lista abren `MyTicketsScreen` con su pestaña inicial; el detalle
  navega con `AppRoute.ticketDetail(ticketId)`.

## 5. Estados, errores y sin conexión

- **Carga**: indicador por pestaña mientras se consulta.
- **Éxito**: lista de entradas o de compras.
- **Vacío**: mensaje propio en cada pestaña; nunca es un error.
- **Sin conexión**: «Próximas» muestra la caché con aviso y reintentar; si no hay
  caché, error con reintentar. El historial muestra error con reintentar.
- **Error de red**: mensaje con reintentar.
- **`401`**: navegar al inicio de sesión; **`403`**: navegar al inicio del rol
  (defensivo, la ruta ya está restringida al cliente).
- La pantalla nunca se queda en blanco (RNF-07) y no bloquea el hilo principal
  (RNF-02).

## 6. Verificación

- **Unitarias**: decodificación de `Ticket` y `Purchase` (incluido `usedAt`
  opcional); repositorio con éxito, caché, sin caché y `401/403`; guardado de las
  entradas del historial; `findTicket` en caché y con recarga; estados del
  ViewModel, pestañas, carga perezosa, reintento y navegación consumida una vez;
  formato de fecha, hora, precio y estado.
- **Interfaz**: pestañas, vacío en cada pestaña, error con reintento, entrada
  usada marcada, detalle con QR y QR desde caché; accesibilidad (48 dp,
  descripciones, fuente máxima).
- **Casos de prueba de la memoria**: CP-07 (entradas sin conexión tras verlas).
- **Comandos**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug` y
  `.\gradlew.bat connectedAndroidTest` con emulador.
- Mientras las rutas no estén en el backend de `develop`, se prueba con Prism.

## 7. Decisiones del equipo y límites

- Se respetan las decisiones ya tomadas: MVVM, `StateFlow`, Retrofit, Navigation
  Compose y DI manual. No se toca la sesión de la spec 001 ni las specs de Joel.
- La caché reutiliza el mecanismo JSON interno de la spec 002 (pendiente el ADR
  compartido con Joel); no se introduce un sistema de almacenamiento nuevo.
- Compartir entrada (HU-13) y el aviso previo (HU-10) no se implementan aquí; el
  detalle deja su sitio.
- No se modifican la API ni la base de datos.

## 8. Decisiones que necesitan aprobación (Gate 2)

1. **Dibujo del QR** (no hay librería en el proyecto).
   - **A (recomendada)**: añadir `com.google.zxing:core` (Java puro, sin parte de
     Android) y dibujar los módulos con Compose Canvas. Es la forma estándar de
     generar QR y no añade interfaz ni servicios.
   - **B**: no dibujar el QR todavía y mostrar solo los datos de la entrada; no
     cumple RF-09/HU-08, que piden enseñar el QR en el cine.
