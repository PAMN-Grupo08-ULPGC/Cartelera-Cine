# Spec 001: Infraestructura base del backend

> **Estado**: Gates 1, 2 y 3 aprobados (2026-12-01). Implementada: T1.1–T4.1 hechas; spec validada por el Revisor (2026-12-03); pendiente el PR final.  
> **Fecha**: 2026-12-01  
> **Trazabilidad**: RNF-01 · RNF-03 · RNF-04 · RNF-05 · RNF-07 · RNF-10 (según `docs/memoria/memoria.tex`) · ADR-013 a ADR-021 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna (infraestructura base)  
> **Issue de GitHub**: #58

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: dejar el servidor listo para que cada historia de usuario solo tenga que añadir su lógica. Todas comparten la misma base de datos, la misma forma de responder a los errores y la misma manera de saber quién hace la petición y qué puede hacer. Si esto se resuelve una sola vez, las HU se pueden repartir entre los dos miembros sin pisarse y sin comportamientos distintos entre rutas.
- **Actores**: ninguno de forma directa. Es la base que usarán ACT-01 Invitado, ACT-02 Cliente, ACT-03 Trabajador y ACT-05 Administrador. El equipo de desarrollo es quien la usa en el día a día.
- **Alcance incluido**:
  - Preparación automática de la base de datos al arrancar el servidor.
  - Configuración por entorno, sin secretos en el repositorio.
  - Base de datos local reproducible para los dos miembros.
  - Formato único de errores para todas las respuestas fallidas.
  - Identificación del usuario por su token y control de acceso por rol.
  - Guardado seguro de contraseñas.
  - Creación de la cuenta de administrador inicial.
  - Datos de prueba para desarrollo local y tests.
  - Tests automáticos contra una base de datos real, también en la integración continua.
- **Fuera de alcance** (llegan con su HU):
  - Registro, inicio y cierre de sesión y perfil (HU-01, HU-03): esta spec solo valida tokens, no los emite a los usuarios.
  - Cartelera, reservas, pago, entradas y validación (HU-04 a HU-09), incluida la liberación periódica de reservas caducadas (RF-11) y la firma de los QR.
  - Envío de correos (HU-02, HU-12).
  - Despliegue en un servidor, la app Android y el panel de administración.

---

## 2. Requisitos Funcionales (RF)
*Esta spec no implementa ningún RF de la memoria: concreta los RNF de la cabecera. Sus requisitos usan el prefijo `INF-xx`, que solo existe dentro de esta spec y no se añade a la memoria.*

- **INF-01 (Esquema al arrancar)**: al arrancar, el servidor deja la base de datos en la última versión del esquema, aplicando solo los cambios que falten. Si no puede conectarse o un cambio falla, no llega a atender peticiones y deja escrito el motivo en el registro.
- **INF-02 (Configuración por entorno)**: todo lo que cambia entre entornos se lee de variables de entorno: puerto, conexión a la base de datos, credenciales del administrador inicial y secretos. Los valores por defecto solo sirven para la base de datos local y nunca son secretos reales. Un fichero de ejemplo versionado enumera y explica cada variable (RNF-10). Si falta una variable obligatoria sin valor por defecto, el servidor no arranca e indica cuál falta.
- **INF-03 (Base de datos local reproducible)**: con un solo comando cada miembro levanta en su equipo una base de datos con la misma versión que el otro, sin instalar nada aparte. Con otro comando se borra y se empieza de cero.
- **INF-04 (Conexiones reutilizadas)**: el servidor reutiliza las conexiones a la base de datos con un máximo configurable. Así, muchas peticiones a la vez no agotan la base de datos (RNF-04).
- **INF-05 (Errores uniformes)**: toda respuesta 4xx o 5xx es `application/problem+json` con `type`, `title` y `status`, y además `instance` con la ruta pedida (RNF-07, constitución §5). En concreto:
  - una ruta que no existe → `404` con `type` `/problems/not-found`;
  - un método que la ruta no admite (por ejemplo, `DELETE` sobre `/cinemas`) → `405` `/problems/method-not-allowed`;
  - un cuerpo que no es JSON válido, o un campo que falta, que no está en el contrato, que tiene un tipo incorrecto o que incumple sus límites → `400` `/problems/validation-failed`, con `errors` indicando cada campo afectado;
  - cualquier error no previsto → `500` `/problems/internal-error`, sin trazas, consultas SQL ni datos internos en la respuesta; el detalle completo queda solo en el registro del servidor.
