# Spec app/Alejandro/002: Cartelera y selección de cine

> **Estado**: Gate 1 aprobado (2026-12-09)
> **Fecha**: 2026-12-09
> **Trazabilidad**: HU-04; RF-04, RF-05 y RF-13; RNF-06, RNF-07 y RNF-09.
> **Capa**: app · **Persona**: Alejandro
> **Spec previa relacionada**: `specs/app/Alejandro/001-estructura-y-navegacion/`
> **Specs de la misma HU en otras capas**: ninguna todavía. El catálogo
> (`GET /cinemas`, `GET /cinemas/{cinemaId}/movies`) está definido en
> `docs/spec/openapi.yaml`, pero no tiene spec de backend redactada.
> **Issues de GitHub**: #15 (HU-04, consulta y búsqueda) y #23 (RF-13, cine más
> cercano y cambio de cine).

## 1. Resumen y contexto

- **Objetivo**: que cualquier persona, con o sin sesión, vea la cartelera del cine
  que le corresponde, encuentre una película por título o género y pueda cambiar
  de cine, también sin conexión con la última cartelera guardada.
- **Actores**: ACT-01 Invitado y ACT-02 Cliente. El trabajador no usa esta pantalla
  como destino principal.
- **Alcance incluido**:
  - Carga de la cartelera del cine seleccionado con indicador de carga.
  - Selección del cine más cercano si hay permiso de ubicación.
  - Selector de cine y cambio manual en cualquier momento.
  - Búsqueda por título y filtro por género en la propia app.
  - Caché local de la última cartelera y aviso al mostrarla sin conexión.
  - Estado de error con reintentar cuando no hay caché ni conexión.
  - Acceso a la cartelera sin sesión; el resto de acciones se remiten a 001.
- **Fuera de alcance**:
  - Detalle de película y sesiones (spec 003), asientos, pago y entradas.
  - Cálculo de distancias en el servidor: la ubicación no se envía al backend.
  - Apariencia, disposición visual, librerías de ubicación o de almacenamiento.
  - Gestión del permiso de ubicación en los ajustes del sistema.

## 2. Requisitos funcionales

- **RF-04 (Cartelera)**: mostrar las películas con sesiones disponibles del cine
  seleccionado, obtenidas de `GET /cinemas/{cinemaId}/movies`, con indicador
  durante la consulta. Sin conexión, mostrar la última cartelera guardada con un
  aviso; sin caché ni conexión, un estado de error con reintentar. La caché guarda
  la última cartelera mostrada junto con el cine al que pertenece y la lista de
  cines. Es accesible sin iniciar sesión.
- **RF-05 (Búsqueda y filtrado)**: filtrar la lista al escribir, por título y por
  género, sin distinguir mayúsculas ni tildes. Si no hay coincidencias, mostrar
  «No hay películas que coincidan». El filtro por género se construye con los
  géneros presentes en la cartelera cargada. Al cambiar de cine se limpian el
  texto de búsqueda y el género elegido.
- **RF-13 (Cine más cercano y cambio de cine)**: al abrir, solicitar el permiso de
  ubicación; si se concede, seleccionar el cine más cercano usando las
  coordenadas de `GET /cinemas`. El permiso se solicita la primera vez que la app
  lo necesita y, si se deniega, no se vuelve a insistir en cada apertura. Si se
  deniega o no hay ubicación, la app sigue funcionando y muestra el selector de
  cine, con el primero de la lista preseleccionado para no dejar la cartelera
  vacía. El cambio manual de cine actualiza la cartelera y se guarda, de modo que
  prevalece sobre la ubicación también entre aperturas de la app. Es accesible sin
  iniciar sesión.
- **Validaciones y feedback**: mensajes diferenciados para carga, lista vacía,
  sin coincidencias, caché, error y reintento; nunca se deja la pantalla en blanco.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Carga y selección de cine

