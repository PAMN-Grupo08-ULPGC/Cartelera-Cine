# Plan técnico app/Alejandro/008: Compartir entrada

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-13)
> **Issue**: #52
> **Arquitectura**: MVVM con `StateFlow`, DI manual con `AppContainer` (ADR-008 y ADR-025). Sin cambios en `docs/spec/openapi.yaml` (1.4.0) y sin librerías nuevas: se usan Compose, `FileProvider` y el selector del sistema.

## 1. Contrato

No se añade ni modifica ninguna ruta ni DTO. Se usan los campos de `Ticket` que ya devuelven `GET /me/tickets` y `GET /me/purchases`:

- `id`, `movieTitle`, `cinemaName`, `hallName`, `startsAt`, `seat` (`row`, `number`), `qrCode` y `status`.

La imagen se genera en el dispositivo; el servidor no participa.

## 2. Generación de la imagen

- **`ui/tickets/TicketShareCard.kt`**: composable de solo lectura con los datos de la entrada y el QR (reutiliza `QrCodeView` y `formatSession` de la spec 004):
  - Título de la película, cine y sala, fecha y hora, fila y asiento, y el QR.
  - Fondo claro y tamaño fijo, con tipografía propia (no la del sistema), para que la imagen sea legible y estable aunque el móvil esté en tema oscuro o con la fuente al máximo.
- **`ui/tickets/TicketShareImage.kt`**: captura de la tarjeta con `rememberGraphicsLayer()`:
  - La tarjeta se compone solo mientras se comparte, invisible (`alpha(0f)`), para no alterar la pantalla.
  - `graphicsLayer.toImageBitmap()` da el mapa de bits y se guarda como PNG en `cacheDir/shared_tickets/ticket-<id>.png` con `bitmap.compress`.

## 3. Compartir

- **`ui/tickets/TicketSharing.kt`**:
  - `fun shareTicketIntent(context: Context, file: File): Intent` crea el `Intent.ACTION_SEND` con tipo `image/png`, `EXTRA_STREAM` con la URI de `FileProvider`, `FLAG_GRANT_READ_URI_PERMISSION` y `Intent.createChooser`.
  - `fun deleteSharedTicket(file: File)` borra el fichero.
- **Manifest**:
  - `<provider android:name="androidx.core.content.FileProvider" android:authorities="${applicationId}.fileprovider" android:exported="false" android:grantUriPermissions="true">` con meta-data `android.support.FILE_PROVIDER_PATHS`.
  - `res/xml/file_paths.xml` con `<cache-path name="shared_tickets" path="shared_tickets/" />`.
- El fichero se borra al salir de la pantalla del detalle (en `onDispose`), después de que la app destino haya podido leerlo.

## 4. Pantalla y estado

- `TicketDetailUiState` gana `isSharing: Boolean` y `shareError: Boolean`.
- `TicketDetailViewModel`:
  - `canShare` = entrada cargada, `status == VALID` y sesión de cliente (la propia pantalla ya exige sesión).
  - `onSharePrepared(bitmap: ImageBitmap)`: guarda la imagen, abre el selector y limpia el estado.
  - `onShareError()`: deja `shareError = true` para mostrar el aviso con reintentar.
  - `onShareDismissed()`: limpia el error.
  - La lógica de fichero (escribir, abrir, borrar) se hace en la pantalla con el contexto y se delega el resultado al ViewModel; así el ViewModel no conoce Android.
- `TicketDetailScreen`:
  - Botón «Compartir» de 48 dp, con icono y descripción, junto al QR.
  - Deshabilitado si la entrada está usada, con el texto que lo explica.
  - Indicador mientras se prepara la imagen.
  - Aviso de error con reintentar.
  - `DisposableEffect` para borrar el fichero al salir.

## 5. Estados y errores

| Situación | Detalle de entrada |
| :--- | :--- |
| Entrada válida | Botón «Compartir» activo. |
| Entrada usada | Botón deshabilitado y explicación. |
| Preparando la imagen | Botón con indicador y sin doble pulsación. |
| Sin aplicación para recibir la imagen | El selector del sistema lo indica; la app no se bloquea. |
| Error al generar o abrir | Aviso con reintentar. |
| Sin conexión (caché) | Compartir funciona igual. |

Accesibilidad (RNF-09): descripción del botón, 48 dp, cambio de estado anunciado y texto legible con la fuente máxima.

## 6. Verificación

- **Unitarias**:
  - `TicketDetailViewModel`: `canShare` con entrada válida y usada, y el ciclo de `isSharing`/`shareError`.
  - Borrado del fichero compartido con un fichero temporal de la JVM.
- **Interfaz** (`androidTest`):
  - `TicketShareCard` muestra película, sala, fecha, hora, asiento y el QR.
  - El botón aparece con una entrada válida y está deshabilitado en una usada.
  - El aviso de error con reintentar llama a la acción.
  - La captura genera un PNG no vacío en el directorio de caché.
- **Manual**: enviar la imagen por WhatsApp o por una app de prueba en el AVD y comprobar que se ve el QR; validarlo con la spec 005 y comprobar que el segundo intento se rechaza (CP-09).
- **Comandos**: `.\gradlew.bat test`, `assembleDebug`, `assembleDebugAndroidTest` y `connectedAndroidTest` con el AVD `Pixel_10`.

## 7. Decisiones que necesitan aprobación (Gate 2)

1. **Cómo se genera la imagen**:
   - **Opción A (recomendada)**: capturar una tarjeta Compose dedicada con `rememberGraphicsLayer()`. Reutiliza `QrCodeView` y el estilo de la app con poco código.
   - **Opción B**: dibujar el PNG a mano con `Canvas` y `Paint` sobre `encodeQr`. Es determinista y sin trucos de composición invisible, pero duplica el estilo y son unas 80 líneas más.
2. **Dónde se guarda el PNG**:
   - **Opción A (recomendada)**: `cacheDir/shared_tickets` con `FileProvider`. Es caché que el sistema puede limpiar.
   - **Opción B**: `filesDir`. Persiste hasta que se borre, aunque falle la app.
3. **Cuándo se borra**:
   - **Opción A (recomendada)**: al salir de la pantalla del detalle, para dar tiempo a la app destino a leerlo.
   - **Opción B**: justo después de abrir el selector. Más privado, pero la app destino podría no llegar a leerlo.
4. **Botón en entradas usadas**:
   - **Opción A (recomendada)**: deshabilitado con explicación.
   - **Opción B**: oculto.
