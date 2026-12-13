# Plan técnico app/Alejandro/007: Aviso previo a la sesión

> **Estado**: Borrador (Gate 2 pendiente)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-13)
> **Issue**: #21
> **Arquitectura**: MVVM con `StateFlow`, DI manual con `AppContainer` (ADR-008 y ADR-025) y el almacenamiento local ya existente (fichero JSON interno de entradas). Sin cambios en `docs/spec/openapi.yaml` (sigue en la versión 1.4.0) y sin librerías nuevas de notificaciones: se usan las APIs del sistema.

## 1. Contrato

No se añade ni modifica ninguna ruta ni DTO. `Ticket` ya trae lo necesario:

- `id`, `movieTitle`, `startsAt` (ISO-8601 UTC), `status` (`VALID`/`USED`), `cinemaName` y `hallName`.
- La preferencia del interruptor es local del dispositivo. No se envía al servidor.

## 2. Almacenamiento de la preferencia

- Se extiende `CachedTickets` (`data/tickets/TicketCache.kt`) con un campo nuevo con valor por defecto, para que los ficheros antiguos sigan leyéndose:

```kotlin
@Serializable
data class CachedTickets(
    val upcoming: List<Ticket> = emptyList(),
    val seen: List<Ticket> = emptyList(),
    /** Aviso previo por entrada; si falta, está activado por defecto (RF-12). */
    val reminders: Map<String, Boolean> = emptyMap(),
)
```

- `TicketRepository` sigue siendo el único escritor de ese fichero y añade:
  - `suspend fun isReminderEnabled(ticketId: String): Boolean` (lee `reminders[id] ?: true`).
  - `suspend fun setReminder(ticketId: String, enabled: Boolean)` (copia el mapa y guarda).
- Al guardar `upcoming` o `seen` se conserva el mapa `reminders` sin cambios.

## 3. Programación y cancelación de avisos

- **`data/reminders/ReminderScheduler.kt`**: interfaz pequeña que aísla el sistema para poder probarla con un doble:

```kotlin
interface ReminderScheduler {
    fun schedule(ticketId: String, sessionKey: String, movieTitle: String, at: Instant)
    fun cancel(sessionKey: String)
    fun cancelAll()
}
```

- **`data/reminders/AlarmReminderScheduler.kt`** (implementación Android):
  - `AlarmManager.setAndAllowWhileIdle(RTC_WAKEUP, at, pendingIntent)` (decisión 2A del Gate 2).
  - Un `PendingIntent.getBroadcast` por sesión, con código de petición estable a partir de `sessionKey` y el `ticketId` como extra.
  - `cancel`/`cancelAll` anulan los `PendingIntent` correspondientes.
- **`data/reminders/ReminderPlanner.kt`** (lógica pura, sin Android):

```kotlin
class ReminderPlanner(
    private val scheduler: ReminderScheduler,
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    /** Deja programados solo los avisos que tocan según las entradas actuales. */
    suspend fun sync(tickets: List<Ticket>, isEnabled: suspend (String) -> Boolean) {
        val now = clock.instant()
        scheduler.cancelAll()
        tickets
            .filter { it.status == TicketStatus.VALID }
            .mapNotNull { ticket ->
                val start = runCatching { Instant.parse(ticket.startsAt) }.getOrNull() ?: return@mapNotNull null
                val at = start.minus(Duration.ofHours(1))
                if (!at.isAfter(now)) return@mapNotNull null
                SessionGroup(ticket, at)
            }
            .groupBy { SessionKey(it.ticket.cinemaName, it.ticket.hallName, it.ticket.startsAt, it.ticket.movieTitle) }
            .forEach { (key, group) ->
                val withReminder = group.firstOrNull { isEnabled(it.ticket.id) } ?: return@forEach
                scheduler.schedule(
                    ticketId = withReminder.ticket.id,
                    sessionKey = key.value,
                    movieTitle = key.movieTitle,
                    at = withReminder.at,
                )
            }
    }
}
```

  - Una entrada usada, una sesión ya empezada o un aviso a menos de una hora no se programan (escenarios 2 y 6).
  - Varias entradas de la misma sesión comparten un único aviso mientras al menos una lo tenga activo (decisión 1 del Gate 1).
  - `sync` cancela y reprograma todo, así también desaparecen avisos de entradas que ya no existen.

- **`notifications/SessionReminderReceiver.kt`**: recibe el aviso, comprueba que las notificaciones estén permitidas y publica la notificación con `NotificationManagerCompat`. Si el permiso está revocado, no publica nada (la app ya informa en el detalle).
- **`notifications/SessionReminderNotifications.kt`**: canal «Recordatorios de sesión» creado en `CarteleraApplication.onCreate()`, icono pequeño propio (`ic_stat_session.xml`) y construcción del título y el texto (función pura, fácil de probar): título «Tu sesión empieza en una hora» y texto «Tienes una entrada para <película>».
- **Manifest**: `POST_NOTIFICATIONS` y el receptor interno (no exportado).

## 4. Cuándo se sincroniza

- Tras cargar las entradas (`TicketRepository.loadUpcoming`, también después de comprar porque la lista se recarga) se llama a `ReminderPlanner.sync` con las entradas recibidas.
- Al cambiar el interruptor en el detalle: `setReminder` y `sync` (o cancelación directa de esa sesión).
- Al abrir el detalle de una entrada se lee el estado del interruptor y del permiso.
- Al cerrar sesión se cancela todo (decisión 4 del Gate 2).
- Tras reiniciar el móvil no se reprograma hasta que el cliente vuelve a entrar y se cargan las entradas: con la sesión en memoria (provisional) eso pasa al volver a iniciar sesión, que es el escenario 8 de la spec.

