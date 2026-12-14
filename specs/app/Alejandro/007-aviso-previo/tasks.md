# Tareas app/Alejandro/007: Aviso previo a la sesión

> **Estado**: Gate 3 aprobado (2026-12-13)
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2)
> **Issue**: #21 · **Capa**: app · **Persona**: Alejandro
> **Rama**: `feature/21-aviso-previo`, desde `develop` (`3364f8a`).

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

### T3.1 Preferencia del interruptor por entrada
- **Qué**: añadir `reminders: Map<String, Boolean> = emptyMap()` a
  `CachedTickets` y a `TicketRepository` los métodos `isReminderEnabled(id)`
  (activo por defecto) y `setReminder(id, enabled)`, conservando el mapa al
  guardar listas.
- **Hecho**: un fichero antiguo sin `reminders` sigue cargando; el valor por
  defecto es activo; activar y desactivar se recuerda; guardar `upcoming` no
  pierde el mapa.
- **Pruebas**: serialización con y sin el campo, lectura y escritura con
  `InMemoryTicketCache` o el fichero temporal existente.
- **Dependencia**: ninguna.
- **Límite**: sin tocar la pantalla ni el programador.

### T3.2 Programar y planificar los avisos
- **Qué**: `ReminderScheduler` (interfaz), `AlarmReminderScheduler`
  (`AlarmManager` con alarma exacta y reserva inexacta si no hay
  `SCHEDULE_EXACT_ALARM`) y `ReminderPlanner` (una hora antes, solo entradas
  válidas y futuras, una por sesión agrupada por cine + sala + hora + película,
  cancelando lo que ya no toca).
- **Hecho**: se programa a la hora exacta del inicio menos una hora; no se
  programa con menos de una hora, entrada usada o sesión empezada; con dos
  entradas de la misma sesión hay un solo aviso mientras alguna esté activa; al
  desactivar todas se cancela.
- **Pruebas**: `ReminderPlannerTest` con un programador falso y reloj fijo.
- **Dependencia**: T3.1.
- **Límite**: el programador de Android no se prueba en JVM; se cubre en T4.1.

### T3.3 Notificación y receptor
- **Qué**: canal de notificaciones, icono pequeño `ic_stat_session.xml`,
  texto de la notificación en una función pura, `SessionReminderReceiver` y en
  el manifest `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM` y el receptor interno.
- **Hecho**: el texto incluye el título de la película; sin permiso no se
  publica nada; con permiso se publica en el canal propio.
- **Pruebas**: unitaria del texto; la publicación en el dispositivo en T4.1.
- **Dependencia**: T3.2.
- **Límite**: sin pantallas nuevas.

### T3.4 Interruptor en el detalle de la entrada
- **Qué**: en `TicketDetailUiState` y `TicketDetailViewModel`, `reminderEnabled`,
  `canRemind`, `notificationsAllowed` e `isReminderSaving`, con
  `onReminderChange`. En la pantalla, «Avisarme antes de la sesión» con
  `Switch` de 48 dp, deshabilitado con explicación cuando no procede, aviso y
  botón a los ajustes si el permiso está denegado, y petición de
  `POST_NOTIFICATIONS` al abrir. Textos en `strings.xml`.
- **Hecho**: activado por defecto; deshabilitado en entradas usadas o de
  sesiones empezadas; el cambio guarda la preferencia y reprograma; sin permiso
  se informa y no se programa.
- **Pruebas**: `TicketDetailViewModelTest` y prueba de interfaz del detalle.
- **Dependencia**: T3.1, T3.2 y T3.3.
- **Límite**: solo el detalle de la entrada.

### T3.5 Sincronizar al cargar y cancelar al cerrar sesión
- **Qué**: llamar a `ReminderPlanner.sync` al cargar las entradas en
  `TicketRepository.loadUpcoming`, y cancelar todos los avisos al vaciarse la
  sesión (aviso opcional en `InMemorySessionStore` configurado en
  `AppContainer`).
- **Hecho**: al cargar entradas se reprograman los avisos; al cerrar sesión
  (o caducar con `401`) no queda ningún aviso programado.
- **Pruebas**: repositorio con planificador falso y almacén de sesión con el
  aviso de vaciado.
- **Dependencia**: T3.2.
- **Límite**: sin cambios en la navegación.

### T3.6 Abrir el detalle desde la notificación
- **Qué**: extra `ticketId` en el `Intent` de la notificación, lectura en
  `MainActivity` (también `onNewIntent`) y en `AppNavigation` para abrir
  `ticket/{ticketId}` si hay sesión de cliente.
- **Hecho**: con sesión se abre el detalle; sin sesión se ignora y se queda el
  flujo de acceso.
- **Pruebas**: prueba instrumentada de la intención con el detalle abierto.
- **Dependencia**: T3.3 y T3.4.
- **Límite**: solo `MainActivity`, `AppNavigation` y el receptor.

### T3.7 Suite completa y compilación
- **Qué**: completar las pruebas y comprobar todo.
- **Hecho**: `.\gradlew.bat test`, `assembleDebug`, `assembleDebugAndroidTest`
  y `connectedAndroidTest` pasan con el AVD `Pixel_10`.
- **Dependencia**: T3.1 a T3.6.

---

## T4 · Integración

### T4.1 Prueba real del aviso en el AVD
- **Qué**: con una sesión de cliente y una entrada de ejemplo, programar un aviso a pocos minutos vista (reloj del emulador adelantado o margen corto), cerrar la app y comprobar la notificación; repetir con el permiso concedido y denegado.
- **Hecho**: la notificación aparece con la app cerrada y el título de la película; sin permiso no aparece y el detalle lo explica; tocar la notificación abre el detalle.
- **Dependencia**: T3.1 a T3.6.

### T4.2 Verificación manual y casos de prueba
- **Qué**: recorrer el interruptor en el detalle, revisar la accesibilidad (TalkBack y fuente máxima) y anotar CP-10, CP-11 y CP-13, que necesitan backend real para comprobarse completos. Resultados en `MEMORY.Alejandro.local.md`.
- **Hecho**: los recorridos posibles quedan hechos y anotados, y los CP pendientes del backend quedan marcados.
- **Dependencia**: T4.1.
- **Límite**: no se modifica `docs/memoria/memoria.tex` sin aprobación.
