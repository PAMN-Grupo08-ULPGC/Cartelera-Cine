# Spec app/Joel/004: Recuperación de contraseña (app)

> **Estado**: Gate 1 aprobado (2026-12-10).  
> **Fecha**: 2026-12-10  
> **Trazabilidad**: HU-12 · RF-15 · RNF-05 · RNF-07 · RNF-09 · CP-14 (según `docs/memoria/memoria.tex`)  
> **Capa**: app · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/005-recuperacion-de-contrasena/`  
> **Depende de**: `specs/app/Joel/001-registro-e-inicio-de-sesion/`, que tiene el acceso «¿Has olvidado tu contraseña?»  
> **Issue de GitHub**: #51

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que quien ha olvidado su contraseña recupere el acceso desde el móvil.
- **Actores**: ACT-01 Invitado. También sirve al ACT-03 Trabajador recién dado de alta para poner su primera contraseña.
- **Alcance incluido**:
  - Pantalla para pedir el correo.
  - Pantalla para poner la contraseña nueva.
  - Abrir la app desde el enlace del correo.
- **Fuera de alcance**:
  - El envío del correo (backend).
  - Cambiar la contraseña con la sesión iniciada.

---

## 2. Requisitos Funcionales (RF)
- **RF-15 (Pedir el correo)**: desde el inicio de sesión, el usuario escribe su correo y lo envía. Siempre ve el mismo mensaje, exista o no la cuenta.
- **RF-15 (Contraseña nueva)**: el usuario indica el código y escribe la contraseña nueva dos veces.
- **RF-15 (Enlace)**: al abrir el enlace del correo en el móvil, la app muestra la pantalla de la contraseña nueva con el código ya puesto. El código también se puede escribir a mano.
- **Después del cambio**: la app lleva al inicio de sesión e informa de que la contraseña se ha cambiado.
- **Validaciones y feedback**:
  - Correo con formato válido.
  - Contraseña de 8 a 128 caracteres, igual en los dos campos.
  - Los errores se muestran bajo cada campo, sin enviar nada.
- **RNF-05**: la app no guarda ni registra el código ni la contraseña.

---

## 3. Criterios de Aceptación

- **Escenario 1: Pedir el correo**
  - **Dado** un invitado en el inicio de sesión,
  - **Cuando** pulsa «¿Has olvidado tu contraseña?», escribe su correo y envía,
  - **Entonces** ve que, si hay una cuenta con ese correo, recibirá un mensaje, y puede pasar a escribir el código.

- **Escenario 2: Correo mal escrito**
  - **Dado** la pantalla de pedir el correo,
  - **Cuando** envía algo que no es un correo,
  - **Entonces** ve el error bajo el campo y no se envía nada.

- **Escenario 3: Abrir el enlace**
  - **Dado** el correo de recuperación en el móvil,
  - **Cuando** pulsa el enlace,
  - **Entonces** se abre la app en la contraseña nueva con el código puesto.

- **Escenario 4: Cambio correcto (CP-14)**
  - **Dado** un código válido,
  - **Cuando** escribe dos veces una contraseña válida y guarda,
  - **Entonces** vuelve al inicio de sesión con un aviso, y puede entrar con la nueva.

- **Escenario 5: Las contraseñas no coinciden o son cortas**
  - **Dado** la pantalla de la contraseña nueva,
  - **Cuando** guarda,
  - **Entonces** ve el error bajo el campo y no se envía nada.

- **Escenario 6: Código caducado, usado o erróneo**
  - **Dado** un código que ya no sirve,
  - **Cuando** guarda,
  - **Entonces** ve que no es válido y puede pedir otro correo.

- **Escenario 7: Sin conexión**
  - **Dado** que no hay conexión,
  - **Cuando** envía cualquiera de los dos formularios,
  - **Entonces** ve el error, conserva lo escrito y puede reintentar.

- **Escenario 8: Doble pulsación**
  - **Dado** un envío en curso,
  - **Cuando** vuelve a pulsar,
  - **Entonces** el botón está desactivado y solo se envía una petición.

---

## 4. Contrato de Interfaz Asociado
Rutas ya acordadas en `docs/spec/openapi.yaml` y disponibles en `develop`:
- `POST /auth/password-reset-requests` (`202`, `400`).
- `POST /auth/password-resets` (`204`, `400`, `410 reset-link-invalid`).

La dirección del enlace la configura el backend con `PASSWORD_RESET_URL`: tiene que apuntar a la dirección que abre la app.

---

## 5. Casos Límite
- El enlace se abre con una sesión iniciada: la app no cambia la contraseña de la sesión actual; muestra la pantalla igualmente y, al terminar, cierra la sesión del dispositivo, porque el servidor cierra todas.
- El enlace llega sin código: la pantalla se abre con el campo vacío.
- El código se pega con espacios alrededor: se ignoran.

---

## 6. Arnés de Verificación
- Tests unitarios de las dos pantallas: validación, envío correcto, código no válido, sin red y doble envío.
- Vistas previas de cada estado.
- Accesibilidad (RNF-09): áreas táctiles de 48 dp, errores anunciados por el lector de pantalla y tamaño de fuente del sistema.
- Casos de prueba de la memoria: CP-14, con el correo escrito en el registro del servidor local.

---

## 7. Dudas Resueltas en la Clarificación (Gate 1, 2026-12-10)
1. **Cómo se llega a la contraseña nueva**: con el enlace, que abre la app, y también escribiendo el código. Algunos clientes de correo no dejan pulsar enlaces que abren apps, y no hay dominio web propio.
2. **Repetir la contraseña**: se pide dos veces, para que una errata no deje al usuario sin acceso otra vez.
