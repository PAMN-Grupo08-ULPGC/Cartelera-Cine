# Spec 002: Registro, inicio y cierre de sesión (backend)

> **Estado**: Gates 1, 2 y 3 aprobados (2026-12-03). Implementada y validada por el Revisor (2026-12-03); pendiente del PR.  
> **Fecha**: 2026-12-03  
> **Trazabilidad**: HU-01 · HU-03 · RF-01 · RF-02 · RF-03 · RNF-03 · RNF-05 · RNF-07 (según `docs/memoria/memoria.tex`) · ADR-014, ADR-015 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna todavía (las pantallas de inicio de sesión, registro y menú de cuenta irán en `specs/app/Joel/`)  
> **Depende de**: `specs/backend/Joel/001-infraestructura-base/` (sesiones por token, roles, contraseñas y formato de errores)  
> **Issues de GitHub**: #12 (HU-01) y #14 (HU-03)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que un cliente pueda crear su cuenta y que cualquier usuario registrado (cliente, trabajador o administrador) pueda entrar con su correo y contraseña, saber con qué cuenta está y salir. Es la puerta de entrada al resto de funcionalidades privadas: sin ella no hay reservas, entradas ni validación.
- **Actores**: ACT-01 Invitado (se registra o inicia sesión), ACT-02 Cliente, ACT-03 Trabajador y ACT-05 Administrador (inician y cierran sesión).
- **Alcance incluido**:
  - Crear una cuenta de cliente con nombre, correo y contraseña, con la sesión ya iniciada.
  - Iniciar sesión con correo y contraseña, para cualquier rol.
  - Consultar los datos de la cuenta con la sesión iniciada (pantalla de perfil).
  - Cerrar la sesión actual, de forma que su token deje de servir.
- **Fuera de alcance**:
  - Recuperación de contraseña y primera contraseña del trabajador (HU-12, RF-15): llegan en su propia spec.
  - Alta, baja y modificación de trabajadores desde el panel (HU-02, RF-16).
  - Verificación del correo del cliente al registrarse: limitación conocida y aceptada (`MEMORY.md`, §1).
  - Modificar el nombre, el correo o la contraseña desde el perfil.
  - Limitar el número de intentos de inicio de sesión (decisión 4 de la clarificación).
  - Las pantallas de la app: van en su spec de la capa `app`.

---

## 2. Requisitos Funcionales (RF)
- **RF-01 (Registro de cliente)**: cualquiera, sin sesión, puede crear una cuenta con nombre, correo y contraseña. La cuenta se crea siempre con rol CUSTOMER: no hay forma de elegir otro rol desde el registro. Si los datos son válidos, la respuesta incluye ya una sesión iniciada (token y datos del usuario), para que la app entre directamente en la cartelera. Si el correo ya pertenece a cualquier cuenta, sea del rol que sea, se rechaza con un error específico de correo repetido.
- **RF-02 (Inicio de sesión)**: un usuario registrado inicia sesión con su correo y su contraseña, sea cliente, trabajador o administrador. La respuesta incluye el token y los datos del usuario con su rol, para que la app decida a qué pantalla ir. Si el correo no existe, la contraseña no coincide, la cuenta está dada de baja o el trabajador aún no ha establecido su contraseña, la respuesta es siempre el mismo error de credenciales incorrectas, sin revelar cuál de los casos es. Además, el servidor tarda lo mismo en todos esos casos, para que tampoco se pueda deducir por el tiempo de respuesta si un correo está registrado (RNF-05).
- **RF-03 (Cierre de sesión)**: un usuario con sesión iniciada la cierra. A partir de ese momento, ese token ya no sirve para ninguna operación privada, aunque alguien lo haya copiado. Las demás sesiones abiertas del mismo usuario (por ejemplo, en otro dispositivo) no se ven afectadas.
- **Perfil**: un usuario con sesión iniciada consulta su identificador, nombre, correo y rol. Nunca se devuelve la contraseña ni su hash.
- **Validaciones y feedback**:
  - Correo: obligatorio, con formato válido y como máximo 254 caracteres. Se ignoran los espacios al principio y al final y no se distinguen mayúsculas de minúsculas: `Ana@Example.com ` y `ana@example.com` son la misma cuenta.
  - Contraseña del registro: entre 8 y 128 caracteres. Se guarda tal cual, sin quitar espacios.
  - Nombre: entre 1 y 100 caracteres, sin contar los espacios del principio y del final; un nombre solo con espacios no es válido.
  - Cada dato no válido del registro se indica en el campo correspondiente de la respuesta de error, para que la app lo muestre junto al campo (RF-01).
  - En el inicio de sesión no se comprueba la longitud de la contraseña: una contraseña demasiado corta simplemente no coincide.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Registro correcto**
  - **Dado** que no existe ninguna cuenta con el correo `ana@example.com`,
  - **Cuando** se envía `POST /api/v1/auth/register` con nombre `Ana García`, ese correo y una contraseña de 8 caracteres,
  - **Entonces** responde `201` con un token y el usuario con rol `CUSTOMER`, nombre y correo; el token sirve inmediatamente para `GET /api/v1/me`, y la contraseña no se guarda en claro.

