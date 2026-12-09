# Spec app/Alejandro/001: Estructura y navegación

> **Estado**: Borrador — pendiente de revisión
> **Trazabilidad**: HU-03, HU-04, HU-05, HU-06, HU-07, HU-08, HU-09 y HU-11;
> RF-02, RF-03, RF-04, RF-05, RF-06, RF-07, RF-08, RF-09, RF-10 y RF-14;
> CU-01 y CU-02.
> **Capa**: app · **Persona**: Alejandro
> **Spec relacionada**: `specs/app/Joel/001-registro-e-inicio-de-sesion/`
> **Issue**: #10

## 1. Resumen y contexto

- **Objetivo**: definir los recorridos principales entre las pantallas de la app
  y el acceso a cada recorrido según el rol del usuario.
- **Actores**: ACT-01 Invitado, ACT-02 Cliente y ACT-03 Trabajador.
- **Incluye**:
  - Inicio en la cartelera, accesible para todos.
  - Acceso a los recorridos de cliente y trabajador tras autenticarse.
  - Invitación a iniciar sesión al intentar acceder como invitado a una función
    restringida.
  - Enlaces con las pantallas de cuenta definidas en la spec de Joel.
- **No incluye**: comportamiento interno de cada funcionalidad ni decisiones
  de apariencia o implementación de la navegación.

## 2. Requisitos relacionados

- **HU-03 / RF-02 / RF-03**: iniciar y cerrar sesión; el destino tras el acceso
  depende del rol y no debe quedar accesible una pantalla privada tras cerrar
  sesión.
- **HU-04 / RF-04 / RF-05**: la cartelera es accesible para invitados y clientes.
- **HU-05 a HU-08 / RF-06 a RF-09**: destinos del recorrido de compra y consulta
  de entradas, reservados al cliente.
- **HU-09 / RF-10 y HU-11 / RF-14**: destinos de escaneo y consulta de aforo,
  reservados al trabajador.

## 3. Criterios de aceptación

- **Escenario 1: apertura de la app**
  - **Dado** que una persona abre la aplicación,
  - **Cuando** la aplicación inicia,
  - **Entonces** se muestra la cartelera, también si no ha iniciado sesión.

- **Escenario 2: invitado intenta acceder a una función restringida**
  - **Dado** que la persona no ha iniciado sesión,
  - **Cuando** intenta acceder a una función reservada a un cliente o trabajador,
  - **Entonces** se le invita a iniciar sesión y, tras autenticarse, se continúa
    el recorrido si el rol tiene permiso.

- **Escenario 3: acceso de un cliente**
  - **Dado** que un cliente inicia sesión correctamente,
  - **Cuando** la autenticación termina,
  - **Entonces** permanece en la cartelera y puede acceder a sus recorridos de
    compra, entradas e historial, y a su perfil.

- **Escenario 4: acceso de un trabajador**
  - **Dado** que un trabajador inicia sesión correctamente,
  - **Cuando** la autenticación termina,
  - **Entonces** se le dirige al escaneo de entradas y puede acceder al aforo
    desde el recorrido de validación.

- **Escenario 5: cierre de sesión**
  - **Dado** que hay una sesión iniciada,
  - **Cuando** el usuario cierra sesión,
  - **Entonces** no puede volver a una pantalla privada usando la navegación
    anterior y vuelve al acceso público.

## 4. Contrato asociado

Esta spec no añade endpoints ni modifica `docs/spec/openapi.yaml`. Cada pantalla
que necesite datos usará los endpoints ya definidos por el contrato y por las
specs de su funcionalidad.

## 5. Casos límite

- El invitado intenta abrir directamente una pantalla privada.
- El usuario intenta volver a una pantalla privada después de cerrar sesión.
- El rol autenticado no tiene permiso para el destino solicitado.

## 6. Verificación

- Comprobar los recorridos de invitado, cliente y trabajador.
- Comprobar el acceso restringido por rol y el comportamiento al cerrar sesión.
- Verificar que la navegación sea comprensible y accesible conforme a RNF-09.
