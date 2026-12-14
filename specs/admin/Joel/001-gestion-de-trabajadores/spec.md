# Spec admin/Joel/001: Gestión de trabajadores (panel)

> **Estado**: Gate 1 aprobado (2026-12-11); implementada y validada (2026-12-11).  
> **Fecha**: 2026-12-11  
> **Trazabilidad**: HU-02 · RF-16 · RF-02 (inicio de sesión del administrador) · RF-03 (cierre de sesión) · RNF-05 · RNF-07 · RNF-09 · CP-15 (según `docs/memoria/memoria.tex`) · ADR-005, ADR-012 (`MEMORY.md`)  
> **Capa**: admin · **Persona**: Joel Morera Apaza  
> **Specs de la misma HU en otras capas**: `specs/backend/Joel/006-cuentas-de-trabajador/`  
> **Depende de**: `specs/backend/Joel/002-registro-e-inicio-de-sesion/` (inicio y cierre de sesión) y `specs/backend/Joel/006-cuentas-de-trabajador/` (rutas `/admin/workers`), ya en `develop`  
> **Issue de GitHub**: #13 (HU-02)

---

## 1. Resumen y Contexto de Negocio
- **Objetivo**: que el administrador del cine gestione desde un panel web sencillo las cuentas de los trabajadores que validan entradas: darlas de alta, verlas, modificarlas, darlas de baja y reactivarlas (HU-02).
- **Actores**: ACT-05 Administrador. Indirectamente, ACT-03 Trabajador, que recibe el correo de alta.
- **Alcance incluido**:
  - Inicio y cierre de sesión del administrador en el panel.
  - Lista de trabajadores, activos y dados de baja.
  - Formulario de alta.
  - Edición del nombre y del correo de un trabajador.
  - Baja (con confirmación) y reactivación.
- **Fuera de alcance**:
  - El envío del correo y el alta de la contraseña del trabajador (backend y app).
  - Gestionar clientes u otros administradores.
  - Borrar cuentas definitivamente: la baja las conserva.
  - Recuperar la contraseña del administrador desde el panel.

---

## 2. Requisitos Funcionales (RF)
- **RF-02 / RF-03 (Acceso)**: el panel pide correo y contraseña. Solo entra una cuenta de administrador; un cliente o un trabajador con credenciales correctas ve que no tiene acceso al panel y no se queda con la sesión abierta. El administrador puede cerrar sesión desde cualquier pantalla, y después no puede volver atrás a pantallas del panel.
- **RF-16 (Lista)**: muestra todos los trabajadores en el orden que da el servidor, con nombre, correo, estado (activo o de baja), si ya ha puesto su contraseña y la fecha de alta. Con la lista vacía se muestra un mensaje que invita a dar de alta el primero.
- **RF-16 (Alta)**: el administrador escribe nombre y correo. Al guardar, el trabajador aparece en la lista y el panel avisa de que se le ha enviado un correo para poner su contraseña.
- **RF-16 (Modificar)**: el administrador cambia el nombre, el correo o los dos. Si cambia el correo de un trabajador que aún no tiene contraseña, el panel avisa de que se ha enviado un correo nuevo a la dirección nueva.
- **RF-16 (Baja)**: pide confirmación con el nombre del trabajador y avisa de que no podrá iniciar sesión desde ese momento. Tras la baja, la lista lo muestra como dado de baja.
- **Reactivar**: un trabajador dado de baja se puede reactivar desde la lista, sin confirmación.
- **Validaciones y feedback**:
  - Nombre obligatorio, de 100 caracteres como máximo.
  - Correo obligatorio, con formato válido y de 254 caracteres como máximo.
  - Los errores se muestran bajo cada campo, sin enviar nada.
  - Un correo ya registrado se muestra como error bajo el campo del correo (HU-02, criterio 2).
  - Cada operación muestra que está en curso y desactiva su botón hasta terminar.
- **Sesión caducada**: si el servidor deja de aceptar la sesión, el panel vuelve al inicio de sesión con un aviso.
- **RNF-05**: el panel no muestra ni guarda contraseñas de trabajadores, y la contraseña del administrador no se guarda en el navegador.

---

## 3. Criterios de Aceptación

- **Escenario 1: Inicio de sesión del administrador**
  - **Dado** el panel sin sesión,
  - **Cuando** el administrador escribe su correo y su contraseña y entra,
  - **Entonces** ve la lista de trabajadores.

- **Escenario 2: Credenciales incorrectas o cuenta sin permiso**
  - **Dado** el inicio de sesión del panel,
  - **Cuando** alguien entra con una contraseña incorrecta, o con una cuenta de cliente o de trabajador,
  - **Entonces** ve «Correo o contraseña incorrectos» en el primer caso y «Esta cuenta no tiene acceso al panel» en el segundo, y sigue sin sesión.

- **Escenario 3: Alta de un trabajador (CP-15)**
  - **Dado** el administrador en la lista,
  - **Cuando** da de alta a «Luis Pérez» con «luis@correo.es»,
  - **Entonces** ve el aviso de que se le ha enviado un correo, y Luis aparece en la lista como activo y sin contraseña todavía.