- **Escenario 2: Registro con datos no válidos**
  - **Dado** cualquier estado,
  - **Cuando** se envía el registro con un correo sin formato válido, una contraseña de 7 caracteres o un nombre vacío o solo con espacios,
  - **Entonces** responde `400` `/problems/validation-failed` con un error por cada campo afectado, y no se crea ninguna cuenta.

- **Escenario 3: Correo ya registrado**
  - **Dado** que ya existe una cuenta (de cualquier rol) con el correo `ana@example.com`,
  - **Cuando** se envía el registro con `ANA@example.com`,
  - **Entonces** responde `409` `/problems/email-already-registered` y la cuenta existente no cambia.

- **Escenario 4: No se puede elegir el rol al registrarse**
  - **Dado** cualquier estado,
  - **Cuando** se envía el registro con un campo `role` con valor `WORKER` o `ADMIN`,
  - **Entonces** responde `400` `/problems/validation-failed` (el campo no está en el contrato) y no se crea ninguna cuenta.

- **Escenario 5: Inicio de sesión correcto según el rol**
  - **Dado** el cliente y el trabajador de prueba y el administrador inicial,
  - **Cuando** cada uno envía `POST /api/v1/auth/login` con su correo (en cualquier combinación de mayúsculas) y su contraseña,
  - **Entonces** cada uno recibe `200` con un token válido y su rol (`CUSTOMER`, `WORKER` o `ADMIN`).

- **Escenario 6: Credenciales incorrectas**
  - **Dado** el cliente de prueba,
  - **Cuando** se inicia sesión con su correo y una contraseña incorrecta, o con un correo que no existe,
  - **Entonces** las dos respuestas son idénticas: `401` `/problems/invalid-credentials`, sin indicar qué dato falla, y no se crea ninguna sesión. En los dos casos el servidor hace el mismo trabajo de comprobación de la contraseña, así que no se distinguen por el tiempo de respuesta.

- **Escenario 7: Cuenta dada de baja o sin contraseña**
  - **Dado** un trabajador dado de baja y otro trabajador que todavía no ha establecido su contraseña,
  - **Cuando** cualquiera de los dos intenta iniciar sesión,
  - **Entonces** responde `401` `/problems/invalid-credentials`, igual que en el escenario 6.

- **Escenario 8: Perfil del usuario**
  - **Dado** un cliente con sesión iniciada,
  - **Cuando** envía `GET /api/v1/me` con su token,
  - **Entonces** responde `200` con su identificador, nombre, correo y rol, sin la contraseña; sin token responde `401` `/problems/unauthenticated`.

- **Escenario 9: Cierre de sesión**
  - **Dado** un usuario con dos sesiones abiertas, A y B,
  - **Cuando** envía `POST /api/v1/auth/logout` con el token de A,
  - **Entonces** responde `204`; después, `GET /api/v1/me` con el token de A responde `401` y con el token de B sigue respondiendo `200`.

