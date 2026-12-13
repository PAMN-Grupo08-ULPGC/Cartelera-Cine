# Tareas app/Alejandro/008: Compartir entrada

> **Estado**: Gate 3 aprobado (2026-12-13)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #52 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/52-compartir-entrada`, desde `develop` (`0b7594f`).

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel ni `docs/memoria/memoria.tex` sin aprobación.
- El contrato no cambia: no se modifica `docs/spec/openapi.yaml` (1.4.0).

---

## T3 · App Android

### T3.1 Tarjeta compartible de la entrada
- **Qué**: `ui/tickets/TicketShareCard.kt`, un composable de solo lectura con
  película, cine y sala, fecha y hora, asiento y QR, con fondo claro y
  tipografía propia (`TicketShareStyle`) para no depender del tema ni de la
  fuente del sistema.
- **Hecho**: la tarjeta muestra los seis datos y el QR con un tamaño legible.
- **Pruebas**: prueba de interfaz de que se ven todos los datos y el QR.
- **Dependencia**: ninguna.
- **Límite**: no captura ni comparte todavía.

### T3.2 Captura e imagen PNG
- **Qué**: capturar la tarjeta con `rememberGraphicsLayer()` (compuesta solo
  mientras se comparte, invisible) y escribir el PNG en
  `cacheDir/shared_tickets/ticket-<id>.png`.
- **Hecho**: se genera un PNG no vacío con el contenido de la tarjeta y se
  borra cuando se pide.
- **Pruebas**: prueba instrumentada de que el fichero existe, no está vacío y
  se borra; unitaria del borrado con un fichero temporal.
- **Dependencia**: T3.1.
- **Límite**: sin abrir el selector.

### T3.3 Compartir con FileProvider
- **Qué**: `ui/tickets/TicketSharing.kt` con la intención `ACTION_SEND` de tipo
  `image/png`, el `EXTRA_STREAM` de `FileProvider`, el permiso de lectura y el
  selector del sistema; el `provider` y `res/xml/file_paths.xml` en el manifest.
- **Hecho**: la intención apunta al fichero y el selector se abre con una app
  compatible.
- **Pruebas**: instrumentada de la URI y del tipo de la intención.
- **Dependencia**: T3.2.
- **Límite**: solo el manifest, el XML y el archivo nuevo.

### T3.4 Botón y estado en el detalle
- **Qué**: `isSharing` y `shareError` en `TicketDetailUiState`; `canShare`,
  `onSharePrepared`, `onShareError`, `onShareDismissed` en el ViewModel; botón
  «Compartir» de 48 dp con descripción, deshabilitado en entradas usadas con
  explicación, indicador mientras se prepara, aviso con reintentar y borrado
  del PNG al salir.
- **Hecho**: se comparte una entrada válida, no una usada, y un error muestra
  el aviso sin bloquear.
- **Pruebas**: `TicketDetailViewModelTest` y prueba de interfaz del detalle.
- **Dependencia**: T3.1 a T3.3.
- **Límite**: solo el detalle de la entrada y sus textos.

### T3.5 Suite completa y compilación
- **Qué**: completar las pruebas y comprobar todo.
- **Hecho**: `.\gradlew.bat test`, `assembleDebug`, `assembleDebugAndroidTest`
  y `connectedAndroidTest` pasan con el AVD `Pixel_10`.
- **Dependencia**: T3.1 a T3.4.

---

## T4 · Integración

### T4.1 Prueba real en el AVD
- **Qué**: compartir la imagen de una entrada de ejemplo por una app de prueba instalada en el AVD, abrir el QR compartido y validarlo con la pantalla de la spec 005; repetir la validación para comprobar que la segunda se rechaza.
- **Hecho**: la imagen llega, el QR se lee y la segunda validación responde «entrada ya usada».
- **Dependencia**: T3.1 a T3.4.

### T4.2 Verificación manual y casos de prueba
- **Qué**: recorrer el detalle con el interruptor de fuente máxima y TalkBack, anotar CP-09 y la propuesta de CP-17 y documentar los resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: los recorridos posibles quedan hechos y anotados.
- **Dependencia**: T4.1.
- **Límite**: no se modifica `docs/memoria/memoria.tex` sin aprobación.
