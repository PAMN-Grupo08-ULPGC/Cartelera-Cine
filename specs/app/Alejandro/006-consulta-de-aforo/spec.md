# Spec app/Alejandro/006: Consulta de aforo

> **Estado**: Gate 1 aprobado (2026-12-12)
> **Fecha**: 2026-12-12
> **Trazabilidad**: HU-11; RF-14; RNF-02, RNF-07 y RNF-09; CU-02.
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: `specs/app/Alejandro/001-estructura-y-navegacion/` (rutas de trabajador, control por rol y placeholder de aforo), `specs/app/Alejandro/003-detalle-de-pelicula-y-sesiones/` (patrón de sesiones agrupadas por día y formateo de horas) y `specs/app/Alejandro/005-validacion-de-entradas-qr/` (el resultado de una validación válida trae película, cine, sala, hora y `showtimeId`, y desde ahí se abre el aforo).
> **Specs de la misma HU en otras capas**: ninguna todavía. Las rutas `GET /cinemas/{cinemaId}/showtimes` y `GET /showtimes/{showtimeId}/occupancy` están en `docs/spec/openapi.yaml`, pero no tienen spec de backend redactada ni implementación en `develop`.
> **Issue de GitHub**: #50

## 1. Resumen y contexto

- **Objetivo**: que un trabajador consulte el aforo de una sesión —desde el resultado de una validación o eligiendo cine y día— y vea las cifras actualizarse solas mientras la pantalla está visible, para saber cuántos espectadores han entrado y cuántos faltan por llegar.
- **Actores**: ACT-03 Trabajador. ACT-01 Invitado y ACT-02 Cliente aparecen solo en el bloqueo de acceso y el desvío al inicio de sesión.
- **Alcance incluido**:
  - Acceso al aforo desde el resultado de una validación válida, reutilizando el contexto que ese resultado ya conoce (película, cine, sala, hora y `showtimeId`).
  - Consulta general: elección de cine (con el cine activo preseleccionado y un selector para cambiarlo) y de día (hoy por defecto, con día anterior y siguiente), lista de sesiones de ese cine y día, y apertura del aforo de una sesión.
  - Datos del aforo: capacidad de la sala, entradas vendidas, entradas validadas y cuántos faltan por llegar (`soldCount - validatedCount`).
  - Refresco automático cada 30 segundos mientras la pantalla está visible en primer plano; se detiene al salir de la pantalla o al pasar la app a segundo plano, y se reanuda al volver.
  - Refresco al abrir la pantalla, al volver a ella (incluido el regreso desde un resultado de validación) y manualmente con un botón y con el gesto de tirar para actualizar.
  - Hora de la última actualización correcta, para no confundir cifras antiguas con actuales.
  - Nunca hay dos peticiones de aforo a la vez: si la anterior no ha respondido, se espera.
  - Si el refresco automático falla, se mantienen las últimas cifras con un aviso discreto y se reintenta en el siguiente ciclo.
  - Estados de carga, éxito, lista de sesiones vacía (no es error), cine o sesión no encontrada (`404`), error de red con reintentar, `401` y `403`.
  - Acceso exclusivo para trabajadores y accesibilidad conforme a RNF-09.
  - Botón «Aforo» en la pantalla de escaneo para abrir la consulta general.
- **Fuera de alcance**:
  - La implementación de las rutas en el backend.
  - Guardar el aforo sin conexión: no hay caché; HU-11 pide un aviso con reintentar.
  - Añadir película, sala o hora al esquema `Occupancy`: se reutiliza el contexto ya conocido (decisión 1).
  - Histórico de aforo, estadísticas, exportación o comparación entre días.
  - La validación de entradas (spec 005), el perfil del trabajador y el panel de administración.
  - La apariencia, la disposición visual y las librerías. La elección de día no añade ninguna librería nueva.

## 2. Requisitos funcionales

