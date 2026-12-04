# Spec 005: Recuperación de contraseña (backend)

> **Estado**: Gate 1 aprobado (2026-12-04). Plan (Gate 2) y tareas (Gate 3) aprobados; implementada y validada (2026-12-04).  
> **Fecha**: 2026-12-04  
> **Trazabilidad**: HU-12 · RF-15 · RF-16 (primera contraseña del trabajador) · RNF-05 · RNF-07 · RNF-10 · CP-14 (según `docs/memoria/memoria.tex`) · ADR-006, ADR-014, ADR-015, ADR-018, ADR-021 (`MEMORY.md`)  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: ninguna todavía (las pantallas de «¿Olvidaste tu contraseña?» y de la contraseña nueva irán en `specs/app/Joel/`)  
> **Depende de**: `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (cuentas, sesiones e inicio de sesión)  
> **Issue de GitHub**: #51 (HU-12)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que un usuario que ha olvidado su contraseña recupere el acceso sin ayuda: pide un correo, abre el enlace y pone una contraseña nueva. Es también la primera vez que el servidor envía correos, y el mismo mecanismo servirá para que un trabajador recién dado de alta ponga su primera contraseña (RF-16, spec de HU-02).
- **Actores**: ACT-01 Invitado (cualquier usuario sin sesión: cliente, trabajador o administrador) y ACT-04 Servicio externo (el correo).
- **Alcance incluido**:
  - Pedir el correo de recuperación indicando la dirección, con la misma respuesta exista o no la cuenta.
  - Enviar por correo un enlace de un solo uso que caduca a los 30 minutos.
  - Poner una contraseña nueva con el código del enlace: la anterior deja de funcionar y se cierran todas las sesiones abiertas.
  - El envío de correo detrás de una interfaz, con una versión que solo escribe en el registro para el desarrollo y los tests (ADR-018).
- **Fuera de alcance**:
  - El alta de trabajadores y su correo de bienvenida (HU-02, RF-16): esta spec deja listo el cambio de contraseña con el código, que es lo que usará.
  - Cambiar la contraseña con la sesión iniciada sabiendo la actual: no lo pide ninguna HU.
  - Verificar el correo al registrarse (el registro no lo verifica, ADR-012).
  - Las pantallas de la app y la apertura del enlace en el móvil.

---

## 2. Requisitos Funcionales (RF)
- **RF-15 (Pedir el correo)**: el usuario indica su correo. Se responde siempre lo mismo (`202`), exista o no la cuenta, para no revelar qué correos están registrados. Si existe una cuenta activa con ese correo, se le envía un enlace para poner una contraseña nueva. El correo se compara igual que al iniciar sesión: sin espacios alrededor y sin distinguir mayúsculas.
- **Enlace**: lleva un código aleatorio que no se puede adivinar. Caduca a los 30 minutos y solo sirve una vez. El servidor guarda solo el hash del código, como con los tokens de sesión (ADR-014), así que quien lea la base de datos no puede usarlo. La dirección base del enlace se configura con una variable de entorno y el servidor le añade el código; el correo muestra también el código por si el enlace no abre la app (decisión 1).
- **Solo sirve el último correo**: cada petición genera un código nuevo e invalida los anteriores sin usar de esa cuenta. No se limita el número de correos (decisión 2).
- **Trabajador sin contraseña**: un trabajador activo que aún no ha puesto su primera contraseña también puede pedir el correo; al usar el código pone su primera contraseña (decisión 3).
- **Contenido del correo**: en español y en texto plano, con el nombre del usuario, el enlace, el código, la caducidad de 30 minutos y una línea para quien no lo haya pedido (decisión 5).
- **RF-15 (Poner la contraseña nueva)**: con el código y la contraseña nueva, si el código existe, no ha caducado y no se ha usado: se guarda la contraseña nueva (Argon2id, ADR-015), el código queda usado y se cierran todas las sesiones de la cuenta, en una sola operación. La respuesta es `204`; el usuario inicia sesión después con la contraseña nueva.
- **Código no válido**: caducado, ya usado, sustituido por un correo posterior, inventado o de una cuenta dada de baja → `410` `/problems/reset-link-invalid`, para que la app ofrezca pedir otro correo. No se distingue entre esos casos.
- **RNF-05 (Seguridad)**: el código, el enlace y la contraseña no aparecen en ninguna respuesta ni en el registro del servidor; tampoco el correo del usuario. El tiempo de respuesta de la petición del correo no revela si la cuenta existe (el envío no hace esperar a la respuesta).
- **RNF-10 (Credenciales del correo)**: la cuenta de Gmail y su contraseña de aplicación se leen de variables de entorno y nunca se suben al repositorio; `.env.example` solo trae valores ficticios.
- **Correo sin configurar**: si faltan las variables de Gmail, el servidor arranca con un envío de desarrollo que solo escribe el correo en el registro, enlace incluido, y lo avisa al arrancar. Con Gmail configurado nunca se usa (decisión 4).
- **Concurrencia**: un mismo código usado dos veces a la vez cambia la contraseña una sola vez; la otra petición recibe `410`.
- **Validaciones y feedback**:
  - Correo vacío, con formato no válido o de más de 254 caracteres → `400` `/problems/validation-failed`, igual que en el registro.
  - Contraseña nueva de menos de 8 o más de 128 caracteres → `400` con el campo `newPassword`; el código no se gasta.
  - Código vacío → `400`.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Pedir el correo con una cuenta registrada (CP-14)**
  - **Dado** un cliente activo registrado con `ana@correo.es`,
  - **Cuando** se envía `POST /api/v1/auth/password-reset-requests` con `" Ana@Correo.es "`,
  - **Entonces** responde `202` sin cuerpo y se envía a `ana@correo.es` un correo con el enlace, que lleva un código válido durante 30 minutos.

- **Escenario 2: Pedir el correo con un correo no registrado (CP-14)**
  - **Dado** que no hay ninguna cuenta con `nadie@correo.es`,
  - **Cuando** se pide el correo de recuperación para esa dirección,
  - **Entonces** responde `202` exactamente igual que en el escenario 1 y no se envía ningún correo.

- **Escenario 3: Poner la contraseña nueva**
  - **Dado** un cliente con dos sesiones abiertas y un código de recuperación vigente,
  - **Cuando** envía `POST /api/v1/auth/password-resets` con el código y una contraseña nueva válida,
  - **Entonces** responde `204`; puede iniciar sesión con la contraseña nueva, la anterior da `401` y sus dos sesiones dejan de funcionar (`401`).

- **Escenario 4: Código ya usado (CP-14)**
  - **Dado** un código con el que ya se cambió la contraseña,
  - **Cuando** se vuelve a enviar con otra contraseña,
  - **Entonces** responde `410` `/problems/reset-link-invalid` y la contraseña sigue siendo la del primer cambio.

- **Escenario 5: Código caducado**
  - **Dado** un código pedido hace 30 minutos o más,
  - **Cuando** se usa para cambiar la contraseña,
  - **Entonces** responde `410` `/problems/reset-link-invalid` y la contraseña no cambia.

- **Escenario 6: Código inventado**
  - **Dado** un código que el servidor nunca generó,
  - **Cuando** se usa para cambiar la contraseña,
  - **Entonces** responde `410` `/problems/reset-link-invalid`.

- **Escenario 7: Datos no válidos**
  - **Dado** un código vigente,
  - **Cuando** se pide el correo con una dirección mal formada, o se cambia la contraseña con una de 7 caracteres o sin código,
  - **Entonces** responde `400` `/problems/validation-failed` con el campo afectado, y el código sigue sirviendo.

- **Escenario 8: Cuenta dada de baja**
  - **Dado** un trabajador dado de baja,
  - **Cuando** pide el correo de recuperación o usa un código que se generó antes de la baja,
  - **Entonces** la petición del correo responde `202` sin enviar nada, y el cambio responde `410` sin tocar la contraseña.

- **Escenario 9: El mismo código a la vez (concurrencia)**
  - **Dado** un código vigente,
  - **Cuando** se envían a la vez dos cambios con contraseñas distintas,
  - **Entonces** uno responde `204` y el otro `410`, y la contraseña guardada es la del que respondió `204`.

- **Escenario 10: Solo sirve el último correo**
  - **Dado** un cliente que pide el correo de recuperación dos veces seguidas,
  - **Cuando** usa el código del primer correo, y después el del segundo,
  - **Entonces** el primero responde `410` `/problems/reset-link-invalid` y el segundo `204`.

- **Escenario 11: Trabajador sin contraseña todavía**
  - **Dado** un trabajador activo dado de alta que aún no ha puesto su contraseña,
  - **Cuando** pide el correo de recuperación y usa el código con una contraseña válida,
  - **Entonces** se le envía el correo, el cambio responde `204` y puede iniciar sesión con esa contraseña.

- **Escenario 12: Nada sensible en el registro (RNF-05)**
  - **Dado** el servidor con el envío de correo real configurado,
  - **Cuando** se pide el correo y se cambia la contraseña,
  - **Entonces** el registro no contiene el código, el enlace, la contraseña ni el correo del usuario.

---

## 4. Contrato de Interfaz Asociado (Para revisar en `/sdd-plan`)
Las rutas ya están en `docs/spec/openapi.yaml` (ADR-012):
- `POST /api/v1/auth/password-reset-requests` (`202`, `400`).
- `POST /api/v1/auth/password-resets` (`204`, `400`, `410 /problems/reset-link-invalid`).

En principio no hace falta cambiar el contrato; el plan lo confirmará.

---

## 5. Casos Límite y Errores Funcionales Esperados
- Código usado justo en el instante en que caduca: a partir de `expiresAt`, incluido, cuenta como caducado (el mismo criterio que las reservas).
- Varias peticiones del correo seguidas para la misma cuenta: solo sirve el último código (decisión 2, escenario 10).
- Trabajador dado de alta que aún no ha puesto su primera contraseña: puede pedir el correo (decisión 3, escenario 11).
- La contraseña nueva puede ser igual a la anterior: no se comprueba, igual que en el registro no se compara con nada.
- Fallo del servidor de correo: la respuesta sigue siendo `202` (ya se envió antes de saberlo) y el fallo queda en el registro sin el correo ni el código.
- Una cuenta borrada se lleva sus códigos (`ON DELETE CASCADE` en la V1).

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, con un `TestClock` para los 30 minutos y un `EmailSender` de prueba que guarda los correos «enviados» para leer el código del enlace. Un test de concurrencia para el escenario 9 y otro que captura el registro para el escenario 12. Tests unitarios de la configuración del correo.
- **App Android**: no aplica (irá en la spec de la capa `app`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: CP-14 queda cubierto en el servidor por los escenarios 1, 2 y 4; el CP completo, con el correo real, se ejecuta desde la app.

---

## 7. Decisiones de Clarificación (`/sdd-clarify`, 2026-12-04)
*Respuestas a las dudas del borrador; ya están incorporadas en las secciones anteriores.*
1. **Qué abre el enlace** → su dirección base se configura con una variable de entorno y el servidor le añade el código; el correo muestra además el código. Esta spec no decide cómo abre la app los enlaces (sección 2).
2. **Varias peticiones seguidas** → cada petición genera un código nuevo e invalida los anteriores sin usar; solo sirve el último correo. No se limita el número de correos (sección 2, escenario 10).
3. **Trabajador sin contraseña** → también puede pedir el correo, para conseguir otro enlace si el primero caducó sin que el administrador lo dé de alta de nuevo (sección 2, escenario 11).
4. **Correo sin configurar** → el servidor arranca con el envío de desarrollo, que escribe el correo con el enlace en el registro, y lo avisa al arrancar; es la única forma de probarlo en local. El escenario 12 se refiere al envío real (sección 2).
5. **Idioma y contenido del correo** → en español y en texto plano, con el nombre, el enlace, el código, la caducidad de 30 minutos y «si no has sido tú, ignora este correo» (sección 2).
