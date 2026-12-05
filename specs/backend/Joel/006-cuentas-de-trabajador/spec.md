# Spec 006: Cuentas de trabajador (backend)

> **Estado**: Gate 1 aprobado (2026-12-04): las dudas las resolvió el implementador con el permiso del usuario para avanzar sin preguntar; están en la sección 7 para su revisión. Plan (Gate 2) y tareas (Gate 3) aprobados; implementada y validada (2026-12-04).  
> **Fecha**: 2026-12-04  
> **Trazabilidad**: HU-02 · RF-16 · RF-02 (inicio de sesión del trabajador) · RNF-05 · RNF-07 · CP-15 (según `docs/memoria/memoria.tex`) · ADR-012, ADR-014, ADR-018, ADR-021 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna todavía (el panel irá en `specs/admin/`)  
> **Depende de**: `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (sesiones y roles) y `specs/backend/Joel/005-recuperacion-de-contrasena/` (código del correo y cambio de contraseña)  
> **Issue de GitHub**: #13 (HU-02)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el administrador gestione desde el panel web las cuentas de los trabajadores que validan las entradas: darlas de alta, consultarlas, modificarlas, darlas de baja y reactivarlas. Nadie puede registrarse como trabajador desde la app (HU-02).
- **Actores**: ACT-05 Administrador; ACT-03 Trabajador (recibe el correo de alta); ACT-04 Servicio externo (el correo).
- **Alcance incluido**:
  - Alta de un trabajador con nombre y correo, sin contraseña: recibe un correo con un enlace para ponerla (el mismo código y la misma ruta que la recuperación de contraseña, spec 005).
  - Lista de trabajadores, incluidos los dados de baja, y consulta de uno.
  - Modificar el nombre o el correo, y reactivar una cuenta dada de baja.
  - Dar de baja: la cuenta no se borra, sus sesiones dejan de valer al momento y no puede iniciar sesión.
- **Fuera de alcance**:
  - El panel web (capa `admin`).
  - Crear o gestionar otros administradores o clientes: solo hay un administrador inicial (ADR-021).
  - Borrar cuentas: la baja conserva la cuenta y sus validaciones (las entradas validadas la referencian).

---

## 2. Requisitos Funcionales (RF)
- **RF-16 (Alta)**: el administrador indica nombre y correo. Se crea una cuenta con rol de trabajador, activa y sin contraseña, y en la misma operación un código de 30 minutos y un solo uso. Después se envía al trabajador un correo de bienvenida con el enlace para poner su contraseña (`/auth/password-resets`). La respuesta (`201`) es el trabajador y no espera al envío del correo.
- **Correo repetido**: si el correo ya lo usa cualquier cuenta (cliente, trabajador o administrador) → `409` `/problems/email-already-registered` con el error en el campo `email`. También si llegan dos altas a la vez con el mismo correo: una crea la cuenta y la otra recibe `409`.
- **Lista**: todos los trabajadores, activos y dados de baja, ordenados por nombre. Cada uno con id, nombre, correo, si está activo, si ya tiene contraseña y la fecha de alta. Nunca la contraseña ni su hash.
- **Consulta**: un trabajador por su id. Un id que no existe, que no es UUID o que es de un cliente o del administrador → `404`.
- **Modificar**: solo cambian los campos enviados (nombre, correo o `isActive: true` para reactivar); un cuerpo vacío → `400`. Un correo que ya usa otra cuenta → `409`. Si cambia el correo, los códigos sin usar dejan de valer (fueron a la dirección anterior) y, si el trabajador aún no tiene contraseña, se le envía un correo de bienvenida nuevo a la dirección nueva (decisión 3).
- **Reactivar**: `isActive: true` devuelve la cuenta a activa; puede iniciar sesión con su contraseña anterior, o pedir el correo de recuperación si no la tiene. `isActive: false` no está permitido aquí → `400`: para dar de baja se usa `DELETE` (contrato).
- **Baja**: la cuenta queda inactiva, se borran todas sus sesiones y sus códigos sin usar, en una sola operación. Desde ese momento no puede iniciar sesión (`401`) ni usar ninguna sesión abierta (`401`). Dar de baja una cuenta ya dada de baja → `204` igualmente.
- **Acceso**: solo el administrador (`ADMIN`). Sin sesión → `401`; con sesión de cliente o de trabajador → `403`.
- **Validaciones y feedback**: nombre sin espacios alrededor, no vacío, sin caracteres de control y de 100 caracteres como máximo; correo normalizado (sin espacios alrededor y en minúsculas), con formato válido y de 254 caracteres como máximo; los mismos límites que el registro. Un campo desconocido en el cuerpo → `400`.
- **RNF-05**: el correo de bienvenida lleva el código, que no aparece en ninguna respuesta ni en el registro (salvo el envío de desarrollo, spec 005 decisión 4).

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Alta de un trabajador (CP-15)**
  - **Dado** el administrador con sesión iniciada,
  - **Cuando** envía `POST /api/v1/admin/workers` con `{"name":" Luis Pérez ","email":"Luis@Correo.es"}`,
  - **Entonces** responde `201` con el trabajador (`name` «Luis Pérez», `email` «luis@correo.es», `isActive` true, `hasPassword` false y `createdAt`), y a `luis@correo.es` le llega un correo de bienvenida con un enlace que lleva un código válido durante 30 minutos.

- **Escenario 2: El trabajador pone su contraseña e inicia sesión (CP-15)**
  - **Dado** un trabajador recién dado de alta,
  - **Cuando** usa el código del correo en `POST /api/v1/auth/password-resets` y después inicia sesión,
  - **Entonces** el cambio responde `204`, el inicio de sesión responde `200` con rol `WORKER`, y su ficha muestra `hasPassword` true.

- **Escenario 3: Correo ya registrado**
  - **Dado** una cuenta (de cliente o de trabajador) con un correo,
  - **Cuando** el administrador da de alta un trabajador con ese correo en otras mayúsculas,
  - **Entonces** responde `409` `/problems/email-already-registered` con el error en `email`, no se crea ninguna cuenta y no se envía ningún correo.

- **Escenario 4: Datos no válidos**
  - **Dado** el administrador,
  - **Cuando** da de alta un trabajador con el nombre en blanco, un correo mal formado o un campo desconocido, o modifica uno con un cuerpo vacío o con `isActive: false`,
  - **Entonces** responde `400` `/problems/validation-failed` y no cambia nada.

- **Escenario 5: Lista y consulta**
  - **Dado** trabajadores activos y dados de baja, y clientes,
  - **Cuando** el administrador pide `GET /api/v1/admin/workers` y `GET /api/v1/admin/workers/{id}`,
  - **Entonces** la lista tiene todos los trabajadores y ningún cliente ni administrador, ordenados por nombre, y la consulta devuelve el mismo trabajador; el id de un cliente, uno inexistente o uno que no es UUID dan `404`.

- **Escenario 6: Modificar nombre y correo**
  - **Dado** un trabajador sin contraseña todavía, con un código de alta vigente,
  - **Cuando** el administrador cambia su nombre y su correo,
  - **Entonces** responde `200` con los datos nuevos; el código anterior responde `410` y a la dirección nueva le llega un correo de bienvenida con un código nuevo que sí funciona. Cambiar el correo al de otra cuenta responde `409`.

- **Escenario 7: Baja (CP-15)**
  - **Dado** un trabajador con contraseña y dos sesiones abiertas,
  - **Cuando** el administrador envía `DELETE /api/v1/admin/workers/{id}`, dos veces,
  - **Entonces** las dos responden `204`; sus sesiones dan `401`, el inicio de sesión da `401` y la lista lo muestra con `isActive` false.

- **Escenario 8: Reactivar**
  - **Dado** un trabajador dado de baja,
  - **Cuando** el administrador envía `PATCH` con `{"isActive":true}`,
  - **Entonces** responde `200` con `isActive` true y el trabajador puede volver a iniciar sesión con su contraseña.

- **Escenario 9: Acceso por rol**
  - **Dado** las cinco operaciones,
  - **Cuando** se llaman sin token, o con el token de un cliente o de un trabajador,
  - **Entonces** responden `401` `/problems/unauthenticated` sin token y `403` `/problems/forbidden` con los otros roles, y no cambia nada.

- **Escenario 10: Altas simultáneas con el mismo correo (concurrencia)**
  - **Dado** el administrador,
  - **Cuando** envía a la vez dos altas con el mismo correo,
  - **Entonces** una responde `201` y la otra `409`, existe una sola cuenta con ese correo y se envía un solo correo.

- **Escenario 11: Baja a la vez que el trabajador pone su contraseña (concurrencia)**
  - **Dado** un trabajador sin contraseña con un código vigente,
  - **Cuando** coinciden la baja y el cambio de contraseña con ese código,
  - **Entonces** ninguna petición da `500` ni hay reintentos, la baja responde `204` y, al final, la cuenta está inactiva, sin sesiones y sin poder iniciar sesión, haya ganado o no el cambio.

---

## 4. Contrato de Interfaz Asociado (Para revisar en `/sdd-plan`)
Las rutas ya están en `docs/spec/openapi.yaml` (ADR-012):
- `GET /api/v1/admin/workers` (`200 Worker[]`, `401`, `403`).
- `POST /api/v1/admin/workers` (`201 Worker`, `400`, `401`, `403`, `409`).
- `GET /api/v1/admin/workers/{workerId}` (`200 Worker`, `401`, `403`, `404`).
- `PATCH /api/v1/admin/workers/{workerId}` (`200 Worker`, `400`, `401`, `403`, `404`, `409`).
- `DELETE /api/v1/admin/workers/{workerId}` (`204`, `401`, `403`, `404`).

En principio no hace falta cambiar el contrato; el plan lo confirmará.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Cambiar el correo al mismo que ya tiene (en otras mayúsculas) → `200` sin conflicto, y sin correo nuevo.
- Reactivar una cuenta activa → `200` sin cambios.
- Modificar o dar de baja un trabajador que no existe → `404`.
- Un `null` explícito en un campo de `PATCH` cuenta como no enviado.
- Dos trabajadores con el mismo nombre: se permite; la lista los ordena después por correo para que el orden sea estable.
- El administrador nunca puede darse de baja a sí mismo por esta ruta: su id no es de un trabajador (`404`).

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, con el `RecordingEmailSender` de la spec 005 para leer los correos de bienvenida y el administrador creado con `ADMIN_EMAIL`. Los escenarios 10 y 11 lanzan las peticiones a la vez en varias rondas y comprueban el estado final y que Exposed no reintenta. Tests unitarios de los DTO y del texto del correo de bienvenida.
- **Panel**: no aplica (irá en la spec de la capa `admin`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: CP-15 queda cubierto en el servidor por los escenarios 1, 2 y 7; el CP completo se ejecuta desde el panel y la app.

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-04)
*Tomadas por el implementador para no frenar el trabajo, con el permiso expreso del usuario; quedan aquí para que las revise.*
1. **El correo de alta no hace esperar a la respuesta** → la cuenta y su código se guardan en una transacción y el correo se envía después, por la cola de la spec 005. Si Gmail falla, el trabajador puede pedir el correo de recuperación (contrato) y el fallo queda en el registro sin datos.
2. **Correo de bienvenida distinto del de recuperación** → otro asunto y otro texto («te han dado de alta…»), con el mismo enlace, el mismo código, los 30 minutos y cómo pedir otro si caduca.
3. **Cambio de correo** → los códigos sin usar se borran (iban a la dirección anterior, quizá equivocada) y, si el trabajador aún no tiene contraseña, se le envía un correo de bienvenida nuevo a la dirección nueva. Si ya tiene contraseña, no se envía nada: sigue entrando con ella.
4. **La baja borra también los códigos sin usar** → un enlace pendiente no sirve aunque la cuenta se reactive después.
5. **`isActive: false` en `PATCH`** → `400`: el contrato lo fija con `const: true` y la baja tiene su propia ruta.
6. **Solo cuentas de trabajador** → las rutas no ven clientes ni administradores (`404`), así que el administrador no puede darse de baja a sí mismo ni tocar cuentas de clientes.
7. **Cambio de correo de un trabajador de baja** (decidido al implementar) → se borran sus códigos como en la decisión 3, pero no se envía correo de bienvenida: su código no serviría mientras siga de baja. Si se reactiva sin contraseña, pide el correo desde «¿Olvidaste tu contraseña?».