- **Escenario 4: Correo ya registrado**
  - **Dado** una cuenta con «luis@correo.es»,
  - **Cuando** el administrador da de alta otro trabajador con ese correo,
  - **Entonces** ve bajo el campo del correo que ya está registrado, conserva lo escrito y no se crea nada.

- **Escenario 5: Datos no válidos**
  - **Dado** el formulario de alta o de edición,
  - **Cuando** deja el nombre en blanco o escribe un correo mal formado y guarda,
  - **Entonces** ve el error bajo el campo y no se envía nada.

- **Escenario 6: Modificar un trabajador**
  - **Dado** un trabajador sin contraseña todavía,
  - **Cuando** el administrador cambia su nombre y su correo y guarda,
  - **Entonces** la lista muestra los datos nuevos y el panel avisa de que se ha enviado un correo nuevo a la dirección nueva.

- **Escenario 7: Baja (CP-15)**
  - **Dado** un trabajador activo,
  - **Cuando** el administrador pulsa dar de baja y confirma,
  - **Entonces** la lista lo muestra como dado de baja; si cancela la confirmación, no cambia nada.

- **Escenario 8: Reactivar**
  - **Dado** un trabajador dado de baja,
  - **Cuando** el administrador lo reactiva,
  - **Entonces** la lista lo muestra como activo.

- **Escenario 9: Cierre de sesión**
  - **Dado** el administrador con sesión,
  - **Cuando** cierra sesión,
  - **Entonces** vuelve al inicio de sesión y el botón «Atrás» del navegador no le devuelve a la lista.

- **Escenario 10: Sesión caducada o revocada**
  - **Dado** el panel abierto con una sesión que el servidor ya no acepta,
  - **Cuando** el administrador hace cualquier operación,
  - **Entonces** vuelve al inicio de sesión con el aviso de que la sesión ha caducado.

- **Escenario 11: Servidor no disponible**
  - **Dado** que el servidor no responde,
  - **Cuando** el administrador carga la lista o guarda un formulario,
  - **Entonces** ve un error con la opción de reintentar y conserva lo escrito.

- **Escenario 12: Trabajador que ya no existe**
  - **Dado** que otro administrador u otra pestaña ha cambiado los datos,
  - **Cuando** el administrador edita un trabajador que el servidor ya no encuentra,
  - **Entonces** ve que el trabajador no existe y la lista se recarga.

---

## 4. Contrato de Interfaz Asociado
Rutas ya acordadas en `docs/spec/openapi.yaml` y disponibles en `develop`:
- `POST /auth/login` (`200 AuthSession`, `400`, `401`) y `POST /auth/logout`.
- `GET /admin/workers` (`200 Worker[]`, `401`, `403`).
- `POST /admin/workers` (`201 Worker`, `400`, `401`, `403`, `409`).
- `GET /admin/workers/{workerId}` (`200`, `401`, `403`, `404`).
- `PATCH /admin/workers/{workerId}` (`200`, `400`, `401`, `403`, `404`, `409`).
- `DELETE /admin/workers/{workerId}` (`204`, `401`, `403`, `404`).

En principio no hace falta cambiar el contrato; el plan lo confirmará.

---

## 5. Casos Límite
- Doble pulsación en guardar o en confirmar la baja: solo se envía una petición.
- Nombre o correo con espacios alrededor: el servidor los quita y la lista muestra el valor guardado.
- Guardar la edición sin cambiar nada: no se envía nada y el formulario se cierra.
- Cambiar el correo al mismo en otras mayúsculas: se guarda sin aviso de correo nuevo.
- Dos trabajadores con el mismo nombre: se distinguen por el correo.
- Cerrar sesión sin conexión: el panel olvida la sesión igualmente.

---

## 6. Arnés de Verificación
- Tests unitarios de los formularios (validación, error de correo repetido, doble envío) y del acceso (credenciales incorrectas, cuenta sin permiso, sesión caducada).
- Tests del cliente de la API con respuestas simuladas según el contrato.
- Accesibilidad (RNF-09): todo se puede usar con el teclado, los campos tienen etiqueta, los errores se anuncian al lector de pantalla y el estado no depende solo del color.
- Caso de prueba de la memoria: CP-15, de principio a fin con el backend local, el panel y la app.

---

## 7. Dudas Resueltas en la Clarificación (Gate 1, 2026-12-11)
1. **Reactivar sin confirmación**: no quita acceso a nadie; la baja sí pide confirmación.
2. **Editar con el mismo formulario del alta**, abierto con los datos del trabajador, para no repetir validaciones.
3. **Sin reenvío del correo de alta**: el contrato no tiene una ruta para ello. Si el trabajador no recibe el correo, usa «¿Has olvidado tu contraseña?» en la app (spec 006, decisión 1), y el panel lo indica junto a los trabajadores sin contraseña.
4. **La sesión se conserva al recargar** o al abrir otra pestaña, hasta que se cierra sesión o caduca. Cómo se guarda se decide en el plan.
5. **Pendiente para el plan (Gate 2)**: las librerías del panel y el acceso del navegador al servidor desde otro origen se deciden con Alejandro (`admin/AGENTS.md`).
