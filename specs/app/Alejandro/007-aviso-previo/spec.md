# Spec app/Alejandro/007: Aviso previo a la sesión

> **Estado**: Gate 1 aprobado (2026-12-13)
> **Fecha**: 2026-12-13
> **Trazabilidad**: HU-10; RF-12; RNF-07 y RNF-09; CU-01 (paso 8 y flujo alternativo 8a)
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/004-mis-entradas-y-historial/` (detalle de la entrada, donde vive el interruptor) y `specs/app/Alejandro/001-estructura-y-navegacion/` (rutas, sesión y cierre de sesión). No hay spec de backend para esta HU: el aviso es local al dispositivo.
> **Issue de GitHub**: #21

## 1. Resumen y contexto

- **Objetivo**: recordar al cliente, con una notificación una hora antes, que tiene una entrada para una sesión, para que no olvide la película y llegue a tiempo. El aviso está activado por defecto y se puede desactivar entrada a entrada.
- **Actores**: ACT-02 Cliente. El invitado no tiene entradas, así que solo aparece en el bloqueo de acceso habitual.
- **Alcance incluido**:
  - Programar un aviso local para cada entrada vigente de una sesión futura, exactamente una hora antes de su inicio.
  - Mostrar la notificación aunque la aplicación esté cerrada.
  - Interruptor «Avisarme antes de la sesión» por entrada en el detalle de la entrada, activado por defecto y recordado entre aperturas de la app.
  - Pedir el permiso de notificaciones y explicar qué ocurre si no se concede.
  - Cancelar el aviso al desactivarlo, al usar la entrada y al cerrar sesión.
  - No programar nada si la compra se hace con menos de una hora de margen.
- **Fuera de alcance**:
  - Notificaciones remotas enviadas por el servidor: el aviso lo programa la propia app en el dispositivo.
  - Cambios en `docs/spec/openapi.yaml`: la preferencia del interruptor es local y `Ticket` no gana campos.
  - Avisos de cambios de hora, cancelaciones o retrasos de la sesión.
  - Varios usuarios en el mismo dispositivo: al cerrar sesión se cancelan los avisos.
  - Personalización de sonido, vibración o canales más allá de uno propio de avisos de sesión.

## 2. Requisitos funcionales

- **RF-12 (Aviso previo a la sesión)**: el cliente recibe una notificación una hora antes del comienzo de una sesión para la que tiene entrada, informándole de que tiene una entrada para una película que empieza en una hora. El aviso está activado por defecto y el cliente puede activarlo o desactivarlo en cada entrada.

- **Programación del aviso**:
  - La hora del aviso es el inicio de la sesión menos una hora, contado en el mismo instante absoluto que `startsAt` del contrato.
  - Solo se programa para entradas vigentes (no usadas) de sesiones que empiezan al menos una hora después del momento de programar. Si el margen es menor, no se programa ningún aviso, la compra sigue siendo válida y no se muestra ningún error.
  - Los avisos se programan al comprar, al cargar las entradas y al activar el interruptor, de modo que una entrada nueva o recuperada tras volver a abrir la app siempre tiene su aviso si le corresponde.
  - Al abrir la app se reprograman los avisos de las entradas que sigan vigentes, por ejemplo tras reiniciar el dispositivo.
  - Si el cliente tiene varias entradas para la misma sesión, se programa un solo aviso por sesión, que se mantiene mientras al menos una de esas entradas lo tenga activo.

- **Interruptor por entrada**:
  - En el detalle de la entrada aparece «Avisarme antes de la sesión», activado por defecto.
  - Desactivarlo cancela el aviso de esa entrada; activarlo lo programa si aún quedan más de una hora.
  - La elección se recuerda para esa entrada entre aperturas de la app.
  - En entradas usadas o de sesiones ya empezadas el interruptor se muestra deshabilitado y se explica que ya no se puede avisar.

- **Permiso de notificaciones**:
  - Si el permiso no está concedido, se pide con una explicación de para qué sirve cuando el cliente entra en el detalle de una entrada.
  - Si se deniega, la aplicación sigue funcionando con normalidad y el detalle informa de que no se recibirán avisos, con la opción de abrir los ajustes del dispositivo.
  - Sin permiso no se programa ningún aviso.

- **Contenido y acción de la notificación**:
  - La notificación indica que hay una entrada para una película que empieza en una hora e incluye el título de la película.
  - Tocar la notificación abre el detalle de la entrada correspondiente si hay sesión iniciada; si no la hay, abre la app en el flujo habitual de acceso.

- **Cancelación**:
  - Al usar (validar) la entrada se cancela su aviso.
  - Al cerrar sesión se cancelan todos los avisos programados.
  - Al desactivar el interruptor se cancela el de esa entrada.

- **Validaciones y feedback**: no hay error visible por «demasiado tarde para avisar»; el interruptor desactivado se muestra sin aviso; la falta de permiso se informa en el detalle; nunca se deja la app bloqueada por un fallo al programar o cancelar un aviso (RNF-07).

## 3. Criterios de aceptación (Gherkin)

### 3.1 Aviso programado

- **Escenario 1: llega el aviso una hora antes, con la app cerrada**
  - **Dado** que un cliente tiene una entrada vigente para una sesión que empieza en más de una hora y el aviso está activado,
  - **Cuando** se cumple una hora antes del inicio, aun con la aplicación cerrada,
  - **Entonces** recibe una notificación que incluye el título de la película y avisa de que su sesión empieza en una hora. Si tiene varias entradas para esa sesión, recibe un solo aviso.

- **Escenario 2: compra con menos de una hora de margen**
  - **Dado** que el cliente compra una entrada para una sesión que empieza en menos de una hora,
  - **Cuando** termina la compra,
  - **Entonces** la compra se completa y no se programa ningún aviso.

- **Escenario 3: desactivar el aviso**
  - **Dado** que el cliente abre el detalle de una entrada de una sesión futura,
  - **Cuando** desactiva «Avisarme antes de la sesión»,
  - **Entonces** se cancela el aviso de esa entrada y no se vuelve a programar al reabrir la app.

- **Escenario 4: reactivar el aviso**
  - **Dado** que el aviso de una entrada está desactivado y la sesión empieza en más de una hora,
  - **Cuando** el cliente lo activa,
  - **Entonces** se programa el aviso para una hora antes del inicio.

### 3.2 Permiso y errores

- **Escenario 5: permiso de notificaciones denegado**
  - **Dado** que el cliente no ha concedido el permiso de notificaciones,
  - **Cuando** entra en el detalle de una entrada,
  - **Entonces** la app le explica que no recibirá avisos, ofrece abrir los ajustes y sigue funcionando sin errores.

- **Escenario 6: la entrada se usa antes del aviso**
  - **Dado** que una entrada tiene un aviso programado,
  - **Cuando** la entrada se valida antes de la hora del aviso,
  - **Entonces** el aviso se cancela y no se muestra.

- **Escenario 7: cierre de sesión**
  - **Dado** que hay avisos programados,
  - **Cuando** el cliente cierra sesión,
  - **Entonces** se cancelan todos los avisos y no llega ninguno después.

- **Escenario 8: reinicio del dispositivo**
  - **Dado** que el cliente había programado avisos y el dispositivo se ha reiniciado,
  - **Cuando** vuelve a abrir la app con la misma sesión,
  - **Entonces** se reprograman los avisos de las entradas que aún no han empezado ni se han usado.

### 3.3 Detalle de la entrada

- **Escenario 9: sesión ya empezada o entrada usada**
  - **Dado** que el cliente abre una entrada ya usada o de una sesión que ha empezado,
  - **Cuando** ve el interruptor,
  - **Entonces** se muestra deshabilitado y se explica que ya no se puede avisar.

- **Escenario 10: tocar la notificación**
  - **Dado** que llega la notificación de una entrada,
  - **Cuando** el cliente la toca,
  - **Entonces** se abre el detalle de esa entrada si hay sesión iniciada.

### 3.4 Accesibilidad (RNF-09)

- **Escenario 11: uso con lector de pantalla y fuente máxima**
  - **Dado** que el cliente usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre el detalle de la entrada y el mensaje de permiso,
  - **Entonces** el interruptor tiene etiqueta y estado anunciados, las áreas táctiles miden al menos 48 dp, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa los datos de `Ticket` (`id`, `movieTitle`, `startsAt`, `status`) que ya devuelven `GET /me/tickets` y `GET /me/purchases`, y guarda el interruptor como preferencia local del dispositivo. Si el equipo decidiera sincronizar la preferencia entre dispositivos, sería un cambio de contrato aparte aprobado por los dos miembros.

## 5. Casos límite y errores esperados

- Aviso que coincide con el momento de compra (margen justo de una hora): no se programa si ya no quedan más de una hora.
- Reloj o zona horaria del dispositivo distintos de los del cine: el aviso se calcula sobre el instante de `startsAt`, no sobre la hora mostrada.
- Cambio de hora oficial entre el momento de programar y el aviso.
- Entrada validada justo antes de la hora del aviso.
- Permiso concedido y revocado después: el aviso no se muestra y el detalle vuelve a informar.
- Varias entradas de la misma sesión: no deben producir notificaciones duplicadas para el mismo aviso.
- Reinicio del dispositivo: los avisos se reprograman al abrir la app.
- Cierre de la app justo después de comprar: el aviso ya programado debe seguir vivo.
- Fallo al programar o cancelar un aviso (por ejemplo, sin permiso del sistema): la app no se bloquea ni muestra un error técnico.

## 6. Verificación

- **App Android**:
  - Pruebas unitarias del cálculo de la hora del aviso, de la decisión de programar o no (margen, entrada usada, sesión empezada) y del interruptor por entrada, con un programador de avisos falso.
  - Pruebas unitarias de la cancelación al desactivar, usar la entrada y cerrar sesión.
  - Pruebas de interfaz del interruptor en el detalle (activado por defecto, deshabilitado en entradas no vigentes) y del mensaje de permiso denegado.
  - Prueba instrumentada de que la notificación se construye con el título de la película y abre el detalle de la entrada.
- **Accesibilidad (RNF-09)**: etiqueta y estado del interruptor anunciados, 48 dp, contraste y fuente máxima.
- **Casos de prueba de la memoria**: CP-10, CP-11 y CP-13.

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-13 (todas las opciones recomendadas).

1. **Varias entradas de la misma sesión**: una sola notificación por sesión, mientras al menos una de sus entradas tenga el aviso activo.
2. **Tocar la notificación**: abre el detalle de la entrada correspondiente si hay sesión iniciada; si no, el flujo habitual de acceso.
3. **Entradas usadas o de sesiones ya empezadas**: el interruptor se muestra deshabilitado con una explicación.
4. **Permiso de notificaciones**: se pide con explicación al abrir el detalle de una entrada, no tras la compra.