- **RF-14 (Consulta de aforo)**: el trabajador consulta, para cada sesión, cuántas entradas se han vendido y cuántas se han validado respecto a la capacidad de la sala. Se muestran la capacidad, las vendidas y las validadas de la sesión elegida; al validar una entrada, el número de validadas se actualiza. Los «que faltan por llegar» se calculan como vendidas menos validadas, sin añadir campos al contrato. La pantalla es solo para trabajadores: si no hay sesión iniciada, se aplica el flujo de acceso de la spec 001; un cliente que intente abrirla es bloqueado y vuelve a la pantalla inicial de su rol.

- **Dos formas de llegar al aforo**:
  - **Desde el resultado de una validación válida (spec 005)**: el resultado ya conoce la película, el cine, la sala, la hora y el `showtimeId`; al abrir el aforo se muestran esos datos y se añaden las cifras que responde el servidor. No se piden datos nuevos al contrato.
  - **Desde la consulta general**: el trabajador elige un cine y un día, ve la lista de sesiones de ese cine y día y abre el aforo de una. El contexto de la sesión (película, sala y hora) y el nombre del cine salen de la lista de sesiones y de la selección de cine.

- **Cine y día**:
  - El cine activo de la cartelera aparece preseleccionado; el selector permite cambiarlo. Si no hay cine activo guardado, se usa el primero que devuelve el servidor; si no hay ninguno, se muestra el error correspondiente.
  - El día por defecto es hoy, contado en la hora local del cine según el contrato. Las flechas permiten ir al día anterior y al siguiente sin límite y recargan las sesiones al cambiar. Las etiquetas son «Hoy», «Mañana» o el día de la semana con su fecha.
  - Al cambiar de cine se mantiene el día elegido y se recargan las sesiones de ese cine.
  - Una lista vacía no es un error: se informa de que no hay sesiones ese día y se puede cambiar de cine o de día.
  - Las sesiones se muestran ordenadas por hora de inicio, con película, sala y hora. Se incluyen las que ya han empezado o terminado ese día, tal como define el contrato.

- **Refresco y actualización**:
  - Mientras la pantalla del aforo está visible en primer plano, se vuelve a pedir el aforo cada **30 segundos**. Al salir de la pantalla o pasar la app a segundo plano, el refresco se detiene; al volver, se actualiza de inmediato y se reanuda el ciclo.
  - También se actualiza al abrir la pantalla, al volver a ella y manualmente con un botón de actualizar en la cabecera y con el gesto de tirar para actualizar.
  - Nunca se lanzan dos peticiones de aforo a la vez. Si una petición sigue en curso, se espera a que termine; mientras tanto, la actualización manual se indica como en curso y no duplica la petición.
  - Se muestra la hora local de la última actualización correcta, con minutos y segundos. Si una actualización falla, la hora no cambia.
  - Si el refresco automático falla, se conservan las últimas cifras buenas, se muestra un aviso discreto de que no se pudo actualizar y se reintenta en el siguiente ciclo. La actualización manual sigue disponible. Si aún no hay cifras (fallo en la primera carga), se muestra el estado de error con reintentar.
  - Los «que faltan por llegar» se calculan como `soldCount - validatedCount`. Nunca se muestra un número negativo: si el servidor devolviera más validadas que vendidas, se muestra 0 y se mantienen el resto de cifras.

- **Errores y sesión**:
  - Sin conexión no hay caché: se muestra un aviso de que se necesita conexión para consultar el aforo, con la opción de reintentar (HU-11).
  - Un `404` de cine informa de que el cine no existe o ya no está disponible y permite elegir otro. Un `404` de sesión informa de que la sesión no existe y permite volver; en ese caso se detiene el refresco automático de esa sesión.
  - Un `401` lleva al inicio de sesión; un `403` lleva al inicio del rol, siguiendo la spec 001.
  - Nunca se deja la pantalla en blanco y la red no bloquea el hilo principal (RNF-02, RNF-07).

- **Navegación y acceso**:
  - La consulta general se abre con un botón «Aforo» en la pantalla de escaneo, en una ruta de trabajador propia. El aforo de una sesión concreta sigue en la ruta `worker/occupancy/{showtimeId}` de la spec 001.
  - Se sustituye el placeholder de aforo en la navegación. No se cambia el control por rol: cliente e invitado quedan bloqueados como en las specs anteriores.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Aforo desde el resultado de una validación

