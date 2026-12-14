# Plan técnico app/Alejandro/005: Validación de entradas por QR

> **Estado**: Gate 2 aprobado (2026-12-10)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-10)
> **Issue**: #20
> **Arquitectura**: MVVM con `StateFlow` y estado de pantalla, Retrofit, Navigation Compose y DI manual con `AppContainer` (ADR-008, ADR-020 y ADR-025). Una dependencia nueva aprobada: CameraX + ML Kit (§2). Un cambio de contrato propuesto, pendiente de aprobación de los dos miembros (§8).

## 1. Contrato

Se usa la ruta ya definida. El 2026-12-10 se aprobó (los dos miembros) añadir `showtimeId` a `TicketValidation` según §8; el contrato pasa a la versión 1.4.0.

- `POST /ticket-validations` con `TicketValidationRequest` (`qrCode`) →
  - `201` con `TicketValidation` (`ticketId`, `movieTitle`, `cinemaName`, `hallName`, `startsAt`, `seat`, `validatedAt`).
  - `400` (`/problems/validation-failed`), `401` (`/problems/unauthenticated`), `403` (`/problems/forbidden`).
  - `409` (`/problems/ticket-already-used` con `firstUsedAt`, o `/problems/ticket-outside-time-window` con `showtimeStartsAt`).
  - `422` (`/problems/ticket-invalid`).
- `SeatLabel` = `id`, `row`, `number` (se reutiliza el DTO de `BookingDtos.kt`).
- El `qrCode` lo firma el servidor; la app lo envía tal cual y no lo verifica (RNF-05).

**Hueco detectado y resuelto**: `TicketValidation` no incluía `showtimeId`, y la pantalla de aforo de la spec 006 se abre con `worker/occupancy/{showtimeId}`. Para cumplir la decisión 3 del Gate 1 (enlace al aforo desde el resultado) se aprobó añadirlo al contrato (§8, opción A): `showtimeId` pasa a ser obligatorio en `TicketValidation`.

## 2. Dependencias y cámara

- **Decisión A aprobada por Alejandro el 2026-12-10**: CameraX + ML Kit Barcode Scanning con el modelo empaquetado (funciona sin conexión y sin Google Play Services).
- Artefactos nuevos en `gradle/libs.versions.toml` y `app/build.gradle.kts`:
  - `androidx.camera:camera-core`, `camera-camera2`, `camera-lifecycle` y `camera-view` (vista previa y análisis de imagen).
  - `com.google.mlkit:barcode-scanning` (modelo empaquetado).
  - Las versiones exactas se fijan al implementar, comprobando compatibilidad con `compileSdk 37`, `minSdk 28` y Kotlin 2.2.10.
- `AndroidManifest.xml`: permiso `android.permission.CAMERA` y `uses-feature android.hardware.camera.any` con `required=false`, para que la app se instale aunque el dispositivo no tenga cámara y muestre un error explicativo.
- El permiso se pide con `rememberLauncherForActivityResult(RequestPermission)` (`activity-compose`, ya presente).
- **`QrScannerView`** (Compose): `AndroidView` con `PreviewView`, `ProcessCameraProvider`, cámara trasera y `ImageAnalysis` con `STRATEGY_KEEP_ONLY_LATEST`. Cada `ImageProxy` se cierra siempre y solo se procesa mientras la fase es de escaneo. Se enlaza al ciclo de vida del destino de escaneo y se desenlaza al salir (al navegar al resultado la cámara se libera).
- La lectura se hace a través de una interfaz propia `QrAnalyzer` (`analyze(imageProxy, onQrCode)`), con una implementación ML Kit y una falsa para los tests. Así la lógica de la pantalla se prueba sin cámara.

## 3. Capa de datos

- **DTO** en `data/remote/dto/TicketValidationDtos.kt` con `@Serializable` y los mismos nombres que el JSON:
  - `TicketValidationRequest(qrCode: String)`.
  - `TicketValidation(ticketId, showtimeId, movieTitle, cinemaName, hallName, startsAt, seat: SeatLabel, validatedAt)`.
