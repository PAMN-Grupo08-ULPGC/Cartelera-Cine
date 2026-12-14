# Tareas 004: Pago de la reserva (backend)

> **Estado**: Aprobado en Gate 3 (2026-12-04). Implementada y validada (T2.1–T4.2, 2026-12-04).  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issue**: #18  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/18-pago-reserva`, que sale de `feature/17-reserva-asientos` (spec 003, PR #68), que a su vez sale de `feature/14-autenticacion-backend` (spec 002, PR #67). Cuando las anteriores estén en `develop`, se actualiza contra `develop` y el PR va a `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo: primero la explicación y el código propuesto, y después de vuestra aprobación se escribe.
- Una tarea está terminada cuando `./gradlew test` pasa completo y se ha cumplido su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #18».
- Para los tests con base de datos, Docker Desktop tiene que estar abierto.
- Cada test usa `BookingFixtures`: su propio reloj, su propia sesión de cine y sus propios clientes. Las reservas se crean con `POST /bookings`.

> **Progreso**: T2.1–T4.2 completadas (133 tests en verde). Pendiente: el PR a `develop`, cuando las specs 002 y 003 estén fusionadas (PR #67 y #68), y el del contrato (PR #69).

---

## T1 · Persistencia

Sin tareas: la V1 ya tiene `bookings.paid_at` y la tabla `tickets` con sus restricciones e índices (plan, sección 6).

---

## T2 · Backend Ktor

### T2.1 Clave del QR en la configuración
- **Archivos**: `config/AppConfig.kt`, `application.yaml`, `.env.example`, `support/TestApp.kt`, `AppConfigTest`.
- **Qué**: leer `QR_SECRET` (`qr.secret` en el YAML, opcional) y exigir al menos 32 caracteres; `testApp` pasa una clave de prueba; `.env.example` añade una ficticia con una nota para generar una de verdad.
- **Hecho**: sin la variable, o con 31 caracteres, `toAppConfig()` lanza `InvalidConfigException` con el nombre de la variable y sin su valor; con 32 la acepta; `toString()` de la configuración no muestra la clave; todos los tests existentes siguen en verde.
- **Spec**: decisión 4.
- **Commit**: `feat: exigir la clave del QR al arrancar`

### T2.2 Firma del QR
- **Archivos**: `tickets/QrCodeSigner.kt`, `QrCodeSignerTest` (unitario).
- **Qué**: `sign(ticketId)` con el formato `v1.<ticketId>.<firma>` (HMAC-SHA256 en Base64 URL sin relleno) y `verify(qrCode)`, que devuelve el id o `null` y compara en tiempo constante.
- **Hecho**: un QR firmado se comprueba y devuelve su id; el mismo id da siempre el mismo QR; cambiar cualquier carácter, el prefijo o la clave, o pasar un texto sin tres partes o con un id que no es UUID → `null`. Una prueba de mutación (comparar solo el id, sin la firma) confirma que el test detecta el fallo.
- **Spec**: escenario 8, RNF-05, ADR-017.
- **Commit**: `feat: firmar y comprobar el código QR de las entradas`

### T2.3 Tablas, DTO y error del pago
- **Archivos**: `catalog/CinemasTable.kt`, `catalog/MoviesTable.kt`, `catalog/HallsTable.kt`, `catalog/ShowtimesTable.kt`, `tickets/TicketsTable.kt`, `tickets/TicketDtos.kt`, `bookings/BookingErrors.kt`, `CatalogTablesTest`.
- **Qué**: las tablas nuevas con las columnas que usa la compra (solo describen V1); `cinema_id` en `HallsTable` y la referencia de `movie_id` a `MoviesTable`; `PurchaseResponse`, `TicketResponse` y `TicketStatus`; `BookingExpiredException` (`410`, `/problems/booking-expired`).
- **Hecho**: un test contra PostgreSQL lee del seed una sesión con su película, su sala y su cine con las tablas nuevas; un `TicketResponse` sin `usedAt` no incluye el campo en el JSON.
- **Commit**: `feat: añadir las tablas, los DTO y el error del pago`

### T2.4 Pago (`POST /bookings/{bookingId}/payment`)
- **Archivos**: `bookings/BookingRepository.kt` (marcar como pagada, crear las entradas y leer la compra), `bookings/BookingService.kt`, `bookings/BookingRoutes.kt`, `Application.kt`, `PayBookingTest`, `BookingAccessTest`.
- **Qué**: el pago en una sola transacción según el plan (bloqueo de la reserva, estados, `UPDATE` condicional e `INSERT … SELECT` de las entradas); la compra con sus entradas, su estado y su QR firmado; `201` o `200` según sea nueva; la ruta dentro de `authorizedFor(Role.CUSTOMER)`.
- **Hecho**: pasan los escenarios 1, 2 (también con una entrada marcada como usada con un `UPDATE` directo), 3 (antes y después de `releaseExpired()`), 4, 5 y 9, y los casos límite de la sección 5 de la spec: el instante exacto de `expiresAt`, una sesión ya empezada y un pago repetido pasados los 8 minutos.
- **Spec**: RF-08, escenarios 1–5 y 9, decisiones 1–3.
- **Commit**: `feat: pagar una reserva y generar sus entradas`

### T2.5 Concurrencia del pago (RNF-03)
- **Archivos**: `ConcurrentPaymentTest`, `SeatMapTest`.
- **Qué**: varios pagos a la vez de la misma reserva; un pago a la vez que su cancelación y a la vez que `releaseExpired()`, con la reserva a punto de caducar. Con un pool de 10, como en el test de 50 reservas. `SeatMapTest` obtiene el estado `SOLD` con un pago real.
- **Hecho**: en los pagos simultáneos, un `201`, el resto `200` con la misma compra y exactamente una entrada por asiento; en los cruces, ningún `500` y un estado final coherente en la base de datos (pagada con todas sus entradas, o cerrada sin ninguna), repetido en varias rondas. Una prueba de mutación (quitar el `FOR UPDATE` del pago) confirma que los tests detectan el fallo.
- **Resultado (2026-12-04)**: sin el `FOR UPDATE` no salen entradas duplicadas, porque lo impide `UNIQUE (showtime_id, seat_id)` de `tickets`: el segundo pago choca con esa clave y Exposed reintenta la transacción. La mutación la detectan dos tests: el de pagos simultáneos (intento fallido por `tickets_showtime_id_seat_id_key`) y el de pago contra cancelación (la cancelación respondía `204` sobre una reserva que acababa pagada). Para que el pago compita de verdad con la limpieza, esta usa un segundo reloj ya en `expiresAt`: con un único reloj, si el pago ve la reserva vigente, la limpieza también.
- **Spec**: escenarios 6 y 7, RNF-03.
- **Commit**: `test: comprobar pagos simultáneos de la misma reserva`

---

## T3 · Contrato

### T3.1 Ajuste de `openapi.yaml` (1.2.0 → 1.3.0)
- **Rama**: `docs/contrato-pago`, desde `develop`, con su propio PR que revisa Alejandro (plan, sección 5).
- **Qué**: añadir `'403': { $ref: '#/components/responses/Forbidden' }` a `POST /bookings/{bookingId}/payment` y subir la versión.
- **Hecho**: el YAML se carga sin errores y el PR está abierto. Push y PR, con vuestro permiso.
- **Commit**: `docs: añadir el 403 al pagar una reserva en el contrato`
- **Resultado (2026-12-04)**: rama `docs/contrato-pago` y PR #69 a `develop`, pendiente de la revisión de Alejandro. El YAML se carga sin errores y la ruta del pago tiene `200`, `201`, `401`, `403`, `404` y `410`; el mock de Prism no se arrancó porque habría que descargarlo.

---

## T4 · Integración

### T4.1 Prueba de punta a punta y documentación
- **Archivos**: `backend/AGENTS.md` (paquete `tickets/`, `QR_SECRET` y el pago en el orden de bloqueo), `README.md` (estado y variable nueva), `specs/backend/Joel/README.md`.
- **Qué**: con el servidor arrancado en local, recorrer a mano registro → reserva → pago (`201`) → pago repetido (`200`, mismos QR) → mapa (`SOLD`) → cancelar la pagada (`409`) → reserva nueva con el reloj real y pago pasados los 8 minutos (`410`, CP-06). Anotar el resultado y actualizar la documentación.
- **Hecho**: el recorrido funciona contra el servidor real, el registro no muestra la clave del QR ni los QR, y la documentación refleja la ruta y la variable nuevas. CP-06 completo queda pendiente de la app.
- **Commit**: `docs: actualizar el estado tras la spec 004`
- **Resultado (2026-12-04)**: con el servidor local y la base de datos de Docker, sobre una sesión del seed («Cars (20 Aniversario)» en OCINE Premium 7 Palmas): reserva de A1 y A2 → `201` (1500); pago → `201` con el id de la reserva y dos entradas `VALID` con QR `v1.<id>.<firma de 43 caracteres>`; pago repetido → `200` con exactamente la misma respuesta; mapa → A1 y A2 `SOLD`; cancelar la pagada → `409` `booking-already-paid`; otro cliente paga la reserva ajena → `404`; sin token → `401`. CP-06 con el reloj real: reserva de A4, espera de 8 minutos y 5 segundos y pago → `410` `booking-expired`, con A4 `AVAILABLE` en el mapa. El registro del servidor no muestra la clave del QR, ningún QR, correos ni tokens.

### T4.2 Validación
- **Qué**: `/sdd-validate`: el Revisor comprueba cada escenario de la spec contra los tests y el código, y cada par de transacciones que se pueden cruzar (pago, reserva, cancelación y limpieza).
- **Hecho**: el Revisor aprueba la spec, o se corrigen sus observaciones y se vuelve a validar.
- **Resultado (2026-12-04)**: APROBADO por un Revisor independiente a la primera, con 129 tests en verde y sin observaciones bloqueantes. Recorrió con el orden real de sus sentencias el pago contra otro pago, la cancelación, la limpieza y una reserva nueva del mismo cliente o de otro sobre los asientos caducados, y lo confirmó con dos tests exploratorios de 20 rondas: sin bloqueos mutuos, ventas dobles, entradas duplicadas ni reintentos. Sus observaciones no bloqueantes:
  1. El test del pago correcto no comprobaba la película, el cartel y la hora de la compra y de las entradas: ahora sí.
  2. El test de acceso pagaba un id aleatorio: un test nuevo usa una reserva real y comprueba que sigue `PENDING` y sin entradas.
  3. Faltaban como regresión el pago a la vez que una reserva nueva del mismo cliente y que la de otro cliente sobre los mismos asientos (con un reloj ya en `expiresAt`): añadidos a `ConcurrentPaymentTest`.
  4. El aislamiento READ COMMITTED, del que depende que el segundo pago vea la reserva ya pagada, no está fijado en la configuración: queda para una spec de infraestructura, como en la spec 003.
  5. Que la clave no aparece en el registro solo se probaba de forma indirecta: un test captura todo el registro durante un pago y comprueba que no están la clave, los QR ni el token.

  Con los tests nuevos (commit `test: completar los tests de la validación de la spec 004`), 133 tests en verde. CP-06 queda cubierto en el servidor (escenario 3 y recorrido de la T4.1); en la memoria sigue «Pendiente» hasta ejecutarlo desde la app.
- **Commit**: `docs: marcar la spec 004 como validada`