- **Escenario 10: Cierre de sesión sin sesión válida**
  - **Dado** un token que ya se cerró, que no existe o que falta,
  - **Cuando** se envía `POST /api/v1/auth/logout`,
  - **Entonces** responde `401` `/problems/unauthenticated`.

- **Escenario 11: Dos registros simultáneos con el mismo correo**
  - **Dado** que no existe ninguna cuenta con el correo `ana@example.com`,
  - **Cuando** llegan a la vez dos registros con ese correo,
  - **Entonces** uno responde `201` y el otro `409` `/problems/email-already-registered`; solo existe una cuenta y ninguno recibe `500` (RNF-03).

---

## 4. Contrato de Interfaz Asociado (Para revisar en `/sdd-plan`)
Las rutas ya están en `docs/spec/openapi.yaml` (ADR-012):
- `POST /api/v1/auth/register` (`201 AuthSession`, `400`, `409`).
- `POST /api/v1/auth/login` (`200 AuthSession`, `400`, `401`).
- `POST /api/v1/auth/logout` (`204`, `401`).
- `GET /api/v1/me` (`200 User`, `401`).

Posibles ajustes que se decidirían en el plan: el `maxLength` de 254 del correo, que el contrato aún no indica, y el `type` `/problems/invalid-credentials` y `/problems/email-already-registered` en el catálogo de errores, si no están.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Correo con espacios alrededor o con mayúsculas → se trata como el mismo correo en minúsculas, tanto al registrarse como al iniciar sesión.
- Contraseña con espacios al principio o al final → forman parte de la contraseña; no se recortan.
- Nombre con espacios alrededor → se guarda sin ellos.
- Contraseña de exactamente 8 y de exactamente 128 caracteres → válidas; de 129 → `400`.
- Caracteres de control (por ejemplo, el carácter nulo) en el nombre o el correo del registro → `400` con el campo afectado; en el correo del inicio de sesión → `401`, como un correo que no existe. Nunca `500` (añadido en la validación).
- Contraseña de más de 128 caracteres en el inicio de sesión → `401` sin calcular el hash: ninguna cuenta puede tenerla (añadido en la validación).
- Cuerpo vacío, que no es JSON o al que le falta un campo obligatorio → `400` `/problems/validation-failed`, como en cualquier ruta (spec 001, INF-05).
- Un usuario con sesión iniciada que vuelve a registrarse o a iniciar sesión → se atiende igual que un invitado: es una ruta pública y el token enviado se ignora.
- Cierre de sesión dos veces con el mismo token → la segunda vez responde `401`.
- Trabajador o administrador que cierra sesión → igual que un cliente.
- Un trabajador dado de baja con una sesión ya abierta → su siguiente petición privada recibe `401` (ya lo garantiza la spec 001, INF-06).
- El registro de peticiones no muestra nunca contraseñas, tokens ni correos (RNF-05, spec 001, INF-12).

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, usando las cuentas de prueba de la spec 001. El escenario 11 lanza los dos registros a la vez. Un test comprueba que la contraseña guardada no coincide con la enviada.
- **App Android**: no aplica (irá en la spec de la capa `app`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: deja el servidor listo para CP-01 (correo no válido en el registro) y CP-02 (credenciales incorrectas), que se ejecutan desde la app.

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-03)
*Respuestas a las dudas del borrador; ya están incorporadas en las secciones anteriores.*
1. **Cierre de sesión**: solo se cierra la sesión del token enviado; las demás sesiones del usuario siguen abiertas (RF-03, escenario 9).
2. **Correo sin distinguir mayúsculas**: `Ana@Example.com` y `ana@example.com` son la misma cuenta, en el registro y en el inicio de sesión (sección 2).
3. **Mismo tiempo de respuesta**: el inicio de sesión con un correo inexistente hace el mismo trabajo de comprobación que con una contraseña incorrecta (RF-02, escenario 6).
4. **Intentos de inicio de sesión**: no se limitan en esta entrega (fuera de alcance).
5. **Campo `role` en el registro**: `400`, porque el campo no está en el contrato (escenario 4).