- **Escenario 1: abrir el aforo tras validar una entrada**
  - **Dado** que un trabajador tiene en pantalla el resultado de una validación válida con película, cine, sala, hora y `showtimeId`,
  - **Cuando** pulsa «Ver aforo»,
  - **Entonces** se abre el aforo de esa sesión, se muestra el contexto que ya conocía el resultado y, tras un indicador de carga, aparecen la capacidad, las vendidas, las validadas y cuántos faltan por llegar, con la hora de la última actualización.

- **Escenario 2: la validación recién hecha se refleja en el aforo**
  - **Dado** que el trabajador acaba de validar una entrada y abre el aforo de esa sesión,
  - **Cuando** el servidor responde,
  - **Entonces** el número de validadas incluye esa entrada y los que faltan por llegar son las vendidas menos las validadas.

### 3.2 Consulta general de sesiones

- **Escenario 3: abrir la consulta general**
  - **Dado** que un trabajador autenticado está en la pantalla de escaneo,
  - **Cuando** pulsa «Aforo»,
  - **Entonces** se abre la consulta con el cine activo preseleccionado y el día de hoy, se muestra un indicador de carga y, al responder el servidor, la lista de sesiones de ese cine y día ordenada por hora, con película, sala y hora.

- **Escenario 4: cambiar de cine**
  - **Dado** que la consulta muestra las sesiones de un cine,
  - **Cuando** el trabajador elige otro cine en el selector,
  - **Entonces** se recargan las sesiones del mismo día para el cine elegido y el selector muestra el cine nuevo.

- **Escenario 5: cambiar de día**
  - **Dado** que la consulta muestra un día,
  - **Cuando** el trabajador pulsa el día anterior o el siguiente,
  - **Entonces** se recargan las sesiones de ese día, la etiqueta muestra «Hoy», «Mañana» o el día con su fecha, y el día elegido se mantiene si después cambia de cine.

- **Escenario 6: día sin sesiones**
  - **Dado** que el cine elegido no tiene sesiones ese día,
  - **Cuando** responde el servidor,
  - **Entonces** se muestra un mensaje de que no hay sesiones ese día, no se trata como error y el trabajador puede cambiar de cine o de día.

- **Escenario 7: abrir el aforo de una sesión de la lista**
  - **Dado** que la lista muestra una sesión,
  - **Cuando** el trabajador la selecciona,
  - **Entonces** se abre el aforo de esa sesión con la película, el nombre del cine, la sala y la hora de la lista, y se cargan la capacidad, las vendidas y las validadas.

### 3.3 Aforo y refresco

- **Escenario 8: cifras del aforo**
  - **Dado** que el servidor responde para una sesión con capacidad 180, 124 vendidas y 87 validadas,
  - **Cuando** se muestra el aforo,
  - **Entonces** se ven la capacidad 180, las vendidas 124, las validadas 87 y 37 por llegar, y la hora de la última actualización.

- **Escenario 9: refresco automático en primer plano**
  - **Dado** que el aforo está visible y la app en primer plano,
  - **Cuando** pasan 30 segundos,
  - **Entonces** se vuelve a pedir el aforo sin que el trabajador haga nada, y las cifras y la hora de actualización se actualizan si la respuesta es correcta.

- **Escenario 10: parada y reanudación del refresco**
  - **Dado** que el aforo está visible con el refresco automático activo,
  - **Cuando** el trabajador sale de la pantalla o pasa la app a segundo plano,
  - **Entonces** el refresco automático se detiene; al volver a la pantalla y a primer plano, se actualiza de inmediato y se reanuda el ciclo de 30 segundos.

- **Escenario 11: sin peticiones simultáneas**
  - **Dado** que hay una petición de aforo en curso,
  - **Cuando** llega el turno del refresco automático o el trabajador pide actualizar a mano,
  - **Entonces** no se lanza otra petición, se espera a que termine la anterior y la actualización manual se muestra como en curso sin duplicarla.

