# Tareas app/Alejandro/005: Validación de entradas por QR

> **Estado**: Borrador (Gate 3 pendiente de aprobación)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #20 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/20-validacion-de-entradas-qr`, desde `develop`.

Reglas para todas las tareas:
- Se hacen en orden y se explican antes de implementar cada bloque de unas 50
  líneas como máximo; no se modifica código sin aprobación explícita.
- Cada tarea termina cuando su criterio «Hecho» se cumple y pasan sus pruebas.
  Entonces se hace un commit propio en esta rama.
- Conventional Commits en español e imperativo, sin coautoría.
- No se tocan las specs de Joel. El contrato ya está actualizado con
  `showtimeId` en `TicketValidation` (Gate 2, versión 1.4.0).
- Los archivos de la spec 001 solo se tocan en T4.1, con la autorización del
  Gate 2.
- Mientras la ruta no esté en el backend de `develop`, se usan datos de prueba
  que siguen el contrato y Prism.

---

## T3 · App Android

### T3.1 Dependencias de cámara y permiso
- **Qué**: añadir a `gradle/libs.versions.toml` y `app/build.gradle.kts`
  CameraX (`camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`)
  y ML Kit Barcode Scanning (`com.google.mlkit:barcode-scanning`, modelo
  empaquetado). Declarar `CAMERA` y `uses-feature camera.any` con
  `required=false` en `AndroidManifest.xml`.
- **Hecho**: Gradle sincroniza y `assembleDebug` compila con las dependencias;
  el permiso está declarado y la app sigue instalándose en un dispositivo sin
  cámara.
- **Pruebas**: `.\gradlew.bat assembleDebug`.
- **Dependencia**: ninguna.
- **Límite**: la dependencia está autorizada por la opción A del Gate 2.

### T3.2 DTOs, `ProblemDetail` y llamada a la API
- **Qué**: `TicketValidationRequest` y `TicketValidation` (con `showtimeId`)
  en `data/remote/dto/TicketValidationDtos.kt`; `firstUsedAt` y
  `showtimeStartsAt` opcionales en `ProblemDetail`; esos mismos campos y los
  tipos `ticket-already-used`, `ticket-outside-time-window` y `ticket-invalid`
  en `ApiError`; y `validateTicket()` en `ApiService`.
- **Hecho**: los DTO se decodifican desde los ejemplos del contrato y la ruta
  coincide con `docs/spec/openapi.yaml`.
- **Pruebas**: decodificación de `TicketValidation`, de `ProblemDetail` con
  `firstUsedAt` y con `showtimeStartsAt`, campos extra ignorados y campo
  obligatorio ausente detectado como incumplimiento del contrato.
- **Dependencia**: ninguna (el contrato ya está actualizado).

### T3.3 Repositorio de validación
- **Qué**: `TicketValidationRepository` con `ValidationOutcome`
  (`Valid`, `Rejected` y `Failed`), `RejectionReason` y `ValidationError`.
- **Hecho**: `201` devuelve la entrada; `400`, `409` de cada tipo y `422`
  devuelven su rechazo con la hora cuando existe; `401`, `403`, red y `5xx`
  devuelven su error; `CancellationException` se propaga.
- **Pruebas**: cada código con un `ApiService` falso, `409` con y sin hora,
  red, `5xx` y cancelación.
- **Dependencia**: T3.2.

### T3.4 Estado y ViewModel del escaneo
- **Qué**: `WorkerScanUiState` y `WorkerScanViewModel` con el estado del
  permiso, las fases (`SCANNING`, `VALIDATING`, `VALID`, `REJECTED`, `ERROR`),
  `onQrDetected`, `retry`, `scanAnother`, la navegación de un solo uso para
  `401/403` y la `Factory`.
- **Hecho**: se cumplen los escenarios 1 a 7 y 10 a 13 de la spec a nivel de
  estado; una lectura durante la validación o con un resultado en pantalla se
  ignora; la rotación conserva el resultado sin repetir la petición.
- **Pruebas**: transiciones de fase, lectura repetida ignorada, `retry`,
  `scanAnother`, `401/403` consumido una vez y conservación del estado.
