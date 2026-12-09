# Spec app/Alejandro/001: Estructura y navegación

> **Estado**: Gate 1 aprobado (2026-12-09)
> **Trazabilidad**: HU-01, HU-03, HU-04, HU-05, HU-06, HU-07, HU-08, HU-09,
> HU-10, HU-11, HU-12 y HU-13; RF-01, RF-02, RF-03, RF-04, RF-05, RF-06,
> RF-07, RF-08, RF-09, RF-10, RF-12, RF-13, RF-14, RF-15 y RF-17;
> CU-01 y CU-02.
> **Capa**: app · **Persona**: Alejandro
> **Spec relacionada**: `specs/app/Joel/001-registro-e-inicio-de-sesion/`
> **Issue**: #10

## 1. Resumen y contexto

- **Objetivo**: definir los recorridos principales entre las pantallas de la app
  y el acceso a cada recorrido según el rol del usuario.
- **Actores**: ACT-01 Invitado, ACT-02 Cliente y ACT-03 Trabajador.
- **Incluye**:
  - Inicio en la cartelera, accesible para todos, con búsqueda y selección de cine.
  - Acceso de invitados a registro, inicio de sesión y recuperación de contraseña.
  - Destinos de cliente: cartelera, detalle de película, selección de asientos,
    pago, próximas entradas e historial, detalle de entrada y perfil.
  - Destinos de trabajador: escaneo, resultado de validación, aforo y perfil.
  - Acceso restringido según rol y enlaces con los flujos de cuenta definidos
    en las specs de Joel.
- **Fuera de alcance**: comportamiento interno de esas funciones, el panel web
  de administración y decisiones de apariencia o implementación.

## 2. Requisitos relacionados y destinos

- **HU-01, HU-03 y HU-12 / RF-01, RF-02, RF-03 y RF-15**: acceso a registro,
  inicio de sesión, perfil, cierre de sesión y recuperación de contraseña.
- **HU-04 / RF-04, RF-05 y RF-13**: cartelera, búsqueda y selección de cine,
  accesibles para el invitado y el cliente.
- **HU-05 a HU-08 / RF-06 a RF-09**: destinos del recorrido de compra, próximas
  entradas, historial y detalle de entrada, reservados al cliente.
- **HU-09, HU-10, HU-11 y HU-13 / RF-10, RF-12, RF-14 y RF-17**: destinos de
  escaneo, resultado, aforo y acciones de la entrada, según corresponda al
  trabajador o al cliente.
- El administrador gestiona trabajadores desde el panel web; esa interfaz no
  forma parte de la navegación de la app.

## 3. Criterios de aceptación

- **Escenario 1: apertura de la app**
  - **Dado** que una persona abre la aplicación,
  - **Cuando** la aplicación inicia,
  - **Entonces** se muestra la cartelera, también si no ha iniciado sesión.

- **Escenario 2: acceso de invitado a las funciones de cuenta**
  - **Dado** que un invitado está en la cartelera,
  - **Cuando** elige registrarse, iniciar sesión o recuperar la contraseña,
  - **Entonces** se abre el flujo de cuenta correspondiente.

- **Escenario 3: invitado intenta acceder a una función restringida**
  - **Dado** que una persona no ha iniciado sesión,
  - **Cuando** intenta abrir una función reservada a un cliente o trabajador,
  - **Entonces** se le invita a iniciar sesión; si inició desde el detalle de una
    película y se autentica como cliente, continúa con ese detalle según CU-01.
    En los demás casos, tras autenticarse llega al destino inicial de su rol.

- **Escenario 4: destinos de un cliente**
  - **Dado** que un cliente tiene la sesión iniciada,
  - **Cuando** navega por las funciones disponibles para su rol,
  - **Entonces** puede acceder a cartelera, detalle de película, selección de
    asientos, pago, próximas entradas, historial, detalle de entrada y perfil.

- **Escenario 5: destinos de un trabajador**
  - **Dado** que un trabajador inicia sesión correctamente,
  - **Cuando** termina la autenticación y navega por sus funciones,
  - **Entonces** llega al escaneo y puede acceder al resultado de validación,
    al aforo y a su perfil.

- **Escenario 6: cierre de sesión**
  - **Dado** que hay una sesión iniciada,
  - **Cuando** el usuario cierra sesión,
  - **Entonces** se le dirige al inicio de sesión y no puede volver a pantallas
    autenticadas mediante la navegación anterior.

- **Escenario 7: destino de otro rol**
  - **Dado** que un usuario autenticado intenta acceder a un destino no permitido
    para su rol,
  - **Cuando** la app comprueba el acceso,
  - **Entonces** bloquea el destino y le devuelve a la pantalla inicial de su rol.

## 4. Contrato asociado

Esta spec no añade endpoints ni modifica `docs/spec/openapi.yaml`. Cada pantalla
que necesite datos usará los endpoints ya definidos por el contrato y por las
specs de su funcionalidad.

## 5. Casos límite

- El invitado intenta abrir directamente una pantalla privada.
- El usuario intenta volver a una pantalla privada después de cerrar sesión.
- El rol autenticado intenta abrir directamente un destino reservado a otro rol.

## 6. Verificación

- Comprobar los recorridos de invitado, cliente y trabajador.
- Comprobar el acceso restringido por rol y el comportamiento al cerrar sesión.
- Verificar que la navegación sea comprensible y accesible conforme a RNF-09.