## 5. Detalle de la entrada (interruptor)

- `TicketDetailUiState` gana `reminderEnabled`, `canRemind` (sesión futura y entrada válida), `notificationsAllowed` y `isReminderSaving`.
- `TicketDetailViewModel`:
  - Al cargar la entrada, lee `isReminderEnabled`, calcula `canRemind` y comprueba `areNotificationsEnabled()`.
  - `onReminderChange(enabled)`: guarda la preferencia, reprograma o cancela y actualiza el estado.
- `TicketDetailScreen`:
  - Fila con «Avisarme antes de la sesión» y un `Switch` de 48 dp, deshabilitado si `!canRemind` con texto que lo explica (decisión 3 del Gate 1).
  - Si `!notificationsAllowed`, un aviso de que no se recibirán avisos y un botón para abrir los ajustes de la app.
  - Al abrir la pantalla, si el permiso no está concedido, se lanza la petición `POST_NOTIFICATIONS` (solo en Android 13 o superior) con explicación previa (decisión 4 del Gate 1).

## 6. Abrir el aviso

- La notificación lleva un `Intent` a `MainActivity` con el `ticketId` como extra.
- `MainActivity` lo lee (también en `onNewIntent`) y lo pasa a `AppNavigation`, que abre el detalle de la entrada si hay sesión de cliente; si no, se ignora y se queda el flujo de acceso habitual (escenario 10).

## 7. Estados y errores

| Situación | Detalle de entrada |
| :--- | :--- |
| Permiso concedido | Interruptor activo según la preferencia. |
| Permiso denegado | Aviso «No recibirás avisos» y botón a los ajustes; el interruptor no programa nada. |
| Entrada usada o sesión empezada | Interruptor deshabilitado con explicación. |
| Margen menor de una hora | El interruptor sigue visible, pero no se programa aviso (sin error). |
| Entrada sin conexión (desde caché) | Se puede consultar el interruptor y cambiarlo; la programación no depende de la red. |
| Fallo al programar o cancelar | La app no se bloquea; se mantiene el estado anterior y se puede reintentar al cambiar otra vez. |

Accesibilidad (RNF-09): el `Switch` tiene etiqueta y estado anunciados, 48 dp, y el aviso de permiso se anuncia.

## 8. Verificación

- **Unitarias**:
  - `CachedTickets`: los ficheros antiguos sin `reminders` siguen cargando y el mapa se conserva al guardar listas.
  - `TicketRepository`: valor por defecto activo, lectura y guardado del interruptor.
  - `ReminderPlanner` con un `ReminderScheduler` falso y reloj fijo: margen mayor y menor de una hora, entrada usada, sesión empezada, agrupación de varias entradas de la misma sesión, todas desactivadas, una activa de dos, y cancelación de las que ya no existen.
  - Texto de la notificación con el título de la película.
  - `TicketDetailViewModel`: interruptor activado por defecto, deshabilitado si la sesión ya empezó o la entrada está usada, y cambio que guarda y reprograma.
- **Interfaz** (`androidTest`): interruptor visible y deshabilitado en una entrada usada, aviso de permiso denegado y apertura del detalle desde el intent de la notificación.
- **Manual**: con una sesión de cliente y un aviso programado a un minuto vista (reloj del emulador o margen corto) se comprueba la notificación con la app cerrada; y CP-10, CP-11 y CP-13 cuando haya backend real.
- **Comandos**: `.\gradlew.bat test`, `assembleDebug`, `assembleDebugAndroidTest` y `connectedAndroidTest` con el AVD `Pixel_10`.

## 9. Decisiones que necesitan aprobación (Gate 2)

1. **Mecanismo del aviso**:
   - **Opción A (recomendada)**: `AlarmManager` + `BroadcastReceiver` + `NotificationManagerCompat`, todo del sistema. Sin dependencias nuevas; el aviso puede llegar unos minutos tarde si el móvil está en reposo profundo, aceptable para un recordatorio.
   - **Opción B**: `WorkManager` (`androidx.work`). Nueva dependencia; también puede retrasarse y no garantiza la hora exacta.
2. **Exactitud del aviso**:
   - **Opción A (recomendada)**: `setAndAllowWhileIdle`, sin permisos especiales.
   - **Opción B**: `setExactAndAllowWhileIdle`, más puntual, pero desde Android 12 depende del permiso `SCHEDULE_EXACT_ALARM`, que el usuario puede denegar.
3. **Dónde se guarda el interruptor**:
   - **Opción A (recomendada)**: extender el JSON de entradas existente (`CachedTickets.reminders`), con `TicketRepository` como único escritor. Un solo almacén y sin dependencias.
   - **Opción B**: un `SharedPreferences` propio. Aísla la preferencia, pero añade otro almacén y otro fichero que limpiar.
   - **Opción C**: DataStore (dependencia nueva).
4. **Cancelación al caducar la sesión**:
   - **Opción A**: cancelar solo en el cierre de sesión explícito (`AuthRepository.logout`). Mínimo cambio, pero un `401` que borre la sesión deja avisos programados.
   - **Opción B (recomendada)**: cancelar en cualquier cierre de sesión, con un aviso opcional que `InMemorySessionStore` ejecuta al vaciarse. Cubre también la caducidad del token.
5. **Identidad de la sesión para agrupar** (no hay `showtimeId` en `Ticket`):
   - **Opción A (recomendada)**: cine + sala + hora de inicio + película.
   - **Opción B**: hora de inicio + película. Más simple, pero uniría sesiones distintas de distintas salas a la misma hora.
