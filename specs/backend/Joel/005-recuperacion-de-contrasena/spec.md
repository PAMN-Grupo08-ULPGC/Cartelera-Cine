# Spec 005: Recuperación de contraseña (backend)

> **Estado**: Borrador (Fase `/sdd-spec` — Pendiente de clarificación y aprobación en Gate 1)  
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
- **Enlace**: lleva un código aleatorio que no se puede adivinar. Caduca a los 30 minutos y solo sirve una vez. El servidor guarda solo el hash del código, como con los tokens de sesión (ADR-014), así que quien lea la base de datos no puede usarlo.
- **RF-15 (Poner la contraseña nueva)**: con el código y la contraseña nueva, si el código existe, no ha caducado y no se ha usado: se guarda la contraseña nueva (Argon2id, ADR-015), el código queda usado y se cierran todas las sesiones de la cuenta, en una sola operación. La respuesta es `204`; el usuario inicia sesión después con la contraseña nueva.
- **Código no válido**: caducado, ya usado, inventado o de una cuenta dada de baja → `410` `/problems/reset-link-invalid`, para que la app ofrezca pedir otro correo. No se distingue entre esos casos.
- **RNF-05 (Seguridad)**: el código, el enlace y la contraseña no aparecen en ninguna respuesta ni en el registro del servidor; tampoco el correo del usuario. El tiempo de respuesta de la petición del correo no revela si la cuenta existe (el envío no hace esperar a la respuesta).
- **RNF-10 (Credenciales del correo)**: la cuenta de Gmail y su contraseña de aplicación se leen de variables de entorno y nunca se suben al repositorio; `.env.example` solo trae valores ficticios.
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

- **Escenario 10: Nada sensible en el registro (RNF-05)**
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
- Varias peticiones del correo seguidas para la misma cuenta: ver la duda 2.
- Trabajador dado de alta que aún no ha puesto su primera contraseña: ver la duda 3.
- La contraseña nueva puede ser igual a la anterior: no se comprueba, igual que en el registro no se compara con nada.
- Fallo del servidor de correo: la respuesta sigue siendo `202` (ya se envió antes de saberlo) y el fallo queda en el registro sin el correo ni el código.
- Una cuenta borrada se lleva sus códigos (`ON DELETE CASCADE` en la V1).

---

## 6. Arnés de Verificación (Alto Nivel)
- **Backend**: tests de integración contra PostgreSQL real, uno por escenario, con un `TestClock` para los 30 minutos y un `EmailSender` de prueba que guarda los correos «enviados» para leer el código del enlace. Un test de concurrencia para el escenario 9 y otro que captura el registro para el escenario 10. Tests unitarios de la configuración del correo.
- **App Android**: no aplica (irá en la spec de la capa `app`).
- **Accesibilidad (RNF-09)**: no aplica.
- **Casos de prueba de la memoria**: CP-14 queda cubierto en el servidor por los escenarios 1, 2 y 4; el CP completo, con el correo real, se ejecuta desde la app.

---

## 7. Dudas Abiertas para Clarificación (`/sdd-clarify`)
1. **Qué abre el enlace del correo.** La app aún no tiene decidido cómo abrir enlaces. Propuesta: la dirección base del enlace se configura con una variable de entorno (`PASSWORD_RESET_URL`, por ejemplo un enlace profundo de la app o una página web), el servidor le añade `?token=<código>` y, además, el correo muestra el código por si el enlace no abre la app. Así esta spec no decide nada de la app.
2. **Varias peticiones seguidas.** Propuesta: cada petición genera un código nuevo e invalida los anteriores sin usar de esa cuenta, de modo que solo sirve el último correo. No se limita el número de correos en esta spec (el aviso queda para la prueba de seguridad).
3. **Trabajador sin contraseña todavía.** Propuesta: también puede pedir el correo, para que el trabajador cuyo primer enlace caducó consiga otro sin que el administrador lo dé de alta de nuevo. Al usarlo pone su primera contraseña.
4. **Correo sin configurar.** Propuesta: si faltan las variables de Gmail, el servidor arranca con el envío que solo escribe en el registro y avisa al arrancar; ese envío de desarrollo sí escribe el enlace en el registro, porque es la única forma de probarlo en local, y nunca se usa si Gmail está configurado. El escenario 10 se refiere al envío real.
5. **Idioma y contenido del correo.** Propuesta: en español, texto plano, con el nombre del usuario, el enlace, el código, la caducidad de 30 minutos y una línea para quien no lo haya pedido («si no has sido tú, ignora este correo»).
