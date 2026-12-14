# Tareas app/Alejandro/001: Estructura y navegación

> **Estado**: Gate 3 aprobado (2026-12-09)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #10 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/10-estructura-y-navegacion`, desde `develop`.

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Usar Conventional Commits en español e imperativo, sin coautoría.

---

## T3 · App Android

### T3.1 Anfitrión de navegación y destinos provisionales
- **Qué**: sustituir la pantalla provisional por la navegación raíz; declarar los
  destinos acordados y mostrar contenido genérico temporal donde aún no exista
  la pantalla de su funcionalidad.
- **Hecho**: la app abre la cartelera y se puede navegar por los destinos
  provisionales sin cerrar la aplicación.

### T3.2 Destino inicial y control por rol
- **Qué**: seleccionar el destino inicial y permitir o bloquear destinos según
  la sesión y el rol del usuario.
- **Hecho**: invitado y cliente empiezan en cartelera; trabajador en escaneo; un
  acceso de otro rol se bloquea y vuelve al destino inicial del rol.
- **Pruebas**: selección de destino y acceso por rol.

### T3.3 Acceso de invitado y continuación de compra
- **Qué**: dirigir al invitado a inicio de sesión desde funciones privadas y
  conservar el identificador de película solo para continuar el detalle después
  de autenticarse como cliente.
- **Hecho**: se cumple CU-01 y los demás accesos terminan en el destino inicial
  del rol autenticado.
- **Pruebas**: acceso invitado, continuación de detalle y destinos por rol.

### T3.4 Cierre de sesión e historial
- **Qué**: llevar al usuario al inicio de sesión tras cerrar sesión y limpiar la
  navegación autenticada.
- **Hecho**: Atrás no vuelve a una pantalla privada tras cerrar sesión.
- **Pruebas**: cierre de sesión e historial de navegación.

### T3.5 Pruebas y compilación de la app
- **Qué**: completar pruebas de navegación de interfaz y verificar accesibilidad
  básica de los destinos provisionales.
- **Hecho**: `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` pasan desde
  la raíz del repositorio.

---

## T4 · Integración

### T4.1 Verificar la integración con el estado de sesión
- **Qué**: comprobar que la navegación responde a los cambios de `SessionStore`
  causados por inicio de sesión, registro y cierre, sin modificar las pantallas de Joel.
- **Hecho**: se verifican el destino de cliente, el destino de trabajador, la
  reanudación del detalle de película y el retorno al login al borrar la sesión.
- **Límite**: Joel conecta las pantallas reales y sus callbacks en su tarea T4,
  después de que el #10 esté en `develop`.