- **INF-06 (Autenticación)**: las operaciones privadas exigen `Authorization: Bearer <token>`. La petición se rechaza con `401` `/problems/unauthenticated` si falta el token, si no corresponde a ninguna sesión, si la sesión ha caducado (30 días desde que se creó, ADR-021) o si el usuario está dado de baja. El servidor guarda solo una huella de cada token: con lo que hay en la base de datos no se puede reconstruir un token válido (RNF-05). En las operaciones públicas, un token ausente o no válido no es un error: la petición se atiende como la de un invitado.
- **INF-07 (Autorización por rol)**: cada operación privada declara qué roles la pueden usar (CUSTOMER, WORKER, ADMIN). Un usuario autenticado con otro rol recibe `403` `/problems/forbidden`, y la operación no llega a ejecutarse ni cambia nada.
- **INF-08 (Contraseñas)**: las contraseñas se guardan con un algoritmo de hash lento y una sal distinta por usuario. Nunca se guardan en claro ni aparecen en el registro (RNF-05).
- **INF-09 (Administrador inicial)**: al arrancar, si no existe ninguna cuenta ADMIN y las variables del administrador están definidas, se crea esa cuenta con su contraseña guardada según INF-08. Si ya existe alguna cuenta ADMIN, no se modifica nada, aunque las variables hayan cambiado. Si no hay ninguna cuenta ADMIN ni variables, el servidor arranca igualmente y deja un aviso en el registro.
- **INF-10 (Datos de prueba)**: en desarrollo local y en los tests, y nunca en producción, se cargan datos de prueba:
  - al menos dos cines con su ubicación;
  - varias salas con asientos y pasillos;
  - películas;
  - sesiones futuras, con fechas relativas al momento de la carga para que no caduquen;
  - un cliente y un trabajador de prueba, con contraseñas ficticias documentadas en el fichero de ejemplo de configuración.

  Los cines son reales de Las Palmas de Gran Canaria (nombre, dirección y coordenadas, que son datos públicos). Las películas llevan el título real, una sinopsis breve escrita por el equipo y un cartel de relleno. Las salas, los asientos y las sesiones se generan. No se copia ningún contenido de terceros de `docs/datos-reales/`. Si el entorno no activa los datos de prueba, la base de datos queda vacía, salvo la cuenta de INF-09.
- **INF-11 (Hora controlable)**: toda decisión que dependa de la hora (caducidad de sesiones y, más adelante, de reservas o de la ventana de validación) usa una fuente de hora que los tests pueden fijar y avanzar. Las horas se guardan y se devuelven en UTC (ADR-012).
- **INF-12 (Registro de peticiones)**: cada petición deja en el registro el método, la ruta, el código de respuesta y la duración. Nunca aparecen tokens, contraseñas ni la cabecera `Authorization`.
- **INF-13 (Estado del servicio)**: `GET /api/v1/health` responde `200` con `{"status":"UP"}` solo si la base de datos contesta. Si no contesta, responde `503` `/problems/service-unavailable`, para que quien despliegue el servidor sepa que no puede atender peticiones.
- **Validaciones y feedback**: la respuesta de error es la misma en todas las rutas. La app y el panel deciden el mensaje que muestran a partir del `type` (ADR-012).

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Arranque con una base de datos vacía**
  - **Dado** una base de datos local recién creada y sin tablas,
  - **Cuando** arranca el servidor,
  - **Entonces** se crean todas las tablas del esquema, y `GET /api/v1/health` responde `200` con `{"status":"UP"}`.