- **Escenario 1: apertura con permiso de ubicación concedido**
  - **Dado** que la persona abre la app y aún no ha decidido sobre el permiso de
    ubicación,
  - **Cuando** concede el permiso y la app obtiene su posición y la lista de cines,
  - **Entonces** selecciona el cine más cercano y muestra su cartelera.

- **Escenario 2: permiso de ubicación denegado o ubicación no disponible**
  - **Dado** que la persona abre la app,
  - **Cuando** deniega el permiso o no se puede obtener la ubicación,
  - **Entonces** la app sigue funcionando, preselecciona el primer cine de la
    lista y deja el selector de cine visible para que elija otro.

- **Escenario 3: cambio manual de cine**
  - **Dado** que hay una cartelera visible de un cine,
  - **Cuando** la persona elige otro cine en el selector,
  - **Entonces** se limpian la búsqueda y el género, se muestra un indicador de
    carga y, al terminar, la cartelera del cine elegido.

- **Escenario 4: la elección manual prevalece**
  - **Dado** que la persona ha elegido un cine distinto del más cercano,
  - **Cuando** vuelve a abrir la app o recarga la cartelera,
  - **Entonces** se mantiene el cine elegido y no se vuelve al más cercano.

- **Escenario 5: cine sin películas disponibles**
  - **Dado** que el cine seleccionado no tiene sesiones futuras,
  - **Cuando** termina la carga,
  - **Entonces** se muestra un mensaje de cartelera vacía, distinto del de la
    búsqueda sin coincidencias.

### 3.2 Búsqueda y filtrado

- **Escenario 6: búsqueda por título**
  - **Dado** que hay una cartelera visible,
  - **Cuando** la persona escribe parte de un título,
  - **Entonces** la lista se reduce al instante a las películas cuyo título
    contiene ese texto, sin distinguir mayúsculas ni tildes.

- **Escenario 7: filtro por género combinado con la búsqueda**
  - **Dado** que hay una cartelera visible,
  - **Cuando** la persona elige uno de los géneros presentes en la cartelera,
  - **Entonces** solo se muestran las películas de ese género que además cumplan
    el texto de búsqueda, si lo hay.

- **Escenario 8: sin coincidencias**
  - **Dado** que hay una cartelera visible,
  - **Cuando** la búsqueda o el filtro no dejan ninguna película,
  - **Entonces** se muestra «No hay películas que coincidan» y se puede limpiar
    la búsqueda o el filtro.

### 3.3 Sin conexión y errores

- **Escenario 9: sin conexión con cartelera guardada**
  - **Dado** que la persona consultó antes una cartelera,
  - **Cuando** abre la app sin conexión,
  - **Entonces** se muestra la última cartelera guardada, indicando de qué cine
    son los datos, con un aviso de que no hay conexión y sin cerrar la app; la
    búsqueda, el género y el selector de cine siguen funcionando sobre lo guardado.

- **Escenario 10: sin conexión y cambio a un cine sin cartelera guardada**
  - **Dado** que la app muestra datos guardados y no hay conexión,
  - **Cuando** la persona elige un cine cuya cartelera no está guardada,
  - **Entonces** se muestra un aviso de que ese cine no está disponible sin
    conexión y se ofrece reintentar cuando vuelva la red, sin cerrar la app.

- **Escenario 11: sin conexión y sin cartelera guardada**
  - **Dado** que la persona nunca ha consultado la cartelera o no hay datos
    guardados,
  - **Cuando** abre la app sin conexión,
  - **Entonces** se muestra un estado de error con opción de reintentar.

- **Escenario 12: reintento correcto**
  - **Dado** que se muestra el estado de error por falta de conexión,
  - **Cuando** vuelve la conexión y la persona pulsa reintentar,
  - **Entonces** se carga la cartelera y desaparece el error.

- **Escenario 13: fallo al recargar con caché disponible**
  - **Dado** que hay una cartelera visible y la recarga falla por red,
  - **Cuando** la app no puede obtener datos nuevos,
  - **Entonces** mantiene la cartelera mostrada, avisa de que son datos guardados
    y permite reintentar.

