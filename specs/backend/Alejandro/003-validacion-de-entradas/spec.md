# Spec 003: Validación de entradas por QR (backend)

> **Estado**: Gate 1 aprobado (2026-12-14)
> **Fecha**: 2026-12-14
> **Trazabilidad**: HU-09 · RF-10 · RNF-05 · RNF-08 · CU-02 (según `docs/memoria/memoria.tex`) · ADR-017
> **Capa**: backend · **Persona**: Alejandro
> **Specs de la misma HU en otras capas**: `specs/app/Alejandro/005-validacion-de-entradas-qr/`
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/`, `002-registro-e-inicio-de-sesion/` (trabajador autenticado) y `004-pago-de-la-reserva/` (al pagar se crean las entradas y su QR)
> **Issue de GitHub**: #20

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el trabajador del acceso escanee el QR de una entrada y el servidor diga si es válida, la marque como usada y le devuelva los datos de la entrada (película, cine, sala, asiento y hora), para dejar entrar a quien la presenta una sola vez.
- **Actores**: ACT-03 Trabajador.
- **Alcance incluido**:
  - Validar una entrada con su código QR.
  - Aceptar entradas de cualquier cine y sesión, sea quien sea el trabajador.
  - Comprobar que el QR es auténtico, que la entrada no se ha usado y que la sesión está dentro de la ventana horaria.
  - Marcar la entrada como usada con el trabajador que la validó.
  - Garantizar que, si dos trabajadores la validan a la vez, solo uno lo consigue.
- **Fuera de alcance**:
  - La consulta del aforo (spec 004).
  - La pantalla y la cámara (spec app 005).
  - Anular una validación o reimprimir la entrada.
  - Validar entradas de sesiones canceladas (no existe ese estado).

---

## 2. Requisitos Funcionales (RF)
- **RF-10 (Validación de entradas)**: `POST /api/v1/ticket-validations` recibe `{ "qrCode": "..." }` y responde `201` con `TicketValidation`: `ticketId`, `showtimeId`, `movieTitle`, `cinemaName`, `hallName`, `startsAt`, `seat` y `validatedAt`. La entrada queda marcada como usada (`used_at` y el trabajador que la validó).
- **QR auténtico**: el código tiene el formato firmado `v1.<ticketId>.<firma>` (ADR-017). Si no tiene el formato o la firma no cuadra → `422` `/problems/ticket-invalid`. Un QR válido de una entrada que ya no existe también se rechaza como inválido.
- **Entrada ya usada** → `409` `/problems/ticket-already-used` con `firstUsedAt` (la hora de la primera validación).
- **Fuera de horario** → `409` `/problems/ticket-outside-time-window` con `showtimeStartsAt`. La ventana va desde 30 minutos antes del inicio hasta el fin de la película (inicio + duración): los límites exactos se aceptan.
- **Concurrencia (RNF-05)**: si dos trabajadores validan la misma entrada a la vez, solo uno recibe `201`; el otro recibe `409` de ya usada. Nunca se marca dos veces.
- **Rechazos sin efectos**: cuando la respuesta es `400`, `409` o `422`, la entrada no se modifica.
- **Acceso**: solo trabajadores. Sin sesión → `401`; con rol de cliente o administrador → `403`.
- **Validaciones y feedback**:
  - `qrCode` vacío o demasiado largo → `400` `/problems/validation-failed`.
  - El cuerpo debe ser JSON con el campo `qrCode`; si no → `400`.
  - La hora se toma del `Clock` inyectado.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

### 3.1 Validación correcta

- **Escenario 1: entrada válida dentro de la ventana**
  - **Dado** un trabajador con sesión y una entrada sin usar de una sesión que empieza en 10 minutos,
  - **Cuando** envía el QR correcto a `POST /api/v1/ticket-validations`,
  - **Entonces** responde `201` con la película, el cine, la sala, el asiento, la hora de la sesión y la hora de validación, y la entrada queda usada por ese trabajador.

- **Escenario 2: justo en los límites**
  - **Dado** una entrada de una sesión que empieza exactamente en 30 minutos o que termina exactamente ahora,
  - **Cuando** se valida,
  - **Entonces** se acepta (`201`).

- **Escenario 3: cualquier cine**
  - **Dado** un trabajador de un cine y una entrada de otro cine,
  - **Cuando** valida esa entrada,
  - **Entonces** se acepta: la validación no depende del cine del trabajador.

- **Escenario 4: dos trabajadores a la vez**
  - **Dado** la misma entrada sin usar,
  - **Cuando** dos validaciones se ejecutan a la vez,
  - **Entonces** exactamente una responde `201` y la otra `409` de ya usada.

### 3.2 Rechazos

- **Escenario 5: entrada ya usada**
  - **Dado** una entrada validada antes,
  - **Cuando** se vuelve a validar,
  - **Entonces** responde `409` `/problems/ticket-already-used` con la hora de la primera validación, y la entrada no cambia.

- **Escenario 6: fuera de horario**
  - **Dado** una entrada de una sesión que empieza en dos horas (o que terminó hace una hora),
  - **Cuando** se valida,
  - **Entonces** responde `409` `/problems/ticket-outside-time-window` con la hora de inicio, y la entrada sigue sin usar.

- **Escenario 7: QR falso o alterado**
  - **Dado** un QR con la firma cambiada, sin formato o de una entrada inexistente,
  - **Cuando** se intenta validar,
  - **Entonces** responde `422` `/problems/ticket-invalid` y nada se modifica.

- **Escenario 8: cuerpo inválido**
  - **Dado** una petición con `qrCode` vacío o un cuerpo que no es el del contrato,
  - **Cuando** se valida,
  - **Entonces** responde `400` `/problems/validation-failed`.

### 3.3 Acceso

- **Escenario 9: roles**
  - **Dado** la ruta de validación,
  - **Cuando** la usan un invitado, un cliente o un administrador,
  - **Entonces** el invitado recibe `401` y los otros dos `403`.

---

## 4. Contrato de Interfaz Asociado

Ruta ya definida en `docs/spec/openapi.yaml` (1.4.0); no se modifica:

- `POST /ticket-validations` → `201` con `TicketValidation`; `400`, `401`, `403`, `409` (`ticket-already-used` con `firstUsedAt` o `ticket-outside-time-window` con `showtimeStartsAt`) y `422` (`ticket-invalid`) con `ProblemDetail`.

---

## 5. Casos Límite y Errores Funcionales Esperados

- Entrada de una sesión que ya terminó: fuera de horario.
- Entrada de una sesión futura lejana: fuera de horario.
- QR correcto pero con espacios alrededor: se recorta antes de comprobar.
- QR de otra instalación firmado con otra clave: inválido.
- Dos validaciones simultáneas: una gana, la otra recibe `409`.
- Entrada ya usada y fuera de horario a la vez: prevalece el error de ya usada.
- Reloj del servidor: todas las horas del `Clock` inyectado.
- Base de datos caída: `500` sin detalles internos.

---

## 6. Arnés de Verificación (Alto Nivel)

- **Backend**: pruebas de integración con `testApp { }`, `TestClock` y PostgreSQL real:
  - Validación correcta (201, marca usada y devuelve los datos).
  - Límites de la ventana aceptados y rechazados fuera.
  - Ya usada (409 con `firstUsedAt`), fuera de horario (409 con `showtimeStartsAt`) y QR inválido (422).
  - Dos validaciones concurrentes: una sola `201`.
  - `400` de cuerpo, `401` sin sesión y `403` con cliente o administrador.
- **App Android**: no aplica (la app 005 ya tiene sus pruebas con API falsa).
- **Casos de prueba de la memoria**: CP-08 (escanear un QR válido) y CP-09 (escanear uno ya usado).

---

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-14 (todas las opciones recomendadas).

1. **QR auténtico de una entrada inexistente**: `422 /problems/ticket-invalid`, el mismo mensaje que un QR falso.
2. **Entrada usada y fuera de horario**: prevalece el error de ya usada.
3. **Trabajador inactivo**: no se comprueba de nuevo al validar; su sesión ya se cierra al darlo de baja.