- **Dependencia**: T3.3.

### T3.5 Vista de cámara y lectura de QR
- **Qué**: `QrScannerView` en Compose con `PreviewView`, CameraX y
  `ImageAnalysis` (`STRATEGY_KEEP_ONLY_LATEST`), y un `QrAnalyzer` con
  implementación ML Kit (solo formato QR) y una falsa para los tests. Cerrar
  siempre el `ImageProxy` y enlazar la cámara al ciclo de vida del escaneo.
- **Hecho**: la vista previa funciona en el AVD o en un móvil, se lee un QR y
  al navegar al resultado la cámara se libera; el analizador es sustituible en
  los tests.
- **Pruebas**: prueba manual en el AVD con un QR en pantalla y test de que un
  analizador falso entrega el código al ViewModel.
- **Dependencia**: T3.1 y T3.4.

### T3.6 Pantalla de escaneo
- **Qué**: `WorkerScanScreen` con la vista de la cámara, el marco y la
  instrucción, los estados del permiso (conceder, explicar, abrir ajustes) y el
  error si no hay cámara.
- **Hecho**: se cumplen los escenarios 8, 9 y 14 (parte de escaneo); nunca se
  queda en blanco.
- **Pruebas**: interfaz con permiso denegado (explicación y ajustes), reintento,
  permiso concedido con analizador falso y accesibilidad de la vista previa.
- **Dependencia**: T3.5.

### T3.7 Pantalla de resultado
- **Qué**: `ValidationResultScreen` con el resultado válido (verde, datos de la
  entrada, aforo y «Escanear otra»), los rechazos (rojo, motivo y hora) y el
  error (reintentar y escanear otra), con accesibilidad RNF-09.
- **Hecho**: se cumplen los escenarios 1 a 7 y 14 (parte de resultado); el
  resultado se anuncia al lector de pantalla y no se distingue solo por color.
- **Pruebas**: interfaz de válido, ya usado, fuera de horario, QR inválido,
  `400`, error de red con reintento, «Escanear otra» y apertura del aforo.
- **Dependencia**: T3.4.

### T3.8 Pruebas y compilación
- **Qué**: completar las pruebas unitarias y de interfaz y comprobar la pantalla
  con Prism.
- **Hecho**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug` y
  `.\gradlew.bat connectedAndroidTest` pasan con el AVD.
- **Límite**: si la ruta no está en el backend de `develop`, se usa Prism.

---

## T4 · Integración

### T4.1 Integrar escaneo y resultado en la navegación
- **Qué**: sustituir los `PlaceholderDestination` de `AppRoute.WORKER_SCAN` y
  `AppRoute.VALIDATION_RESULT` en `ui/navigation/AppNavigation.kt` por las
  pantallas reales, compartiendo el `WorkerScanViewModel` del destino de
  escaneo, y conectar el botón de aforo con `AppRoute.occupancy(showtimeId)`.
- **Hecho**: el trabajador entra directamente al escaneo tras iniciar sesión;
  el resultado se abre y «Escanear otra» vuelve al escaneo; el aforo navega con
  el `showtimeId`; el cliente sigue bloqueado y el resto de destinos y el
  control por rol no cambian.
- **Pruebas**: apertura del escaneo como trabajador, bloqueo al cliente,
  navegación al resultado, vuelta a escanear y navegación al aforo.
- **Límite**: solo esas sustituciones, autorizadas en el Gate 2.

### T4.2 Verificación con Prism y casos de prueba
- **Qué**: comprobar CP-08 con Prism en el AVD mostrando un QR en pantalla, y
  revisar los escenarios de rechazo, permiso, error de red y accesibilidad.
  CP-09 se comprobará manualmente cuando la ruta esté en el backend real
  (mientras tanto lo cubre el test unitario del `409`).
- **Hecho**: los casos se cumplen y los resultados quedan anotados en
  `MEMORY.Alejandro.local.md` para actualizar la tabla de la memoria cuando se
  apruebe.
- **Pruebas**: `connectedAndroidTest` con emulador y prueba manual de CP-08.
- **Límite**: la tabla CP de `docs/memoria/memoria.tex` no se modifica sin
  aprobación.
