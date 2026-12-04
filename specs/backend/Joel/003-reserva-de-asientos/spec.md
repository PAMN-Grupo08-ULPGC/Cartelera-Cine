# Spec 003: Selección y reserva de asientos (backend)

> **Estado**: Gate 1 aprobado (2026-12-03). Plan (Gate 2) y tareas (Gate 3) aprobados; implementada (T2.1–T4.1), pendiente de validar.  
> **Fecha**: 2026-12-03  
> **Trazabilidad**: HU-06 · RF-07 · RF-11 · RNF-03 · RNF-05 · RNF-07 · CU-01 (pasos 3–5 y flujo 4a) (según `docs/memoria/memoria.tex`) · ADR-016, ADR-021 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna todavía (la pantalla del mapa de asientos irá en `specs/app/Joel/`)  
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/` y `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (cliente autenticado)  
> **Issues de GitHub**: #17 (HU-06) y #22 (RF-11)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el cliente vea qué asientos de una sesión están libres, reserve entre 1 y 8 a su nombre durante 8 minutos mientras paga, y que **nunca** se vendan dos veces, aunque muchos clientes reserven a la vez. Es la parte más delicada del sistema (RNF-03) y la base del pago (HU-07).
- **Actores**: ACT-02 Cliente. El sistema libera las reservas caducadas por sí solo (RF-11).
- **Alcance incluido**:
  - Mapa de asientos de una sesión con el estado de cada asiento: libre, bloqueado por una reserva sin pagar o vendido.
  - Reservar entre 1 y 8 asientos de una sesión, todo o nada, durante 8 minutos.
  - Como máximo una reserva sin pagar por cliente: reservar de nuevo cancela la anterior y libera sus asientos.
  - Cancelar una reserva sin pagar.
  - Liberar automáticamente las reservas no pagadas a los 8 minutos (RF-11).
- **Fuera de alcance**:
  - El pago y la generación de entradas (HU-07, RF-08): llega en su propia spec, aunque esta deja preparado el estado «vendido».
  - La cartelera, el detalle de película y la lista de sesiones (HU-04, HU-05), que son de Alejandro.
  - Ampliar el tiempo de una reserva ya hecha.
  - Las pantallas de la app.

---

## 2. Requisitos Funcionales (RF)
- **RF-07 (Mapa de asientos)**: un cliente con sesión iniciada consulta el mapa de una sesión: la sala, la hora de inicio, el precio por asiento, el tamaño de la cuadrícula (filas y columnas, contando pasillos) y cada asiento con su fila, su número, su posición en la cuadrícula y su estado:
  - `AVAILABLE`: nadie lo tiene;
  - `HELD`: lo tiene una reserva sin pagar que aún no ha caducado (de este cliente o de otro);
  - `SOLD`: pertenece a una reserva pagada.

  Un asiento de una reserva sin pagar ya caducada cuenta como `AVAILABLE`, aunque la tarea de limpieza aún no haya pasado.
