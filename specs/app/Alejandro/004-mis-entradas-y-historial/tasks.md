# Tareas app/Alejandro/004: Mis entradas e historial

> **Estado**: Borrador (fase `/sdd-tasks`; pendiente de Gate 3)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #19 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/19-mis-entradas-y-historial`, desde `develop`.

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel ni `docs/spec/openapi.yaml`. Los archivos de la
  spec 001 solo se tocan en T4.1, con la autorización del Gate 2.
- Mientras las rutas no estén en el backend de `develop`, se usan datos de
  prueba que siguen el contrato y Prism.

---

## T3 · App Android

### T3.1 DTOs y llamadas de entradas y compras
- **Qué**: `Ticket`, `Purchase` y `TicketStatus` en
  `data/remote/dto/TicketDtos.kt` según el contrato, reutilizando `SeatLabel`; y
  `getMyTickets()` / `getMyPurchases()` en `ApiService`.
- **Hecho**: los DTO se decodifican desde los ejemplos del contrato y las rutas
  coinciden con `docs/spec/openapi.yaml`.
- **Pruebas**: decodificación de `Ticket` válida y usada (con y sin `usedAt`), de
  `Purchase` con varias entradas, campos extra ignorados y campo obligatorio
  ausente detectado como incumplimiento del contrato.
- **Dependencia**: ninguna.

### T3.2 Caché y repositorio de entradas
- **Qué**: `TicketCache` + `JsonTicketCache` (fichero `tickets.json`) y
  `TicketRepository` con `TicketsResult`, `PurchasesResult`, `TicketError`,
  `loadUpcoming()`, `loadPurchases()`, `cachedTicket(id)` y `findTicket(id)`.
- **Hecho**: con red devuelve y guarda las entradas; sin conexión usa la caché de
  «Próximas»; sin caché informa de error; el historial guarda sus entradas para
  el detalle; `401/403` no caen a caché.
- **Pruebas**: éxito, sin conexión con y sin caché, `401`, `403`, error
  inesperado, guardado de las entradas del historial, `findTicket` en caché y con
  recarga, y entrada no encontrada.
- **Dependencia**: T3.1.

### T3.3 Formateo de entradas y compras
- **Qué**: funciones puras en `ui/tickets/TicketFormatting.kt`: fecha y hora de
  la sesión, fecha de compra, precio en euros, número de entradas y etiqueta
  «Válida»/«Usada».
- **Hecho**: con zona horaria del sistema se obtienen los textos esperados; el
  cambio de día y de mes no rompe el formato.
- **Pruebas**: mañana y tarde, medianoche, cambio de mes, precio 0, precio con
  céntimos, compra de una y de varias entradas y ambos estados.
- **Dependencia**: T3.1.

### T3.4 Estado y ViewModel de Mis entradas
- **Qué**: `MyTicketsUiState` y `MyTicketsViewModel` con pestañas, carga
  perezosa del historial, `retryUpcoming()`, `retryHistory()` y navegación de un
  solo uso para `401/403`.
- **Hecho**: se cumplen los escenarios 1, 2, 5 y 7 a 12 de la spec; la pestaña
  inicial es «Próximas»; reintentar recarga solo su pestaña; la navegación se
  consume una vez.
- **Pruebas**: carga, éxito, vacío, sin conexión, error y reintento en cada
  pestaña; carga perezosa; `401/403`; cambio de pestaña.
- **Dependencia**: T3.2 y T3.3.

### T3.5 Pantalla de Mis entradas
- **Qué**: `MyTicketsScreen` con pestañas, tarjetas de entrada y de compra
  desplegable, estados de carga/vacío/sin conexión/error y accesibilidad de
  RNF-09.
- **Hecho**: cada estado dibuja su contenido; las entradas usadas se ven y se
  anuncian como tales; controles de 48 dp y texto legible con la fuente máxima.
- **Pruebas**: pestañas, vacío en cada una, error con reintentar, entrada usada y
  callback de apertura del detalle.
- **Dependencia**: T3.4.

### T3.6 QR y detalle de entrada
- **Qué**: dependencia `com.google.zxing:core` (opción A del Gate 2),
  `QrCodeView` con Compose Canvas, `TicketDetailUiState`,
  `TicketDetailViewModel` y `TicketDetailScreen`.
- **Hecho**: el detalle muestra los datos, el estado y el QR de una entrada
  guardada; si no la encuentra, error con reintentar; el QR se dibuja también sin
  conexión.
- **Pruebas**: QR generado para un contenido de prueba, detalle en caché, detalle
  no encontrado, `401/403`, entrada usada con su fecha y accesibilidad del QR.
- **Dependencia**: T3.2 y T3.3.
- **Límite**: la dependencia nueva está autorizada por la opción A del Gate 2.

### T3.7 Pruebas y compilación
- **Qué**: completar las pruebas unitarias y de interfaz y comprobar la pantalla
  con Prism.
- **Hecho**: `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` pasan desde la
  raíz.
- **Límite**: si las rutas no están en el backend de `develop`, se usa Prism.

---

## T4 · Integración

### T4.1 Integrar Mis entradas en la navegación
- **Qué**: sustituir los `PlaceholderDestination` de
  `AppRoute.UPCOMING_TICKETS`, `AppRoute.PURCHASE_HISTORY` y
  `AppRoute.TICKET_DETAIL` en `ui/navigation/AppNavigation.kt` por las pantallas
  reales, con la navegación al detalle por `ticketId` y volver con
  `popBackStack`.
- **Hecho**: «Próximas», «Historial» y el detalle abren sus pantallas; el
  invitado sigue pasando por el inicio de sesión (spec 001); el resto de destinos
  y el control por rol no cambian.
- **Pruebas**: apertura de ambas pestañas, navegación al detalle, invitado →
  inicio de sesión y conservación de los destinos de cliente y trabajador.
- **Límite**: solo esas sustituciones, autorizadas en el Gate 2.

### T4.2 Verificación con Prism y backend real
- **Qué**: comprobar CP-07 y los escenarios de carga, vacío, error, sin conexión
  y entrada usada con Prism y modo avión; con el backend real cuando las rutas
  estén en `develop`.
- **Hecho**: los casos se cumplen y los resultados quedan anotados en
  `MEMORY.Alejandro.local.md` para actualizar la tabla de la memoria cuando se
  apruebe.
- **Pruebas**: `connectedAndroidTest` con emulador y prueba manual de CP-07.
- **Límite**: la tabla CP de `docs/memoria/memoria.tex` no se modifica sin
  aprobación.
