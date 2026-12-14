# Spec app/Joel/001: Registro, inicio y cierre de sesión (app)

> **Estado**: Gate 1 aprobado (2026-12-05). Pendiente del plan (Gate 2).  
> **Fecha**: 2026-12-05  
> **Trazabilidad**: HU-01 · HU-03 · RF-01 · RF-02 · RF-03 · RNF-07 · RNF-09 · CP-01 · CP-02 (según `docs/memoria/memoria.tex`)  
> **Capa**: app · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/002-registro-e-inicio-de-sesion/`  
> **Depende de**: issue #10 (estructura base y navegación por rol, de Alejandro) solo para la integración final  
> **Issues de GitHub**: #12 (HU-01) y #14 (HU-03)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que un invitado pueda crear su cuenta de cliente o entrar con la suya desde la app, y que cualquier usuario pueda cerrar la sesión para proteger sus datos en un dispositivo compartido.
- **Actores**: ACT-01 Invitado (se registra o inicia sesión), ACT-02 Cliente y ACT-03 Trabajador (inician y cierran sesión).
- **Alcance incluido**:
  - Pantalla de inicio de sesión (prototipo `03-iniciar-sesion`).
  - Pantalla de registro (prototipo `04-registro`), sin el campo «Código de empleado», que desapareció en el #49.
  - Diálogo «Tu cuenta» con «Volver» y «Cerrar sesión» (prototipo `12-menu-cuenta`).
  - Cada pantalla avisa de su resultado a quien la muestra (sesión iniciada con su rol, cuenta creada, ir al registro, seguir como invitado, sesión cerrada) y no decide por sí misma a qué pantalla se va.
- **Fuera de alcance**:
  - La navegación entre pantallas y la pila del botón «Atrás»: llegan con el #10 y se conectan en la integración (T4).
  - Conservar la sesión al cerrar la app: el almacenamiento local está por decidir en equipo.
  - La recuperación de contraseña (HU-12): enlace «¿Has olvidado tu contraseña?» solo como aviso a quien muestra la pantalla; su pantalla irá en la spec 002.
  - El botón «Acceso de empleado · Demo» del prototipo: el trabajador entra con su cuenta como cualquier usuario.

---

## 2. Requisitos Funcionales (RF)
- **RF-01 (Registro de cliente)**: el invitado crea una cuenta de cliente con nombre, correo y contraseña; si todo va bien, queda con la sesión iniciada y pasa a la cartelera.
- **RF-02 (Inicio de sesión)**: el usuario registrado entra con correo y contraseña; un cliente pasa a la cartelera y un trabajador a la pantalla de escaneo.
- **RF-03 (Cierre de sesión)**: el usuario con sesión la cierra desde el diálogo de su cuenta; la sesión se borra del dispositivo y deja de valer en el servidor.
- **Validaciones y feedback**:
  - La app comprueba antes de enviar: nombre no vacío y de 100 caracteres como mucho, correo con un formato sencillo (texto, `@`, texto, punto, texto) y contraseña de 8 a 128 caracteres. Cada error se muestra bajo su campo y no se envía nada.
  - La validación estricta es la del servidor: si aun así responde con errores por campo, se muestran bajo cada campo.
  - El texto de cada error lo elige la app según el `type` del error del servidor, nunca muestra el mensaje técnico.

---

## 3. Criterios de Aceptación (Escenarios Gherkin)

- **Escenario 1: Registro correcto**
  - **Dado** un invitado en la pantalla de registro,
  - **Cuando** escribe un nombre, un correo nuevo y una contraseña válida y pulsa «Crear cuenta»,
  - **Entonces** la app guarda la sesión del nuevo cliente y avisa de que la cuenta está creada, para pasar a la cartelera.

- **Escenario 2: Datos no válidos en el registro (CP-01)**
  - **Dado** un invitado en la pantalla de registro,
  - **Cuando** deja el nombre vacío, escribe un correo sin formato válido o una contraseña de menos de 8 caracteres y pulsa «Crear cuenta»,
  - **Entonces** ve un error bajo cada campo incorrecto y no se envía ninguna petición.

- **Escenario 3: Correo ya registrado**
  - **Dado** un invitado que se registra con un correo que ya tiene cuenta,
  - **Cuando** pulsa «Crear cuenta»,
  - **Entonces** ve bajo el campo del correo que ese correo ya está registrado y conserva lo que había escrito.

- **Escenario 4: Inicio de sesión según el rol**
  - **Dado** un usuario registrado en la pantalla de inicio de sesión,
  - **Cuando** escribe su correo y contraseña y pulsa «Iniciar sesión»,
  - **Entonces** la app guarda su sesión y avisa con su rol: un cliente pasa a la cartelera y un trabajador a la pantalla de escaneo.

- **Escenario 5: Cuenta de administración**
  - **Dado** un administrador en la pantalla de inicio de sesión,
  - **Cuando** entra con sus credenciales correctas,
  - **Entonces** ve «Esta cuenta es de administración: usa el panel web» y la app no guarda la sesión.

- **Escenario 6: Credenciales incorrectas (CP-02)**
  - **Dado** un usuario en la pantalla de inicio de sesión,
  - **Cuando** escribe un correo o una contraseña incorrectos, o los de una cuenta dada de baja,
  - **Entonces** ve «Correo o contraseña incorrectos», sin saber cuál de los dos falla.

- **Escenario 7: Sin conexión o servidor caído**
  - **Dado** que el dispositivo no tiene conexión o el servidor no responde,
  - **Cuando** el usuario pulsa «Iniciar sesión» o «Crear cuenta»,
  - **Entonces** la app no se cierra, muestra un mensaje de error, conserva lo escrito y permite volver a intentarlo (RNF-07).

- **Escenario 8: Doble pulsación**
  - **Dado** que el usuario ya ha pulsado «Iniciar sesión» o «Crear cuenta»,
  - **Cuando** vuelve a pulsar mientras se espera la respuesta,
  - **Entonces** el botón está desactivado, se ve que la petición está en curso y solo se envía una.

- **Escenario 9: Cerrar sesión**
  - **Dado** un usuario con sesión que abre el diálogo «Tu cuenta»,
  - **Cuando** pulsa «Cerrar sesión»,
  - **Entonces** la app pide al servidor que invalide la sesión, la borra del dispositivo y avisa de que se ha cerrado. «Volver» cierra el diálogo sin hacer nada.

- **Escenario 10: Cerrar sesión sin conexión**
  - **Dado** un usuario con sesión y sin conexión,
  - **Cuando** pulsa «Cerrar sesión»,
  - **Entonces** la sesión se borra igualmente del dispositivo y no se muestra ningún error.

---

## 4. Contrato de Interfaz Asociado
Rutas ya acordadas en `docs/spec/openapi.yaml` y disponibles en el backend de `develop` (spec de backend 002):
- `POST /auth/register` (`201 AuthSession`, `400 validation-failed`, `409 email-already-registered`).
- `POST /auth/login` (`200 AuthSession`, `400 validation-failed`, `401 invalid-credentials`).
- `POST /auth/logout` (`204`, `401 unauthenticated`).

---

## 5. Casos Límite y Errores Funcionales Esperados
- Espacios al principio o al final del correo: no cuentan para el formato.
- Un nombre hecho solo de espacios cuenta como vacío.
- Una contraseña de exactamente 8 caracteres es válida; una de 129 no.
- Un error del servidor no previsto (500, 503 o una respuesta que no se entiende) se muestra como error genérico, con opción de reintentar.
- Cerrar sesión con un token que el servidor ya no reconoce (401) también borra la sesión del dispositivo.

---

## 6. Arnés de Verificación (Alto Nivel)
- **App Android**: tests unitarios de la lógica de las dos pantallas y del cierre de sesión con un servidor simulado: validación, 409, 401, administrador, sin red, doble envío y cierre sin red.
- **Revisión visual**: vistas previas de cada pantalla en sus estados (vacía, con errores, cargando).
- **Accesibilidad (RNF-09)**: descripciones en los iconos, áreas táctiles de 48 dp, contraste suficiente y textos que respetan el tamaño de fuente del sistema.
- **Casos de prueba de la memoria**: CP-01 y CP-02.

---

## 7. Dudas Resueltas en la Clarificación (Gate 1, 2026-12-05)
1. **Navegación**: las pantallas avisan de su resultado y no navegan; se conectan a la navegación del #10 en la integración.
2. **Administrador en la app**: se le indica que use el panel web y no se guarda la sesión.
3. **Cerrar sesión sin conexión**: se borra igualmente la sesión del dispositivo, sin mostrar error.
4. **Mostrar u ocultar la contraseña**: sí, con el icono del ojo, como en los prototipos.
5. **Formato del correo**: comprobación sencilla en la app; la estricta es la del servidor.
