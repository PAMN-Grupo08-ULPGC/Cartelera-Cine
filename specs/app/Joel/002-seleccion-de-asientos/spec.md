# Spec app/Joel/002: Selección y reserva de asientos (app)

> **Estado**: Gate 1 aprobado (2026-12-08). Pendiente del plan (Gate 2).  
> **Fecha**: 2026-12-08  
> **Trazabilidad**: HU-06 · RF-07 · RF-11 · RNF-03 · RNF-07 · RNF-09 · CU-01 (pasos 3–5 y flujo 4a) · CP-05 (según `docs/memoria/memoria.tex`)  
> **Capa**: app · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/003-reserva-de-asientos/`  
> **Depende de**: issue #10 (navegación) y #16 (detalle y sesiones), de Alejandro, solo para la integración final  
> **Issue de GitHub**: #17

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el cliente vea el mapa de la sala de una sesión, elija sus asientos y los reserve antes de pagar.
- **Actores**: ACT-02 Cliente.
- **Alcance incluido**:
  - Pantalla «Escoger asiento» (prototipo `06-escoger-asiento`): mapa, leyenda, asientos elegidos, total y «Continuar al pago».
  - La pantalla recibe la sesión elegida de quien la muestra y le avisa de su resultado (reserva hecha, volver, sesión caducada), sin decidir a qué pantalla se va.
- **Fuera de alcance**:
  - El pago, la cuenta atrás de los 8 minutos y la reserva caducada (CU-01 6a, CP-06): van en la spec del pago (HU-07).
  - La navegación, la barra inferior y el detalle de película.
  - Actualizar el mapa solo mientras se mira.

---

## 2. Requisitos Funcionales (RF)
- **RF-07 (Mapa de asientos)**: la app muestra la pantalla, la sala con sus pasillos y cada asiento en su posición, con letra de fila y número. Solo los libres se pueden elegir; los bloqueados y los vendidos se ven igual, como ocupados.
- **RF-07 (Selección)**: el cliente elige y quita asientos, hasta 8. Ve cuántos lleva, cuáles son y el total (precio × cantidad).
- **RF-07 (Reserva)**: «Continuar al pago» reserva todos los elegidos a la vez. Si sale bien, la app avisa con la reserva (asientos, total y hora de caducidad) para pasar al pago.
- **Validaciones y feedback**:
  - Sin asientos elegidos, «Continuar al pago» está desactivado.
  - El texto de cada error lo elige la app según el tipo de error del servidor.

---

## 3. Criterios de Aceptación

- **Escenario 1: Mapa cargado**
  - **Dado** un cliente que abre una sesión,
  - **Cuando** llega el mapa,
  - **Entonces** ve la sala, la hora, los asientos libres y ocupados y el total a 0.

- **Escenario 2: Elegir y quitar**
  - **Dado** el mapa,
  - **Cuando** pulsa un asiento libre y vuelve a pulsarlo,
  - **Entonces** primero queda seleccionado y suma al total, y después vuelve a estar libre. Pulsar uno ocupado no hace nada.

- **Escenario 3: Máximo de 8**
  - **Dado** 8 asientos elegidos,
  - **Cuando** pulsa otro libre,
  - **Entonces** no se selecciona y ve que el máximo son 8.

- **Escenario 4: Reserva correcta**
  - **Dado** al menos un asiento elegido,
  - **Cuando** pulsa «Continuar al pago»,
  - **Entonces** se reservan y la pantalla avisa con la reserva.

- **Escenario 5: Asiento ya no disponible (CU-01 4a, CP-05)**
  - **Dado** que otro cliente ha reservado antes uno de los elegidos,
  - **Cuando** pulsa «Continuar al pago»,
  - **Entonces** ve «Algún asiento ya no está disponible», el mapa se actualiza y conserva seleccionados los que sigan libres.

- **Escenario 6: Sesión ya empezada**
  - **Dado** una sesión que ya ha empezado,
  - **Cuando** intenta reservar,
  - **Entonces** ve que la venta está cerrada y puede volver.

- **Escenario 7: Sin conexión o servidor caído**
  - **Dado** que no hay conexión,
  - **Cuando** carga el mapa o reserva,
  - **Entonces** ve un error con «Reintentar» y, si estaba reservando, no pierde la selección.

- **Escenario 8: Doble pulsación**
  - **Dado** una reserva en curso,
  - **Cuando** vuelve a pulsar,
  - **Entonces** el botón está desactivado y solo se envía una petición.

- **Escenario 9: Sesión de usuario caducada**
  - **Dado** que el servidor ya no reconoce la sesión,
  - **Cuando** carga el mapa o reserva,
  - **Entonces** la app borra la sesión y avisa para volver a iniciarla.

---

## 4. Contrato de Interfaz Asociado
Rutas ya acordadas en `docs/spec/openapi.yaml` y disponibles en `develop`:
- `GET /showtimes/{showtimeId}/seats` (`200 SeatMap`, `401`, `403`, `404`).
- `POST /bookings` (`201 Booking`, `400`, `401`, `403`, `404`, `409 seats-unavailable` o `showtime-closed`).

---

## 5. Casos Límite
- Salas más anchas que el móvil: el mapa se puede desplazar.
- Sesión inexistente (`404`) o sala sin asientos: mensaje claro y opción de volver.
- Volver atrás desde el pago y reservar de nuevo: el servidor cancela la reserva anterior. Los asientos de esa reserva propia aparecen ocupados en el mapa.

---

## 6. Arnés de Verificación
- Tests unitarios de la lógica de la pantalla: selección, máximo, total, 409, sesión cerrada, sin red y doble envío.
- Vistas previas: cargando, mapa, con selección y error.
- Accesibilidad (RNF-09): cada asiento tiene descripción (fila, número y estado) y se distingue por forma además de color; áreas táctiles de 48 dp.
- Casos de prueba de la memoria: CP-05.

---

## 7. Dudas Resueltas en la Clarificación (Gate 1, 2026-12-08)
1. **Cuenta atrás**: el prototipo la muestra en esta pantalla, pero la reserva no existe hasta confirmar. Decidido: mostrarla en la pantalla de pago.
2. **Asientos de 48 dp**: 12 columnas no caben así en un móvil. Decidido: asientos de 48 dp con desplazamiento horizontal, aunque no se vea toda la sala de una vez.
3. **Título de la película**: el mapa del contrato no lo incluye. Decidido: lo pasa la pantalla de detalle junto con la sesión.
4. **Volver desde el pago**: decidido: la app cancela la reserva para que sus asientos vuelvan a verse libres; se detalla en la spec del pago.
