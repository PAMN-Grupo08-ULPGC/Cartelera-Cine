# Spec 004: Consulta de aforo (backend)

> **Estado**: Gate 1 aprobado (2026-12-14)
> **Fecha**: 2026-12-14
> **Trazabilidad**: HU-11 · RF-14 · RNF-02 · RNF-07 · CU-02 (según `docs/memoria/memoria.tex`)
> **Capa**: backend · **Persona**: Alejandro
> **Specs de la misma HU en otras capas**: `specs/app/Alejandro/006-consulta-de-aforo/`
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/`, `002-registro-e-inicio-de-sesion/` (trabajador autenticado), `003-reserva-de-asientos/` y `004-pago-de-la-reserva/` (reservas y entradas), y `001-cartelera-y-detalle/` (tablas del catálogo y de ocupación)
> **Issue de GitHub**: #50 (ya cerrada con la parte de la app; esta spec completa el backend)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el trabajador del acceso consulte el aforo de una sesión (capacidad de la sala, entradas vendidas y validadas) y pueda elegir la sesión por cine y día, para saber cuántos espectadores han entrado y cuántos faltan por llegar.
- **Actores**: ACT-03 Trabajador.
- **Alcance incluido**:
  - `GET /api/v1/cinemas/{cinemaId}/showtimes?date=YYYY-MM-DD`: sesiones de un cine en un día, con película, sala y hora.
  - `GET /api/v1/showtimes/{showtimeId}/occupancy`: capacidad, vendidas y validadas de una sesión.
- **Fuera de alcance**:
  - La validación de entradas (spec 003).
  - El refresco automático, los gestos y los avisos de la app (spec app 006).
  - Históricos de aforo, estadísticas o exportación.
  - Un contador en vivo por WebSocket: la app vuelve a preguntar.

---

## 2. Requisitos Funcionales (RF)
- **RF-14 (Sesiones del día)**: `GET /api/v1/cinemas/{cinemaId}/showtimes` devuelve las sesiones del cine en un día, con `id`, `movieTitle`, `hallName` y `startsAt`, ordenadas por hora de inicio. El día se cuenta **en la hora local del cine** (`cinemas.time_zone`), no en la del dispositivo. Se incluyen las sesiones que ya han empezado o terminado ese día. Sin `date`, se usa el día de hoy en la zona del cine. Un día sin sesiones responde `200` con la lista vacía.
- **RF-14 (Aforo de una sesión)**: `GET /api/v1/showtimes/{showtimeId}/occupancy` devuelve `{ showtimeId, capacity, soldCount, validatedCount }`:
  - `capacity`: asientos de la sala de esa sesión.
  - `soldCount`: entradas vendidas, es decir, entradas emitidas por reservas **pagadas**. Las reservas sin pagar no cuentan como vendidas.
  - `validatedCount`: entradas con hora de uso **dentro de la ventana de validación** (desde 30 minutos antes del inicio hasta el fin de la película, la misma ventana que acepta la spec 003). Una validación posterior a la ventana no cuenta. Como la API no permite validar fuera de la ventana, en condiciones normales coincide con todas las entradas usadas.
- **Acceso**: solo trabajadores. Sin sesión → `401`; con rol de cliente o administrador → `403`.
- **Validaciones y feedback**:
  - `date` con un formato que no es una fecha válida (`2026-13-45`, `mañana`, etc.) → `400` `/problems/validation-failed`.
  - Cine inexistente → `404`; sesión inexistente → `404`.
  - Identificadores mal formados → `400` o `404`, nunca `500` (mismo criterio que la spec 001: `400`).

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

### 3.1 Sesiones del día

- **Escenario 1: sesiones de hoy**
  - **Dado** un trabajador con sesión y un cine con sesiones hoy,
  - **Cuando** pide `GET /api/v1/cinemas/{id}/showtimes` sin fecha,
  - **Entonces** responde `200` con las sesiones de hoy en la zona del cine, ordenadas por hora, con película, sala y hora.

- **Escenario 2: un día concreto**
  - **Dado** un cine con sesiones en varios días,
  - **Cuando** se pide `?date=2026-12-05`,
  - **Entonces** solo aparecen las sesiones de ese día local del cine.

- **Escenario 3: sesión ya empezada o terminada incluida**
  - **Dado** un día con una sesión pasada y otra futura,
  - **Cuando** se pide ese día,
  - **Entonces** aparecen las dos.

- **Escenario 4: día sin sesiones**
  - **Dado** un día sin sesiones,
  - **Cuando** se piden,
  - **Entonces** responde `200` con la lista vacía.

- **Escenario 5: cine inexistente o fecha inválida**
  - **Dado** un cine inexistente o `date=2026-13-45`,
  - **Cuando** se pide,
  - **Entonces** responde `404` o `400` con `ProblemDetail`.

### 3.2 Aforo

- **Escenario 6: cifras de una sesión**
  - **Dado** una sesión de una sala de 96 asientos con 3 entradas pagadas, 1 validada y una reserva sin pagar con 2 asientos,
  - **Cuando** el trabajador pide el aforo,
  - **Entonces** responde `200` con `capacity: 96`, `soldCount: 3` y `validatedCount: 1`: la reserva sin pagar no cuenta.

- **Escenario 7: sesión sin ventas**
  - **Dado** una sesión sin entradas,
  - **Cuando** se pide su aforo,
  - **Entonces** responde `200` con las vendidas y las validadas a `0`.

- **Escenario 8: sesión inexistente**
  - **Dado** un id de sesión que no existe,
  - **Cuando** se pide su aforo,
  - **Entonces** responde `404`.

### 3.3 Acceso

- **Escenario 9: roles**
  - **Dado** las dos rutas,
  - **Cuando** las usan un invitado, un cliente o un administrador,
  - **Entonces** el invitado recibe `401` y los otros dos `403`.

---

## 4. Contrato de Interfaz Asociado

Rutas ya definidas en `docs/spec/openapi.yaml` (1.4.0); no se modifican:

- `GET /cinemas/{cinemaId}/showtimes` → `200` con `CinemaShowtime[]`; `400`, `401`, `403` y `404` con `ProblemDetail`.
- `GET /showtimes/{showtimeId}/occupancy` → `200` con `Occupancy`; `401`, `403` y `404` con `ProblemDetail`.

---

## 5. Casos Límite y Errores Funcionales Esperados

- Cambio de hora oficial: el día se cuenta con la zona del cine, no sumando horas fijas.
- Sesión justo a medianoche local: pertenece al día en que empieza, en la zona del cine.
- `date` con hora o con texto extra: `400`.
- Cine sin sesiones en el día: lista vacía, no error.
- Reserva sin pagar caducada: no cuenta como vendida.
- Entradas de una reserva pagada y luego reembolsada: no existe ese flujo.
- Validar una entrada entre dos peticiones del aforo: la segunda ya la cuenta.
- Base de datos caída: `500` sin detalles internos.

---

## 6. Arnés de Verificación (Alto Nivel)

- **Backend**: pruebas de integración con `testApp { }`, `TestClock` y PostgreSQL real:
  - Sesiones: hoy por defecto, día concreto, día vacío, sesiones pasadas incluidas, orden, `404` y `400`.
  - Aforo: cifras con entradas pagadas y validadas, reservas sin pagar excluidas, sesión sin ventas, `404`.
  - Acceso: `401` y `403` (cliente y administrador) en las dos rutas.
  - Zona horaria: el día se calcula con la zona del cine.
- **App Android**: no aplica (la app 006 ya tiene sus pruebas con API falsa).
- **Casos de prueba de la memoria**: CP-16 (aforo), que se propone añadir.

---

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-14.

1. **Vendidas**: entradas emitidas, una por asiento pagado (opción A).
2. **Validadas**: entradas con hora de uso, contando solo las validadas dentro de la ventana (30 minutos antes del inicio hasta el fin de la película); una validación posterior no cuenta (respuesta propia, matizando la opción A).
3. **Aforo de sesiones pasadas**: se puede consultar cualquiera, pasada o futura (opción A).
4. **Fecha por defecto**: hoy en la zona del cine (opción A).