- **Escenario 12: actualización manual y hora de la última actualización**
  - **Dado** que el aforo muestra unas cifras,
  - **Cuando** el trabajador pulsa el botón de actualizar o tira para actualizar,
  - **Entonces** se pide el aforo una sola vez, se actualizan las cifras y la hora de la última actualización correcta, y nunca se muestra una hora anterior a la última respuesta buena.

- **Escenario 13: fallo del refresco automático**
  - **Dado** que el aforo ya muestra cifras y el refresco automático falla por falta de conexión o error del servidor,
  - **Cuando** se produce el fallo,
  - **Entonces** se mantienen las últimas cifras y su hora, aparece un aviso discreto de que no se pudo actualizar y se vuelve a intentar en el siguiente ciclo; cuando una actualización funciona, el aviso desaparece y la hora se actualiza.

### 3.4 Errores, sesión y acceso

- **Escenario 14: primera carga sin conexión**
  - **Dado** que el trabajador abre el aforo sin conexión y aún no hay cifras,
  - **Cuando** falla la petición,
  - **Entonces** se muestra un aviso de que se necesita conexión para consultar el aforo, con reintentar; no se muestran cifras guardadas porque no hay caché.

- **Escenario 15: cine o sesión no encontrados**
  - **Dado** que el servidor responde `404` al consultar las sesiones de un cine o el aforo de una sesión,
  - **Cuando** la app recibe la respuesta,
  - **Entonces** se informa de que el cine o la sesión no existe, se ofrece elegir otro cine o volver, y en el aforo de una sesión inexistente se detiene el refresco automático.

- **Escenario 16: sesión caducada o sin permisos**
  - **Dado** que la petición responde `401` o `403`,
  - **Cuando** la app recibe la respuesta,
  - **Entonces** un `401` lleva al inicio de sesión y un `403` lleva al inicio del rol, siguiendo la spec 001.

- **Escenario 17: cliente o invitado intenta abrir el aforo**
  - **Dado** que un cliente autenticado o un invitado intenta acceder a la consulta o al aforo,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** se bloquea el destino: el invitado es invitado a iniciar sesión y el cliente vuelve a la pantalla inicial de su rol, sin cambiar el control por rol de las specs anteriores.

### 3.5 Accesibilidad (RNF-09)

- **Escenario 18: uso con lector de pantalla y fuente máxima**
  - **Dado** que el trabajador usa el lector de pantalla o el tamaño de fuente del sistema al máximo,
  - **Cuando** recorre la consulta de sesiones y el aforo,
  - **Entonces** las cifras y la hora de actualización tienen descripción de contenido suficiente, el aviso de fallo y el estado de carga se anuncian, las áreas táctiles miden al menos 48 dp, el contraste es suficiente y no hay texto cortado.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa:

- `GET /cinemas` para el selector de cine y, si no hay cine activo guardado, para elegir el primero.
- `GET /cinemas/{cinemaId}/showtimes` con el parámetro opcional `date` (formato `date`, por ejemplo `2026-12-05`) →
  - `200` con una lista de `CinemaShowtime` (`id`, `movieTitle`, `hallName`, `startsAt`); lista vacía si no hay sesiones.
  - `400` (`/problems/validation-failed`), `401` (`/problems/unauthenticated`), `403` (`/problems/forbidden`) y `404` (`/problems/not-found`) con `ProblemDetail`.
- `GET /showtimes/{showtimeId}/occupancy` →
  - `200` con `Occupancy` (`showtimeId`, `capacity`, `soldCount`, `validatedCount`).
  - `401`, `403` y `404` con `ProblemDetail`.

`Occupancy` no incluye película, cine, sala ni hora. Por eso el contexto se reutiliza del resultado de la validación o de la lista de sesiones, sin inventar campos nuevos. Si en el futuro el equipo decide que el servidor devuelva ese contexto, el cambio del contrato se propone aparte y lo aprueban los dos miembros antes de implementarlo.

El día se envía como fecha y el backend lo cuenta en la hora local del cine. La app muestra las horas en la zona del dispositivo; se supone que el trabajador está en la zona del cine.

