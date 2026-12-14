# Spec app/Alejandro/008: Compartir entrada

> **Estado**: Gate 1 aprobado (2026-12-13)
> **Fecha**: 2026-12-13
> **Trazabilidad**: HU-13; RF-17; RF-10 (una entrada solo se valida una vez); RNF-07 y RNF-09; CU-01
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/004-mis-entradas-y-historial/` (detalle de la entrada, donde vive el botón) y `specs/app/Alejandro/005-validacion-de-entradas-qr/` (validación del QR, que solo acepta la entrada una vez).
> **Issue de GitHub**: #52

## 1. Resumen y contexto

- **Objetivo**: que el cliente pueda enviar su entrada a otra persona como imagen (por WhatsApp u otra app), con todos los datos y el QR, para que esa persona pueda entrar al cine aunque no vayan juntos.
- **Actores**: ACT-02 Cliente. La entrada compartida la valida ACT-03 Trabajador con el QR, que solo se acepta la primera vez.
- **Alcance incluido**:
  - Botón «Compartir» en el detalle de la entrada.
  - Generación de una imagen de la entrada con película, sala, fecha, hora, asiento y QR.
  - Apertura del selector de aplicaciones del dispositivo con esa imagen adjunta.
  - Aviso claro si algo falla al generar o abrir el selector, sin bloquear la app.
- **Fuera de alcance**:
  - Cambios en la validación: «la entrada solo puede validarse una vez» ya lo cumple el backend (RF-10) y quien la use, la usa una vez.
  - Compartir enlaces, textos sin imagen, o guardar la imagen en la galería.
  - Enviar la entrada por correo desde el servidor o notificar al destinatario.
  - Cambios en `docs/spec/openapi.yaml`: el QR y los datos ya vienen en `Ticket`.

## 2. Requisitos funcionales

- **RF-17 (Compartir entrada)**: el cliente puede enviar a otra persona una imagen de su entrada, con el código QR, a través de otras aplicaciones como WhatsApp.

- **Detalle del botón**:
  - En el detalle de una entrada aparece «Compartir», junto a los datos y al QR.
  - Al pulsarlo se abre el selector de aplicaciones del dispositivo con una imagen de la entrada adjunta.
  - La imagen incluye la película, la sala, la fecha, la hora, el asiento y el QR.
  - La imagen es una tarjeta de la entrada, limpia y legible, no una captura de la pantalla con sus botones y avisos.
  - Se puede compartir también sin conexión si la entrada se ve desde la caché: la imagen se genera en el dispositivo.
  - El fichero temporal de la imagen se borra al salir de la pantalla, para no acumular QR en la caché.
  - Si la generación de la imagen o la apertura del selector fallan, se muestra un aviso con reintentar y la app sigue funcionando (RNF-07).

- **Entrada ya usada**: si la entrada ya se ha validado, el QR ya no sirve para entrar. El detalle explica que ya se usó y no ofrece compartirla.

- **Validaciones y feedback**: el botón solo aparece con una entrada cargada; mientras se genera la imagen se indica que se está preparando; no hay error técnico visible.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Compartir

- **Escenario 1: compartir una entrada válida**
  - **Dado** que un cliente abre el detalle de una entrada válida,
  - **Cuando** pulsa «Compartir»,
  - **Entonces** se abre el selector de aplicaciones del dispositivo con una imagen de la entrada adjunta (por ejemplo, para enviarla por WhatsApp).

- **Escenario 2: contenido de la imagen**
  - **Dado** que la entrada muestra película, sala, fecha, hora, asiento y QR,
  - **Cuando** se genera la imagen,
  - **Entonces** la imagen contiene esos seis datos y el QR se ve nítido y completo.

- **Escenario 3: entrada ya usada**
  - **Dado** que la entrada ya se validó,
  - **Cuando** el cliente abre su detalle,
  - **Entonces** se explica que ya se usó y no se ofrece compartirla.

- **Escenario 4: sin conexión**
  - **Dado** que la entrada se ve desde la caché sin conexión,
  - **Cuando** el cliente pulsa «Compartir»,
  - **Entonces** la imagen se genera igualmente y se abre el selector.

### 3.2 Errores y límites

- **Escenario 5: fallo al generar la imagen**
  - **Dado** que ocurre un error al preparar la imagen,
  - **Cuando** el cliente pulsa «Compartir»,
  - **Entonces** se muestra un aviso con reintentar y no se abre un selector vacío.

- **Escenario 6: la entrada compartida solo vale una vez**
  - **Dado** que el cliente comparte la imagen de su entrada,
  - **Cuando** el destinatario la presenta en el acceso y se valida,
  - **Entonces** la entrada queda usada y una segunda presentación (del cliente o del destinatario) se rechaza como «entrada ya usada».

- **Escenario 7: invitado o trabajador**
  - **Dado** que un invitado o un trabajador intenta abrir el detalle de la entrada,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** se bloquea como en las specs anteriores y no se puede compartir.

### 3.3 Accesibilidad (RNF-09)

- **Escenario 8: uso con lector de pantalla y fuente máxima**
  - **Dado** que el cliente usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre el detalle de la entrada,
  - **Entonces** el botón «Compartir» tiene descripción de contenido, mide al menos 48 dp, el estado de preparación se anuncia, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa los datos que ya trae `Ticket` (`movieTitle`, `cinemaName`, `hallName`, `startsAt`, `seat`, `qrCode`, `status`). La imagen se genera en el dispositivo y no se envía al servidor.

## 5. Casos límite y errores esperados

- El QR no se puede codificar (dato corrupto): se avisa y no se comparte una imagen sin QR legible.
- La fecha de la sesión no se puede interpretar: se muestra el texto tal cual, sin romper la pantalla.
- El cliente pulsa «Compartir» dos veces seguidas: solo se abre un selector.
- No hay ninguna aplicación para recibir la imagen: el selector del sistema lo indica; la app no se bloquea.
- La entrada deja de estar disponible mientras se prepara la imagen: se avisa con reintentar.
- Fuente del sistema al máximo: la imagen compartida mantiene su propio tamaño y el texto de la pantalla no se corta.
- Pantalla girada mientras se genera la imagen: el resultado no se pierde ni se abre dos veces el selector.

## 6. Verificación

- **App Android**:
  - Pruebas unitarias de los datos que se dibujan en la imagen (película, sala, fecha, hora, asiento y QR presentes) y de la intención de compartir (tipo de imagen, adjunto y permiso de lectura).
  - Pruebas de interfaz: el botón aparece con una entrada válida, no con una usada, y muestra el aviso de error con reintentar.
  - Prueba instrumentada de que la imagen generada no está vacía y contiene el QR (se puede comprobar el fichero PNG generado).
- **Accesibilidad (RNF-09)**: descripción del botón, 48 dp, estado anunciado y fuente máxima.
- **Casos de prueba de la memoria**: CP-09 (una entrada ya usada se rechaza al validarla de nuevo, que cubre el escenario 6) y se propone CP-17 («compartir la entrada y validarla desde el QR compartido») para la tabla, pendiente de acuerdo con Joel.

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-13 (todas las opciones recomendadas).

1. **Entradas usadas**: no se comparten; se explica que ya se usaron.
2. **Contenido de la imagen**: tarjeta limpia con los datos y el QR, sin el resto de la pantalla.
3. **Sin conexión**: se permite compartir con los datos de la caché.
4. **Fichero temporal**: se borra al salir de la pantalla.
