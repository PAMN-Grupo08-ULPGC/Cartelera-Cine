# Tareas app/Alejandro/009: Diseño visual según los prototipos

> **Estado**: Gate 3 aprobado (2026-12-13)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Capa**: app · **Persona**: Alejandro · **Issue**: ninguna
> **Rama**: `feature/diseno-visual-de-la-app`, desde `develop` (`a4fd408`).

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque; no se
  modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- Solo se cambia la presentación: ni flujos, ni textos de negocio, ni
  ViewModel, ni el contrato (`docs/spec/openapi.yaml` 1.4.0).
- Las pruebas existentes deben seguir pasando; solo se adaptan si dependen de
  la firma del tema o de un texto concreto.

---

## T3 · App Android

### T3.1 Sistema de diseño
- **Qué**: `Color.kt` con los roles de las paletas oscura y clara, `Theme.kt`
  sin color dinámico, `Type.kt` con la escala de los prototipos y `Shape.kt`.
- **Hecho**: la app arranca con el tema oscuro del sistema de diseño cuando el
  dispositivo está en modo oscuro y con el claro equivalente cuando no; no
  queda ningún uso de Material You.
- **Pruebas**: compilación, `test` y las pruebas instrumentadas existentes.
- **Dependencia**: ninguna.

### T3.2 Componentes comunes
- **Qué**: `ui/components/` con `AppTopBar`, `PrimaryButton`,
  `OutlinedActionButton`, `AppTextField`, `MessageState`, `LoadingState`,
  `InfoCard` y `AppDialog`, cada uno con su prueba de interfaz mínima.
- **Hecho**: los componentes se ven con el sistema de diseño y responden a
  sus acciones.
- **Pruebas**: `androidTest` de cada componente.
- **Dependencia**: T3.1.

### T3.3 Bloque de acceso
- **Qué**: aplicar el sistema y los componentes a inicio de sesión, registro,
  recuperación y nueva contraseña, y al diálogo de cuenta.
- **Hecho**: las pantallas de acceso se ven como sus prototipos y conservan
  todos sus estados de validación.
- **Pruebas**: las pruebas de interfaz de esas pantallas siguen pasando.
- **Dependencia**: T3.2.

### T3.4 Catálogo y detalle de película
- **Qué**: cartelera (invitado y registrado), selector de cine, filtros,
  búsqueda y tarjetas de película; detalle con póster y sesiones.
- **Hecho**: las dos pantallas se reconocen como los prototipos 01, 02 y 08.
- **Pruebas**: `CatalogScreenTest` y `MovieDetailScreenTest` siguen pasando.
- **Dependencia**: T3.2.

### T3.5 Compra
- **Qué**: selección de asientos (mapa, leyenda, total) y pago simulado.
- **Hecho**: se reconocen los prototipos 06 y 07 y el flujo de compra no cambia.
- **Pruebas**: pruebas existentes de asientos y pago.
- **Dependencia**: T3.2.

### T3.6 Entradas
- **Qué**: lista de entradas e historial, detalle con QR, compartir y
  interruptor del aviso previo.
- **Hecho**: se reconocen los prototipos 05 y 09, y el QR mantiene fondo blanco.
- **Pruebas**: `MyTicketsScreenTest`, `TicketDetailScreenTest` y
  `TicketOfflineQrTest`.
- **Dependencia**: T3.2.

### T3.7 Trabajador
- **Qué**: escaneo, resultado de validación, consulta de aforo y aforo.
- **Hecho**: se reconocen los prototipos 10 y 11 y los colores de válido y
  rechazado se distinguen sin depender solo del color.
- **Pruebas**: pruebas de esas pantallas.
- **Dependencia**: T3.2.

---

## T4 · Integración

### T4.1 Capturas y revisión final
- **Qué**: capturar en el AVD `Pixel_10` todas las pantallas principales en oscuro y en claro, revisar el contraste de los textos y la fuente máxima, y pasarlas al usuario para comparar con los prototipos.
- **Hecho**: cada pantalla con prototipo tiene su captura y el usuario confirma el parecido o pide ajustes.
- **Dependencia**: T3.1 a T3.7.

### T4.2 Verificación manual y casos de prueba
- **Qué**: recorrer la app con TalkBack en las pantallas principales, anotar los CP de la memoria que dependan de la interfaz y documentar los resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: los recorridos posibles quedan anotados.
- **Dependencia**: T4.1.