### 3.4 Acceso y navegación

- **Escenario 14: acceso sin sesión**
  - **Dado** que la persona no ha iniciado sesión,
  - **Cuando** abre la app,
  - **Entonces** ve la cartelera y puede buscar, filtrar y cambiar de cine.

- **Escenario 15: invitado intenta abrir una película**
  - **Dado** que un invitado está en la cartelera,
  - **Cuando** selecciona una película,
  - **Entonces** se aplica el flujo de acceso de
    `001-estructura-y-navegacion` (escenario 3) y, si se autentica como cliente,
    continúa hacia el detalle de esa película.

## 4. Contrato asociado

Esta spec no añade ni modifica `docs/spec/openapi.yaml`. Usa:

- `GET /cinemas` → lista de cines con `id`, `name`, `address`, `latitude` y
  `longitude`. Sin autenticación.
- `GET /cinemas/{cinemaId}/movies` → `MovieSummary[]` con `id`, `title`, `genre`,
  `durationMinutes`, `ageRating` y `posterUrl`. Sin autenticación. Lista vacía si
  no hay sesiones.
- Búsqueda por título y filtro por género: en la app, sobre la lista recibida.
- Detalle de película (`GET /cinemas/{cinemaId}/movies/{movieId}`): spec 003.

## 5. Casos límite

- Permiso de ubicación concedido pero ubicación lenta, desactivada o imposible.
- Lista de cines vacía o fallo al obtenerla.
- Cambio de cine sin conexión a un cine cuya cartelera no está guardada.
- Búsqueda con espacios, solo tildes o caracteres especiales.
- Títulos largos o repetidos que no caben en una línea.
- Películas con género vacío o distinto de los géneros habituales.
- Caché antigua de un cine que ya no tiene sesiones.
- Cambio de cine mientras hay una búsqueda escrita.

## 6. Verificación

- **App Android**: pruebas unitarias de la lógica de búsqueda (mayúsculas,
  tildes, combinación con género), de la elección del cine más cercano con
  coordenadas de prueba y de los estados de la cartelera (carga, vacío, caché,
  error). Pruebas de interfaz para el selector de cine y el aviso de caché.
- **Accesibilidad (RNF-09)**: áreas táctiles de 48 dp, descripciones de contenido
  en pósteres y controles, contraste suficiente y texto legible con el tamaño de
  fuente del sistema al máximo.
- **Casos de prueba de la memoria**: CP-03 (cartelera sin sesión), CP-04 (caché
  en modo avión) y CP-12 (permiso denegado y selector de cine).

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-09 y aprobadas en el Gate 1.

1. **Una sola spec para #15 y #23.** Comparten pantalla y origen de datos; el cine
   seleccionado determina la cartelera y separarlas duplicaría los escenarios de
   carga y caché.
2. **La elección manual de cine se guarda y prevalece entre aperturas** hasta que
   la persona la cambie, no solo durante la sesión de uso.
3. **El permiso de ubicación se pide la primera vez que hace falta**; si se
   deniega, no se insiste en cada apertura.
4. **Si se deniega el permiso, se preselecciona el primer cine** de la lista y se
   deja el selector visible, para no mostrar una pantalla vacía.
5. **La caché guarda la última cartelera mostrada**, con el cine al que pertenece
   y la lista de cines; así el aviso puede indicar de qué cine son los datos.
6. **Sin conexión se puede buscar, filtrar y cambiar de cine** sobre los datos
   guardados; un cine sin cartelera guardada muestra aviso y opción de reintentar.
7. **Al cambiar de cine se limpian la búsqueda y el género**, para que la nueva
   cartelera se vea completa.
8. **El filtro de género se construye con los géneros presentes en la cartelera**
   cargada, para no ofrecer filtros que no darían resultados.
9. **Si la cartelera guardada pertenece a un cine que ya no está en la lista
   actual, se descarta** y se pide elegir otro cine; no se muestran datos de un
   cine que ya no existe. (Aclarada después del Gate 1, el 2026-12-09.)
