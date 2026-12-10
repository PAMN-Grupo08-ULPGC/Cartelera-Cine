# Spec app/Alejandro/005: Validación de entradas por QR

> **Estado**: Borrador (Fase `/sdd-spec` — pendiente de clarificación y aprobación en Gate 1)
> **Fecha**: 2026-12-10
> **Trazabilidad**: HU-09; RF-10; RNF-05, RNF-07 y RNF-09; CU-02.
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/001-estructura-y-navegacion/` (rutas de escaneo, resultado de validación y aforo, y acceso por rol) y `specs/app/Alejandro/004-mis-entradas-y-historial/` (el QR que se escanea lo dibuja la app del cliente a partir del `qrCode` que firma el servidor). La pantalla de aforo accesible desde el resultado pertenece a `specs/app/Alejandro/006-consulta-de-aforo/`, cuando exista.
> **Specs de la misma HU en otras capas**: ninguna todavía. `POST /ticket-validations` está definido en `docs/spec/openapi.yaml`, pero no tiene spec de backend redactada ni implementación en `develop`.
> **Issue de GitHub**: #20

## 1. Resumen y contexto

- **Objetivo**: que un trabajador valide en el acceso una entrada escaneando su código QR y sepa al momento si la entrada es válida (y su sala, fila y asiento) o por qué se rechaza.
- **Actores**: ACT-03 Trabajador. ACT-02 Cliente aparece solo como quien muestra el QR en su móvil. ACT-01 Invitado aparece solo en el desvío al inicio de sesión.
- **Alcance incluido**:
  - Pantalla de escaneo con la cámara, que es el destino inicial del trabajador autenticado (spec 001).
  - Solicitud del permiso de cámara y explicación si se deniega, con cómo concederlo.
  - Lectura del código QR y envío de su contenido al servidor para validarlo.
  - Indicador de que la validación está en curso y bloqueo de envíos repetidos del mismo código.
  - Pantalla de resultado a pantalla completa:
    - Entrada válida: resultado en verde con la película, el cine, la sala, la fila y el asiento, y la hora de validación.
    - Entrada rechazada: resultado en rojo con el motivo (ya usada, fuera de horario, QR no válido, datos no válidos).
  - Volver a escanear desde el resultado, tanto si la entrada fue válida como si se rechazó.
  - Acceso al aforo de la sesión validada desde el resultado (pantalla de la spec 006).
  - Estados de carga, éxito, rechazo, error de red y error de sesión, con reintentar.
  - Accesibilidad conforme a RNF-09.
- **Fuera de alcance**:
  - La implementación de `POST /ticket-validations` en el backend.
  - La pantalla de aforo (spec 006), el perfil del trabajador y el panel de administración.
  - La pantalla del cliente que muestra el QR (spec 004) y compartir la entrada como imagen (HU-13, RF-17).
  - Comprobar la firma del QR en el dispositivo: la app no interpreta ni verifica el código, solo lo lee y lo envía; el servidor decide si es válido (RNF-05).
  - La apariencia, la disposición visual y la librería de cámara o de lectura de QR (se decide en `/sdd-plan`).
  - Guardar un historial local de validaciones en el dispositivo.

## 2. Requisitos funcionales

- **RF-10 (Validación de entradas)**: el trabajador escanea con la cámara el código QR de una entrada. La app envía el contenido al servidor, que comprueba que la entrada existe, que no está usada y que está dentro del horario permitido (desde 30 minutos antes del inicio de la sesión hasta el final de la película). Si la entrada es válida, el resultado se muestra en verde con la sala, la fila y el asiento (y la película, el cine y la hora de la sesión), y la entrada queda marcada como usada. Si se rechaza, se muestra en rojo con el motivo: ya usada (con la hora de su primer uso), fuera de horario (con la hora de inicio de la sesión), QR falso o alterado, o datos no válidos. Cualquier trabajador puede validar entradas de cualquier cine y sesión. La pantalla es solo para trabajadores: si no hay sesión iniciada, se aplica el flujo de acceso de la spec 001; un cliente que intente abrirla es bloqueado y vuelve a su pantalla inicial.
- **Validaciones y feedback**:
  - Nunca se deja la pantalla en blanco: hay estados diferenciados de permiso pendiente, escaneando, validando, resultado válido, resultado rechazado, error de red y error de sesión.
  - El código leído se envía tal cual, sin modificarlo ni interpretarlo.
  - Mientras hay una validación en curso no se envían peticiones nuevas, aunque el mismo QR siga delante de la cámara.
  - Un rechazo no modifica la entrada y el trabajador puede volver a escanear.
  - Un `401` lleva al inicio de sesión; un `403` lleva al inicio del rol del usuario.
  - Un error de red o del servidor ofrece reintentar y vuelve a abrir la cámara.
  - Si se deniega el permiso de cámara, se explica el motivo y cómo concederlo desde los ajustes del dispositivo.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Escaneo y validación correcta

- **Escenario 1: entrada válida (CP-08)**
  - **Dado** que un trabajador autenticado está en la pantalla de escaneo y ha concedido el permiso de cámara,
  - **Cuando** apunta la cámara al QR de una entrada válida,
  - **Entonces** la app muestra que la validación está en curso y, al responder el servidor, un resultado en verde con la película, el cine, la sala, la fila y el asiento, y la entrada queda marcada como usada.

- **Escenario 2: volver a escanear tras una validación correcta**
  - **Dado** que se acaba de mostrar un resultado válido,
  - **Cuando** el trabajador pulsa «Escanear otra»,
  - **Entonces** se vuelve a abrir la cámara para validar la siguiente entrada.

### 3.2 Rechazos

- **Escenario 3: entrada ya usada (CP-09)**
  - **Dado** que un trabajador escanea una entrada que ya se validó antes,
  - **Cuando** el servidor responde que ya está usada,
  - **Entonces** el resultado se muestra en rojo con el motivo «Entrada ya usada» y la hora de su primer uso, y el trabajador puede volver a escanear.

- **Escenario 4: entrada fuera de horario**
  - **Dado** que un trabajador escanea una entrada de una sesión que aún no admite acceso o que ya ha terminado,
  - **Cuando** el servidor responde que está fuera de la ventana horaria,
  - **Entonces** el resultado se muestra en rojo con el motivo «Fuera de horario» y la hora de inicio de la sesión, y el trabajador puede volver a escanear.

- **Escenario 5: QR falso o alterado**
  - **Dado** que un trabajador escanea un QR que no corresponde a ninguna entrada o que está alterado,
  - **Cuando** el servidor lo rechaza,
  - **Entonces** el resultado se muestra en rojo con el motivo «QR no válido» y el trabajador puede volver a escanear.

- **Escenario 6: petición con datos no válidos**
  - **Dado** que el contenido leído no puede validarse porque los datos no son válidos,
  - **Cuando** el servidor responde con un error de validación,
  - **Entonces** se muestra en rojo un mensaje genérico de que no se pudo validar la entrada, sin detalles internos del servidor, y se puede volver a escanear.

- **Escenario 7: lectura repetida mientras se valida**
  - **Dado** que la cámara sigue viendo el mismo QR,
  - **Cuando** la validación anterior aún no ha terminado,
  - **Entonces** la app no envía otra petición y solo muestra el resultado de la primera.

### 3.3 Permiso de cámara

- **Escenario 8: primer acceso a la cámara**
  - **Dado** que el trabajador abre el escaneo por primera vez,
  - **Cuando** la app necesita la cámara,
  - **Entonces** pide el permiso y, si el trabajador lo concede, abre la vista de la cámara para escanear.

- **Escenario 9: permiso denegado**
  - **Dado** que el trabajador deniega el permiso de cámara,
  - **Cuando** vuelve a la pantalla de escaneo,
  - **Entonces** la app no se cierra, explica que sin cámara no se puede leer el QR y cómo conceder el permiso desde los ajustes del dispositivo, y ofrece reintentar.

### 3.4 Acceso, red y sesión

- **Escenario 10: cliente intenta abrir el escaneo**
  - **Dado** que un cliente autenticado intenta acceder al escaneo,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** se bloquea el destino y se le devuelve a la pantalla inicial de su rol (spec 001).

- **Escenario 11: invitado intenta abrir el escaneo**
  - **Dado** que un invitado intenta acceder al escaneo,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** se le invita a iniciar sesión (spec 001); si se autentica como trabajador, llega al escaneo, y si se autentica como cliente, se le bloquea el destino y vuelve a su pantalla inicial.

- **Escenario 12: fallo de red al validar**
  - **Dado** que el trabajador escanea un QR,
  - **Cuando** falla la petición por falta de conexión o error del servidor,
  - **Entonces** la app no se cierra, muestra un mensaje de que se necesita conexión para validar con la opción de reintentar y, cuando la red vuelve, el reintento funciona.

- **Escenario 13: sesión caducada o sin permisos**
  - **Dado** que la petición responde `401` o `403`,
  - **Cuando** la app recibe la respuesta,
  - **Entonces** un `401` lleva al inicio de sesión y un `403` lleva al inicio del rol, siguiendo la spec 001.

### 3.5 Accesibilidad (RNF-09)

- **Escenario 14: uso con lector de pantalla y fuente máxima**
  - **Dado** que el trabajador usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre el escaneo y el resultado,
  - **Entonces** la vista de la cámara y el resultado tienen descripción de contenido suficiente, el resultado válido o rechazado se distingue también por texto e icono y no solo por color, se anuncia al lector de pantalla, las áreas táctiles miden al menos 48 dp, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa:

- `POST /ticket-validations` con `TicketValidationRequest` (`qrCode`) →
  - `201` con `TicketValidation` (`ticketId`, `movieTitle`, `cinemaName`, `hallName`, `startsAt`, `seat` y `validatedAt`).
  - `400` (`/problems/validation-failed`), `401` (`/problems/unauthenticated`) y `403` (`/problems/forbidden`) con `ProblemDetail`.
  - `409` (`/problems/ticket-already-used`, con `firstUsedAt`, o `/problems/ticket-outside-time-window`, con `showtimeStartsAt`) con `ProblemDetail`.
  - `422` (`/problems/ticket-invalid`) con `ProblemDetail`.
- `SeatLabel` → `id`, `row` y `number` (la fila y el asiento que se muestran en el resultado).
- El `qrCode` es el contenido firmado que envía el servidor; la app no lo verifica. La entrada no se modifica en los rechazos.

## 5. Casos límite

- QR ilegible por reflejo, desenfoque, distancia o movimiento de la cámara.
- QR de otra aplicación o texto que no es una entrada.
- QR muy largo o con caracteres especiales.
- Dos trabajadores validan la misma entrada a la vez: uno ve el resultado válido y el otro, que ya está usada.
- Ráfaga de lecturas del mismo QR antes de recibir la respuesta.
- Respuesta lenta y giro de pantalla durante la validación (se conserva el resultado o se vuelve a escanear, sin enviar dos veces).
- Permiso de cámara concedido o revocado mientras la app está abierta.
- Cámara no disponible u ocupada por otra aplicación.
- Reloj del dispositivo desfasado: la ventana horaria la decide el servidor, no la app.
- Red que se cae justo al enviar la validación.
- Token caducado (`401`) o rol sin permiso (`403`).
- Entrada válida cuyo resultado se pierde al rotar la pantalla.
- Lector de pantalla sobre la vista de la cámara y sobre el resultado.

## 6. Verificación

- **App Android**: pruebas unitarias de los estados del escaneo (permiso pendiente, escaneando, validando, válido, rechazado, error de red y de sesión), del mapeo de `201/400/401/403/409/422/red`, del bloqueo de envíos repetidos y del formateo de fecha y hora del resultado. Pruebas de interfaz para el permiso denegado, el resultado válido, el resultado ya usado, el error de red con reintento y el botón de volver a escanear.
- **Cámara**: prueba de la lectura del QR con una fuente de cámara simulada en los tests; la prueba física, con el emulador o un móvil, cuando se elija la librería en `/sdd-plan`.
- **Accesibilidad (RNF-09)**: áreas táctiles de 48 dp, descripciones de contenido, resultado no solo por color, contraste y texto legible con la fuente del sistema al máximo.
- **Casos de prueba de la memoria**: CP-08 (entrada válida) y CP-09 (entrada ya usada). Como la ruta no está implementada en el backend de `develop`, se prueban manualmente con el servidor simulado del contrato (Prism, `app/AGENTS.md`) y después con el backend real.

## 7. Dudas abiertas para clarificación (`/sdd-clarify`)

1. Tras un resultado, ¿se vuelve a escanear solo con un botón explícito («Escanear otra») o también automáticamente al retirar el QR?
2. ¿El resultado se mantiene en pantalla hasta que el trabajador lo cierre, aunque llegue otro QR?
3. ¿Se ofrece el enlace al aforo de la sesión desde el resultado en esta spec, aunque la pantalla de aforo sea de la spec 006?
4. ¿Se permite introducir el código del QR a mano si la cámara no lo lee, o queda fuera de esta funcionalidad?
5. Para una entrada fuera de horario, ¿basta con mostrar la hora de inicio de la sesión o se indica también cuánto falta?
6. ¿Qué se hace si el permiso de cámara está denegado de forma permanente: solo explicar los ajustes o abrir directamente los ajustes del dispositivo?
7. ¿Se guarda en el dispositivo algún historial de validaciones o el último resultado? Se propone no guardarlo.
8. Al girar la pantalla durante la validación, ¿se conserva el resultado en curso o se invita a escanear de nuevo?