## 5. Casos límite

- El cine activo guardado ya no existe o el servidor no devuelve cines.
- Cambio de cine o de día mientras hay una petición en curso.
- Cambio de día justo a medianoche, mientras la pantalla está abierta.
- La sesión empieza o termina mientras se está viendo el aforo.
- Reloj o zona horaria del dispositivo distintos de los del cine.
- Respuesta lenta que coincide con el turno de refresco o con una actualización manual.
- Varios fallos consecutivos del refresco automático y recuperación posterior de la red.
- La sesión deja de existir durante el refresco (`404`).
- Cifras incoherentes del servidor (más validadas que vendidas).
- Pantalla girada o app pasada a segundo plano durante una petición.
- Token caducado (`401`) o rol sin permiso (`403`).
- Lector de pantalla y fuente del sistema al máximo sobre la lista de sesiones y las cifras.

## 6. Verificación

- **App Android**:
  - Pruebas unitarias del mapeo de `CinemaShowtime` y `Occupancy`, de los estados de la consulta (carga, éxito, lista vacía, `404`, red, `401/403`) y del cálculo de los que faltan por llegar, incluido el caso de cifras incoherentes.
  - Pruebas del refresco: ciclo de 30 segundos con un reloj o planificador falso, parada al salir o pasar a segundo plano, reanudación al volver, ausencia de peticiones simultáneas, actualización manual y conservación de las últimas cifras con aviso tras un fallo.
  - Pruebas de interfaz: lista de sesiones con cambio de cine y de día, lista vacía, aforo con contexto desde la validación y desde la lista, aviso de fallo con reintentar y accesibilidad.
- **Accesibilidad (RNF-09)**: áreas táctiles de 48 dp, descripciones de contenido, avisos anunciados y texto legible con la fuente del sistema al máximo.
- **Casos de prueba de la memoria**: la tabla actual (`CP-01` a `CP-15`) no tiene un caso para RF-14. Se propone añadir `CP-16` («Consultar el aforo de una sesión, validar una entrada y comprobar que suben las validadas y bajan los que faltan por llegar»), pendiente de acuerdo con Joel; no se modifica `docs/memoria/memoria.tex` sin aprobación.
- **Rutas aún sin backend en `develop`**: se prueban manualmente con el servidor simulado del contrato (Prism, `app/AGENTS.md`) y después con el backend real.

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-12 (todas las opciones recomendadas).

1. **Contexto del aforo desde una validación**: se reutiliza el contexto que ya conoce el resultado (película, cine, sala, hora y `showtimeId`) y el aforo solo añade las cifras; no se toca el contrato.
2. **Elección de cine**: el cine activo de la cartelera aparece preseleccionado y un selector permite cambiarlo. Si no hay cine activo guardado, se usa el primero del servidor.
3. **Elección de día**: hoy por defecto y flechas de día anterior y siguiente, sin librería nueva; etiquetas «Hoy», «Mañana» o el día con su fecha, manteniendo el día al cambiar de cine.
4. **Intervalo de refresco**: 30 segundos mientras la pantalla está visible en primer plano; se detiene al salir o pasar a segundo plano y se reanuda al volver.
5. **Fallos del refresco automático**: se mantienen las últimas cifras con un aviso discreto y se reintenta en el siguiente ciclo; la actualización manual sigue disponible. Sin cifras previas, error con reintentar.
6. **Actualización manual**: botón en la cabecera y gesto de tirar para actualizar.
7. **Entrada a la consulta general**: botón «Aforo» en la pantalla de escaneo, con una ruta de trabajador propia para la consulta; el detalle sigue en `worker/occupancy/{showtimeId}` y el control por rol no cambia.
8. **Faltan por llegar**: `soldCount - validatedCount`, sin campos nuevos en el contrato; si el resultado es negativo, se muestra 0.
9. **Sin conexión**: no hay caché del aforo; aviso con reintentar (HU-11).
10. **`404`**: el cine inexistente permite elegir otro; la sesión inexistente permite volver y detiene el refresco automático de esa sesión.