- **Escenario 2: Arranque con el esquema al día**
  - **Dado** una base de datos con el esquema ya en su última versión y con datos,
  - **Cuando** el servidor se reinicia,
  - **Entonces** no se vuelve a aplicar ningún cambio y los datos siguen intactos.

- **Escenario 3: Base de datos inalcanzable**
  - **Dado** que la base de datos está apagada o la conexión configurada es incorrecta,
  - **Cuando** se intenta arrancar el servidor,
  - **Entonces** el servidor no queda escuchando peticiones y el registro explica que no pudo conectar, sin mostrar la contraseña de la base de datos.

- **Escenario 4: Ruta inexistente**
  - **Dado** el servidor en marcha,
  - **Cuando** se pide `GET /api/v1/no-existe`,
  - **Entonces** responde `404` con `Content-Type: application/problem+json`, `type` `/problems/not-found` y `instance` `/api/v1/no-existe`.

- **Escenario 5: Cuerpo mal formado**
  - **Dado** una operación que espera un cuerpo JSON,
  - **Cuando** se envía un texto que no es JSON válido, o un JSON al que le falta un campo obligatorio,
  - **Entonces** responde `400` `/problems/validation-failed`. En el segundo caso, `errors` incluye el nombre del campo que falta.

- **Escenario 5b: Método no admitido**
  - **Dado** el servidor en marcha,
  - **Cuando** se pide `DELETE /api/v1/cinemas`,
  - **Entonces** responde `405` `/problems/method-not-allowed` en formato `problem+json`.

- **Escenario 6: Error no previsto**
  - **Dado** una operación que falla por un motivo no contemplado,
  - **Cuando** se llama,
  - **Entonces** responde `500` en formato `problem+json` sin trazas ni detalles internos, y el registro del servidor contiene el error completo.

- **Escenario 7: Operación privada sin token o con un token no válido**
  - **Dado** una operación privada,
  - **Cuando** se llama sin cabecera `Authorization`, con un token inventado, con el token de una sesión de hace más de 30 días o con el de un trabajador dado de baja,
  - **Entonces** responde `401` `/problems/unauthenticated` en todos los casos.

- **Escenario 8: Rol no permitido**
  - **Dado** un cliente con una sesión válida y una operación reservada a trabajadores,
  - **Cuando** el cliente la llama,
  - **Entonces** responde `403` `/problems/forbidden` y la operación no se ejecuta.

- **Escenario 9: Rol permitido**
  - **Dado** un trabajador con una sesión válida y una operación reservada a trabajadores,
  - **Cuando** la llama,
  - **Entonces** la operación se ejecuta y sabe qué usuario la ha pedido.

- **Escenario 9b: Token caducado en una operación pública**
  - **Dado** un cliente cuya sesión caducó y una operación pública,
  - **Cuando** la llama enviando su token caducado,
  - **Entonces** la operación responde igual que a un invitado, sin `401`.

- **Escenario 10: Administrador inicial**
  - **Dado** una base de datos sin cuentas ADMIN y las variables del administrador definidas,
  - **Cuando** arranca el servidor dos veces seguidas, cambiando la contraseña de las variables entre un arranque y otro,
  - **Entonces** existe exactamente una cuenta ADMIN, su contraseña no está guardada en claro y sigue siendo la del primer arranque.

- **Escenario 11: Datos de prueba solo donde toca**
  - **Dado** el mismo esquema de base de datos,
  - **Cuando** el servidor arranca primero con los datos de prueba activados y después, sobre otra base de datos, sin activarlos,
  - **Entonces** en el primer caso hay cines, salas, asientos, películas, sesiones futuras y las dos cuentas de prueba, y en el segundo no hay nada de eso.

- **Escenario 11b: Base de datos caída con el servidor en marcha**
  - **Dado** el servidor en marcha,
  - **Cuando** la base de datos deja de responder y se pide `GET /api/v1/health`,
  - **Entonces** responde `503` `/problems/service-unavailable`, y vuelve a responder `200` cuando la base de datos se recupera, sin reiniciar el servidor.

