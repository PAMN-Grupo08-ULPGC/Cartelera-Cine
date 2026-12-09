# Plan técnico app/Alejandro/001: Estructura y navegación

> **Estado**: Gate 2 aprobado (2026-12-09)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado)
> **Issue**: #10
> **Arquitectura**: Navigation Compose, MVVM y `SessionStore` en memoria
> (ADR-008 y ADR-025).

---

## 1. Contrato

No se modifica `docs/spec/openapi.yaml`: la navegación no añade comunicación
con el backend ni cambia rutas, DTO o respuestas.

## 2. Navegación de la app

- Sustituir la pantalla provisional de `MainActivity` por el anfitrión principal
de Navigation Compose, ya incluido en el proyecto.
- Definir destinos públicos para cartelera, inicio de sesión, registro y acceso
al flujo de recuperación de contraseña.
- Definir destinos de cliente para detalle de película, selección de asientos,
pago, próximas entradas, historial, detalle de entrada y perfil.
- Definir destinos de trabajador para escaneo, resultado de validación, aforo
y perfil. El panel del administrador queda fuera de la app.
- Pasar identificadores de recursos entre destinos cuando sean necesarios;
no transportar objetos completos de la API por la navegación.
- Para pantallas todavía no implementadas, usar destinos provisionales genéricos.
Se reemplazarán al integrar la pantalla de su spec funcional, sin alterar el
comportamiento interno de dichas funcionalidades en esta spec.

## 3. Sesión, roles y recorridos

- Consultar el `StateFlow` de `SessionStore`; `null` representa al invitado y el
rol de `AuthSession.user` determina el destino inicial tras autenticarse.
- El invitado comienza en la cartelera. Un cliente comienza en la cartelera y
un trabajador en el escaneo. La cuenta ADMIN no obtiene una sesión de app, de
acuerdo con la spec de autenticación de Joel.
- Si el invitado intenta abrir una función privada, dirigirlo al inicio de
sesión. Conservar el identificador de película solo cuando se solicite su
detalle; tras autenticarse como cliente, continuar con ese detalle (CU-01).
En los demás casos, dirigir al destino inicial del rol.
- Bloquear destinos de otros roles y regresar al destino inicial del rol actual.
- Al cerrar sesión, dirigir al inicio de sesión y limpiar el historial privado
para que Atrás no recupere pantallas autenticadas (RF-03).
- La sesión continúa almacenándose solo en memoria; no se añade persistencia
local mientras esa decisión siga pendiente de acuerdo del equipo.

## 4. Integración con las pantallas de cuenta

- Respetar los callbacks de `LoginScreen`, `RegisterScreen` y `AccountDialog`;
estas pantallas informan de sus resultados y la navegación decide el destino.
- No modificar la lógica interna de esas pantallas ni sus ViewModels, que
pertenecen a la spec de app de Joel.
- Dejar los destinos provisionales preparados para que Joel conecte las pantallas
de cuenta en su tarea T4, cuando esta spec esté en `develop`.

## 5. Verificación

- Tests de la selección del destino inicial para invitado, cliente y trabajador.
- Tests de acceso restringido, reanudación del detalle tras autenticarse,
bloqueo entre roles y limpieza del historial al cerrar sesión.
- Pruebas de navegación de interfaz para comprobar el mapa de destinos y el
comportamiento del botón Atrás.
- Ejecutar `.\gradlew.bat test` y `.\gradlew.bat assembleDebug` desde la raíz.
- No se añaden dependencias: el proyecto ya incluye Navigation Compose y las
herramientas de pruebas de interfaz Compose.

## 6. Dependencias y límites

- Las pantallas reales de cartelera, detalle, compra, entradas, validación y
aforo se integran desde sus propias specs y no se implementan aquí.
- La integración de las pantallas de cuenta depende de `specs/app/Joel/001` y
se completa después de que esta spec llegue a `develop`.
- No se modifica la API, la base de datos ni el almacenamiento local de sesión.