- **RF-07 (Reserva)**: un cliente reserva entre 1 y 8 asientos distintos de una sesión que aún no ha empezado. La reserva es **todo o nada**: si algún asiento no está libre, no se reserva ninguno y se responde «algún asiento ya no está disponible», para que la app refresque el mapa. Si sale bien, los asientos quedan bloqueados a su nombre durante 8 minutos y la respuesta indica la reserva, sus asientos, el importe total (precio de la sesión × número de asientos) y la hora a la que caduca.
- **Una reserva sin pagar por cliente**: si el cliente ya tenía una reserva sin pagar, al reservar de nuevo la anterior se cancela y sus asientos quedan libres, en la misma operación. Así un cliente no puede acaparar asientos de varias sesiones.
- **Cancelación**: el cliente cancela su reserva sin pagar y los asientos quedan libres en ese momento. Cancelar una reserva ya caducada o ya cancelada no es un error. Una reserva pagada no se puede cancelar. Un cliente no puede ver ni cancelar reservas de otro: para él no existen.
- **RF-11 (Liberación)**: una tarea del servidor marca como caducadas las reservas sin pagar cuyo plazo ha pasado y libera sus asientos, al menos una vez por minuto. Aunque la tarea se retrase, un asiento caducado ya se trata como libre en el mapa y al reservar (primer punto).
- **RNF-03 (Concurrencia)**: un asiento de una sesión nunca puede quedar en dos reservas vivas a la vez, aunque muchos clientes lo pidan en el mismo instante. Lo garantiza la base de datos, no solo el código.
- **Acceso**: solo los clientes (`CUSTOMER`) usan estas operaciones, también la cancelación. Sin sesión → `401`; con rol de trabajador o administrador → `403`.
- **Sesión ya empezada**: su mapa se puede consultar igualmente; lo que se rechaza es reservar en ella.
- **Validaciones y feedback**:
  - La sesión debe existir (`404` si no) y no haber empezado (`409` `/problems/showtime-closed` si ya empezó).
  - Entre 1 y 8 asientos, sin repetir, y todos de la sala de esa sesión (si no, `400` `/problems/validation-failed` en `seatIds`).
  - Asiento ocupado o bloqueado → `409` `/problems/seats-unavailable`.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Mapa de una sesión sin reservas**
  - **Dado** un cliente con sesión iniciada y una sesión futura sin reservas,
  - **Cuando** pide `GET /api/v1/showtimes/{id}/seats`,
  - **Entonces** responde `200` con la sala, la hora, el precio, el tamaño de la cuadrícula y todos los asientos de la sala en estado `AVAILABLE`.

- **Escenario 2: Reserva correcta**
  - **Dado** un cliente y dos asientos libres de una sesión futura,
  - **Cuando** envía `POST /api/v1/bookings` con la sesión y esos dos asientos,
  - **Entonces** responde `201` con el id de la reserva, los dos asientos (id, fila y número), el importe (2 × precio) y `expiresAt` = hora actual + 8 minutos; en el mapa esos asientos aparecen como `HELD`.

- **Escenario 3: Asiento ya reservado por otro (CU-01 4a)**
  - **Dado** que otro cliente tiene reservado el asiento A,
  - **Cuando** el cliente intenta reservar A y B,
  - **Entonces** responde `409` `/problems/seats-unavailable`, no se reserva ninguno de los dos y B sigue `AVAILABLE`.

- **Escenario 4: Muchas reservas simultáneas del mismo asiento (RNF-03)**
  - **Dado** un asiento libre y 50 clientes distintos,
  - **Cuando** los 50 lo reservan a la vez,
  - **Entonces** exactamente una petición responde `201`, las otras 49 responden `409` `/problems/seats-unavailable` y el asiento queda en una sola reserva.

- **Escenario 5: Datos no válidos**
  - **Dado** un cliente,
  - **Cuando** reserva 0 asientos, 9 asientos, un asiento repetido o un asiento de otra sala,
  - **Entonces** responde `400` `/problems/validation-failed` en `seatIds` y no se reserva nada.

- **Escenario 6: Sesión inexistente o ya empezada**
  - **Dado** un cliente,
  - **Cuando** pide el mapa o reserva en una sesión que no existe, o reserva en una sesión que ya ha empezado,
  - **Entonces** responde `404` `/problems/not-found` en el primer caso y `409` `/problems/showtime-closed` en el segundo, sin reservar nada.

- **Escenario 7: Una sola reserva sin pagar por cliente**
  - **Dado** un cliente con una reserva sin pagar de los asientos A y B,
  - **Cuando** reserva el asiento C (de la misma u otra sesión),
  - **Entonces** responde `201`; la reserva anterior queda cancelada y A y B vuelven a estar `AVAILABLE`.

- **Escenario 8: Caducidad a los 8 minutos (RF-11)**
  - **Dado** un cliente con una reserva sin pagar del asiento A,
  - **Cuando** pasan 8 minutos sin pagar,
  - **Entonces** A aparece `AVAILABLE` en el mapa y otro cliente puede reservarlo; y cuando pasa la tarea de limpieza, la reserva queda caducada y sin asientos.