- **`ProblemDetail`** (`data/remote/dto/ProblemDetail.kt`): se añaden dos campos opcionales que ya están en el contrato, `firstUsedAt: String? = null` y `showtimeStartsAt: String? = null`, para poder mostrar la hora del primer uso o la del inicio de la sesión.
- **`ApiError.Problem`** (`data/remote/ApiError.kt`): se amplía con `firstUsedAt` y `showtimeStartsAt` (valores por defecto nulos), de modo que el código existente sigue compilando. Se añaden a `ProblemTypes` los tipos `TICKET_ALREADY_USED`, `TICKET_OUTSIDE_TIME_WINDOW` y `TICKET_INVALID`.
- **`ApiService`**: `@POST("ticket-validations") suspend fun validateTicket(@Body request: TicketValidationRequest): TicketValidation`. El `AuthInterceptor` ya envía el token.
- **`TicketValidationRepository`** (`data/validation/`): depende solo de `ApiService`.
  - `suspend fun validate(qrCode: String): ValidationOutcome`.
  - `ValidationOutcome`:
    - `Valid(ticket: TicketValidation)`.
    - `Rejected(reason: RejectionReason)`, con `RejectionReason` = `AlreadyUsed(firstUsedAt: String?)`, `OutsideTimeWindow(showtimeStartsAt: String?)`, `InvalidQr` o `InvalidRequest`.
    - `Failed(error: ValidationError)`, con `ValidationError` = `NETWORK`, `UNAUTHORIZED`, `FORBIDDEN` o `UNEXPECTED`.
  - Mapeo: `IOException` → `NETWORK`; `401` → `UNAUTHORIZED`; `403` → `FORBIDDEN`; `400` → `InvalidRequest`; `422` → `InvalidQr`; `409` según el `type` del `ProblemDetail`; el resto → `UNEXPECTED`. Se propaga `CancellationException`.
  - Sin caché: la validación exige conexión y el servidor es la única fuente de verdad del estado de la entrada (RNF-06 no la incluye).

## 4. Lógica de presentación

- **`WorkerScanUiState`**:
  - `permission`: `GRANTED`, `DENIED_CAN_ASK` o `DENIED_PERMANENT`.
  - `phase`: `SCANNING`, `VALIDATING`, `VALID`, `REJECTED` o `ERROR`.
  - `ticket: TicketValidation?`, `rejection: RejectionUi?` (motivo y hora) y `error: ValidationError?`.
- **`WorkerScanViewModel`**:
  - `onPermissionResult(granted: Boolean)` y `onPermissionPermanentlyDenied()`.
  - `onQrDetected(raw: String)`: si la fase no es `SCANNING`, se ignora (evita envíos repetidos mientras se valida o se muestra un resultado); si no, pasa a `VALIDATING`, llama al repositorio y publica `VALID`, `REJECTED` o `ERROR`.
  - `retry()`: vuelve a intentar la última validación fallida.
  - `scanAnother()`: limpia el resultado y vuelve a `SCANNING`.
  - `401` y `403` publican un evento de navegación que la pantalla consume una sola vez (como en las specs 003 y 004).
  - El estado vive en el ViewModel, así que la rotación conserva el resultado sin repetir la petición.
  - `Factory` con `viewModelFactory` y `application.container`.
- **`ValidationFormatting.kt`** (funciones puras y testeables): fecha y hora del resultado, hora del primer uso y hora de inicio de la sesión con `ZoneId.systemDefault()`; etiqueta de asiento «Fila F · Asiento 7».

## 5. Pantalla y navegación

- Nuevo paquete `ui/worker/scan/`: `WorkerScanScreen.kt`, `WorkerScanViewModel.kt`, `WorkerScanUiState.kt`, `QrScannerView.kt`, `ValidationResultScreen.kt` y `ValidationFormatting.kt`.
- **`WORKER_SCAN`** (escaneo): vista de la cámara con marco e instrucción, o el estado de permiso (explicación y botón de reintentar o de abrir ajustes si es permanente). Si no hay cámara en el dispositivo, error explicativo.
- **`VALIDATION_RESULT`** (resultado a pantalla completa):
  - Válido: fondo/indicador verde con icono y texto, película, cine, sala, fila y asiento, hora de validación, botón de aforo y «Escanear otra».
  - Rechazado: fondo/indicador rojo con icono y texto, motivo y hora cuando exista, y «Escanear otra».
  - Error: mensaje de red o de servidor con «Reintentar» y «Escanear otra».
- Ambas rutas comparten el mismo `WorkerScanViewModel`, obtenido con `viewModel(viewModelStoreOwner = navController.getBackStackEntry(AppRoute.WORKER_SCAN))`. Así el resultado no viaja por argumentos ni por un almacén intermedio: es el mismo estado de la misma validación. «Escanear otra» hace `popBackStack` al escaneo y limpia el resultado.
- No se cambia `AppRoute` ni `NavigationAccess`: las rutas de trabajador ya están restringidas al rol `WORKER` y el escaneo ya es su destino inicial (spec 001). Se sustituyen los `PlaceholderDestination` de `WORKER_SCAN` y `VALIDATION_RESULT` en `AppNavigation.kt`.
- El enlace al aforo navega con `AppRoute.occupancy(showtimeId)`; la pantalla de aforo se implementa en la spec 006 y hoy sigue siendo un placeholder.