- **Escenario 12: Secretos fuera del repositorio**
  - **Dado** el repositorio con esta spec implementada,
  - **Cuando** se revisan los ficheros versionados,
  - **Entonces** solo hay un fichero de ejemplo de configuración con valores ficticios, y los ficheros con valores reales están excluidos del control de versiones (RNF-10).

*El escenario 4 de la plantilla (sin conexión en la app) no aplica: esta spec no tiene interfaz.*

---

## 4. Contrato de Interfaz Asociado (Para actualizar en `/sdd-plan`)
- Esta spec no añade rutas de negocio. Cambios previstos en `docs/spec/openapi.yaml`:
  - `GET /api/v1/health`: añadir la respuesta `503` (`ProblemDetail`).
  - `components/schemas/ProblemDetail`: añadir a la lista los `type` `/problems/method-not-allowed` (405), `/problems/internal-error` (500) y `/problems/service-unavailable` (503).
  - Indicar en la descripción general que los cuerpos con campos que no están en el contrato se rechazan con `400`, y que en las operaciones públicas un token no válido se trata como si no se hubiera enviado.
- Sin cambios: `components/securitySchemes/bearerAuth` y las respuestas comunes `Unauthenticated` y `Forbidden`.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Cabecera `Authorization` con otro esquema (`Basic ...`), con `Bearer` sin token o con espacios de más → `401`.
- Token correcto de un usuario al que se da de baja mientras su sesión sigue abierta → la petición siguiente ya recibe `401`.
- Sesión que caduca justo en el instante de la petición: a partir de la hora de caducidad, incluida, se rechaza.
- Arranque simultáneo de dos instancias del servidor sobre la misma base de datos: el esquema se actualiza una sola vez, sin errores ni duplicados.
- Cuerpo JSON con campos desconocidos → `400`, para detectar pronto errores de la app o del panel.
- Correo del administrador inicial con mayúsculas en la variable → se guarda en minúsculas, como exige el esquema.
- Variable del administrador con una contraseña de menos de 8 caracteres → el servidor no crea la cuenta y lo indica en el registro, igual que el registro de clientes, que exige un mínimo de 8.
- Error de la base de datos durante una petición (por ejemplo, una restricción que se incumple sin que el código la haya previsto) → `500` sin detalles internos, nunca la traza de PostgreSQL.

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración que arrancan el servidor contra una base de datos PostgreSQL real y desechable, uno por escenario, más tests unitarios del guardado de contraseñas y de la huella de los tokens. Como aún no hay operaciones privadas reales, los escenarios 7 a 9 usan rutas de prueba, una por rol, que solo existen dentro de los tests. Los tests fijan la hora para comprobar la caducidad sin esperar. La integración continua ejecuta todos los tests en cada PR que toque el backend.
- **App Android**: no aplica.
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: ninguno nuevo. Esta base es la que permitirá automatizar después CP-02 (credenciales incorrectas) y CP-15 (alta y baja de trabajadores).

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-01)
*Respuestas del equipo a las dudas del borrador; ya están incorporadas en las secciones anteriores.*
1. **`/health` comprueba la base de datos** y responde `503` `/problems/service-unavailable` si no contesta (INF-13, escenario 11b).
2. **Nuevos `type` de error**: `/problems/method-not-allowed` (405) e `/problems/internal-error` (500) (INF-05, escenario 5b).
3. **Campos desconocidos en el cuerpo** → `400`, porque la app y el backend se publican juntos (INF-05).
4. **Token no válido en una operación pública** → se atiende como invitado (INF-06, escenario 9b).
5. **Cuentas de prueba**: un cliente y un trabajador con contraseñas ficticias documentadas, solo en local y en los tests. Sustituyen al botón provisional «Acceso de empleado · Demo» (INF-10).
6. **Origen de los datos de prueba**: cines reales con datos públicos, títulos reales con sinopsis propias, carteles de relleno y salas y sesiones generadas; nada copiado de `docs/datos-reales/` (INF-10).
7. **Autorización sin rutas de negocio**: rutas de prueba por rol que solo existen en los tests (sección 6).