- **Escenario 9: Cancelación**
  - **Dado** un cliente con una reserva sin pagar,
  - **Cuando** envía `DELETE /api/v1/bookings/{id}`,
  - **Entonces** responde `204` y sus asientos vuelven a estar `AVAILABLE`; repetir la cancelación, o cancelar una reserva caducada, también responde `204`.

- **Escenario 10: Reserva de otro cliente o inexistente**
  - **Dado** la reserva de otro cliente, o un id que no existe,
  - **Cuando** el cliente intenta cancelarla,
  - **Entonces** responde `404` `/problems/not-found` y la reserva ajena no cambia.

- **Escenario 11: Reserva pagada**
  - **Dado** una reserva ya pagada,
  - **Cuando** su cliente intenta cancelarla,
  - **Entonces** responde `409` `/problems/booking-already-paid` y en el mapa sus asientos siguen `SOLD`.

- **Escenario 12: Acceso por rol**
  - **Dado** una sesión futura,
  - **Cuando** se pide el mapa, se reserva o se cancela sin token, o con el token de un trabajador o un administrador,
  - **Entonces** responde `401` `/problems/unauthenticated` sin token y `403` `/problems/forbidden` con los otros roles.

---

## 4. Contrato de Interfaz Asociado (Para revisar en `/sdd-plan`)
Las rutas ya están en `docs/spec/openapi.yaml` (ADR-012):
- `GET /api/v1/showtimes/{showtimeId}/seats` (`200 SeatMap`, `401`, `403`, `404`).
- `POST /api/v1/bookings` (`201 Booking`, `400`, `401`, `403`, `404`, `409`).
- `DELETE /api/v1/bookings/{bookingId}` (`204`, `401`, `404`, `409`).

Ajustes que propondrá el plan (decisiones 1 y 4): añadir el `403` a `DELETE /bookings/{bookingId}` y precisar que el `400` de `POST /bookings` incluye un asiento que no es de la sala de la sesión. Van en un PR propio del contrato, aprobado por los dos.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Asiento reservado por el **mismo** cliente en su reserva sin pagar, y vuelve a pedirlo en una reserva nueva → se cancela la anterior y la nueva lo consigue (escenario 7), sin `409`.
- Reserva justo en el instante en que caduca otra del mismo asiento: a partir de `expiresAt`, incluido, el asiento cuenta como libre.
- Sesión que empieza justo ahora: a partir de su hora de inicio, incluida, ya no se puede reservar.
- Dos reservas simultáneas del **mismo** cliente → como mucho una queda sin pagar; ninguna da `500`.
- Una reserva de varios asientos donde solo uno está ocupado → `409` y ningún asiento queda bloqueado (todo o nada).
- La tarea de limpieza y una reserva nueva tocan el mismo asiento a la vez → ninguna da error y el asiento acaba en una sola reserva viva.
- La tarea de limpieza nunca toca reservas pagadas ni canceladas.
- `seatIds` o `showtimeId` que no son UUID válidos → `400`; un id de reserva que no es UUID en la ruta → `404`.

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, con un `TestClock` para los 8 minutos y la hora de inicio de la sesión. El escenario 4 lanza 50 reservas a la vez con 50 clientes, como pide RNF-03. La tarea de limpieza se prueba llamándola directamente con el reloj adelantado, sin esperar.
- **App Android**: no aplica (irá en la spec de la capa `app`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: CP-05 (dos clientes y el mismo asiento) queda cubierto en el servidor por el escenario 4; el CP completo se ejecuta desde la app.

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-03)
*Respuestas a las dudas del borrador; ya están incorporadas en las secciones anteriores.*
1. **Asiento de otra sala** → `400` `validation-failed` en `seatIds`: es un error de datos, no un asiento ocupado (escenario 5).
2. **Mapa de una sesión ya empezada** → se devuelve igualmente; solo se rechaza la reserva (sección 2).
3. **Tarea de limpieza** → una vez por minuto; el cliente no lo nota porque los asientos caducados ya cuentan como libres (RF-11).
4. **`403` al cancelar** → sí, igual que en las otras dos rutas; se añade al contrato en un PR propio (sección 4, escenario 12).