## 6. Estados, errores y accesibilidad

| Respuesta | Lo que ve el trabajador |
| :--- | :--- |
| `201` | Resultado verde con los datos de la entrada. |
| `400` | Rojo: no se pudo validar la entrada (mensaje genérico, sin detalles internos). |
| `401` | Se navega al inicio de sesión. |
| `403` | Se navega al inicio del rol. |
| `409 ticket-already-used` | Rojo: «Entrada ya usada» y la hora de su primer uso. |
| `409 ticket-outside-time-window` | Rojo: «Fuera de horario» y la hora de inicio de la sesión. |
| `422 ticket-invalid` | Rojo: «QR no válido». |
| Red / `5xx` | Error con «Reintentar»; nunca se cierra la app. |

- Nunca se deja la pantalla en blanco (RNF-07) y la petición no bloquea el hilo principal (RNF-02).
- Accesibilidad (RNF-09): la vista de la cámara y el resultado tienen descripción de contenido; el resultado se distingue por texto e icono, no solo por color, y se anuncia al lector de pantalla; áreas táctiles de 48 dp; contraste suficiente; texto legible con la fuente del sistema al máximo.

## 7. Verificación

- **Unitarias**:
  - DTOs: decodificación de `TicketValidation` y de `ProblemDetail` con `firstUsedAt` y `showtimeStartsAt`.
  - Repositorio: `201`, `400`, `401`, `403`, `409` de cada tipo, `422`, red y `5xx` con un `ApiService` falso.
  - ViewModel: transiciones de fase, ignorar lecturas mientras se valida o hay resultado, `retry`, `scanAnother`, eventos de `401/403` consumidos una vez y conservación del resultado.
  - Formateo de fechas, horas y asiento.
- **Interfaz** (`androidTest`): permiso denegado con explicación y ajustes, resultado válido, resultado ya usado, error de red con reintento y «Escanear otra», con un `QrAnalyzer` falso y un `ApiService` falso.
- **Cámara**: prueba manual en el AVD `Pixel_10` con la vista previa y un QR en pantalla; la lectura real del QR con ML Kit no se simula en los tests.
- **Casos de prueba de la memoria**: CP-08 (entrada válida) con Prism, ya que la ruta no está implementada en el backend de `develop`. CP-09 (entrada ya usada) queda cubierto por el test unitario del `409` y se comprobará manualmente cuando el backend real esté disponible.
- **Comandos**: `.\gradlew.bat test`, `.\gradlew.bat assembleDebug` y `.\gradlew.bat connectedAndroidTest` con el AVD, usando el script de `%TEMP%` para evitar los bloqueos de OneDrive.

## 8. Decisiones que necesitan aprobación (Gate 2)

1. **Librería de cámara y QR**: CameraX + ML Kit Barcode Scanning (modelo empaquetado). **Aprobada por Alejandro el 2026-12-10** (opción A). Motivo: lectura robusta en la puerta de un cine y menos código propio; el modelo empaquetado funciona sin conexión ni Play Services.

2. **Cambio del contrato `docs/spec/openapi.yaml`** (requiere la aprobación de los dos miembros): añadir `showtimeId` a `TicketValidation` para poder abrir el aforo de la sesión validada desde el resultado.
   - **Opción A (recomendada)**: añadirlo al esquema y a su lista de obligatorios. Es un campo aditivo, la ruta aún no tiene backend implementado y lo necesita el enlace al aforo aprobado en el Gate 1. **Aprobada por los dos miembros el 2026-12-10; aplicada al contrato (versión 1.4.0).**
   - **Opción B**: no tocar el contrato y quitar de esta spec el enlace al aforo desde el resultado (se retomaría en la spec 006 con otra navegación).

   ```diff
   TicketValidation:
   -  required: [ticketId, movieTitle, cinemaName, hallName, startsAt, seat, validatedAt]
   +  required: [ticketId, showtimeId, movieTitle, cinemaName, hallName, startsAt, seat, validatedAt]
      properties:
        ticketId: { type: string, format: uuid }
   +    showtimeId: { type: string, format: uuid }
        movieTitle: { type: string, example: Dune }
   ```
