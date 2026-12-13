# Plan técnico app/Alejandro/009: Diseño visual según los prototipos

> **Estado**: Gate 2 aprobado (2026-12-13)
> **Spec**: [`spec.md`](spec.md) (Gate 1 aprobado el 2026-12-13)
> **Arquitectura**: MVVM (ADR-008) y DI manual con `AppContainer` (ADR-025). Solo se toca la capa de presentación (tema y componentes de Compose); ni datos, ni contrato (`openapi.yaml` 1.4.0), ni dependencias nuevas.

## 1. Contrato

Ninguno: no se modifica `docs/spec/openapi.yaml` ni ningún DTO.

## 2. Sistema de diseño (`ui/theme/`)

- **`Color.kt`** (roles de la paleta extraída de los prototipos):
  - Oscuro: `background = #10141A`, `surface = #1C2026`, `surfaceContainer = #262A31`, `outline = #354552`, `surfaceVariant = #222F3A`.
  - `primary = #8ED5FF` con `onPrimary = #10141A` (texto oscuro sobre el azul claro: contraste alto).
  - Texto: `onBackground/onSurface = #FFFFFF`, `onSurfaceVariant = #BDC8D1`.
  - Estados: `error = #FFB4AB` sobre `errorContainer = #3B1D1D`; éxito en `#1D2C2A` con texto `#9CD8A8` (pantalla de trabajador).
  - Claro equivalente: `background = #F7F9FC`, `surface = #FFFFFF`, `surfaceContainer = #EDF1F6`, `primary = #0B5D7A` (el mismo tono azul oscurecido para que el contraste sobre blanco sea suficiente), texto `#10141A`.
- **`Theme.kt`**:
  - `darkColorScheme` y `lightColorScheme` con los roles anteriores.
  - Se elimina el color dinámico (Material You): la app siempre usa su paleta.
  - `CarteleraCineTheme(darkTheme = isSystemInDarkTheme())` (decisión 1 del Gate 2).
- **`Type.kt`**: escala tipográfica del sistema con pesos y tamaños ajustados a los prototipos: títulos de pantalla en negrita y gran tamaño, títulos de tarjeta medios, cuerpo 14–16, etiquetas 12 en mayúsculas con espaciado. Sin fuente propia (decisión 3 del Gate 1).
- **`Shape.kt`** (nuevo): esquinas redondeadas (6, 10, 16, 20 y 28 dp) para campos, tarjetas, botones y diálogos.

## 3. Componentes comunes (`ui/components/`)

Se crean una sola vez y se usan en todas las pantallas:

- `AppTopBar(title, onBack, actions)`: barra superior oscura con título en negrita y vuelta atrás.
- `PrimaryButton` y `OutlinedActionButton`: botón relleno con el acento y borde de 48 dp.
- `AppTextField`: campo con el estilo del prototipo (fondo `surfaceVariant`, esquinas redondeadas, iconos).
- `MessageState(icon, title, body, action)`: carga, vacío y error con el mismo estilo (sustituye a `MessageBlock`, `OccupancyMessage`, `MessageState` y similares).
- `LoadingState(label)`: indicador de carga del sistema.
- `InfoCard`: tarjeta de superficie elevada.
- `AppDialog`: diálogo con las superficies del sistema (menú de cuenta).

Cada componente se acompaña de una prueba de interfaz mínima (se muestra y responde a su acción).

## 4. Aplicación por bloques

Cada bloque cambia solo la presentación; los textos de negocio, los flujos y los ViewModel no cambian. Al final de cada bloque: `test`, `assembleDebug` y capturas del AVD.

- **B1 · Sistema y componentes**: tema, tipos, formas y componentes comunes. No se cambia todavía ninguna pantalla salvo lo que herede el tema.
- **B2 · Acceso**: inicio de sesión, registro, recuperación de contraseña, nueva contraseña y diálogo de cuenta.
- **B3 · Catálogo y detalle**: cartelera (con y sin sesión), selector de cine, filtros, búsqueda y detalle de película con sus sesiones.
- **B4 · Compra**: selección de asientos y pago simulado.
- **B5 · Entradas**: lista de entradas e historial, detalle con QR, compartir y aviso previo.
- **B6 · Trabajador**: escaneo, resultado de validación, consulta de aforo y aforo.
- **B7 · Resto**: pantallas sin prototipo (perfil, etc.) con el sistema aplicado.

## 5. Verificación

- `test`, `assembleDebug` y `connectedAndroidTest` en verde tras cada bloque: el cambio es visual y no debe romper ninguna prueba de comportamiento.
- Capturas del AVD `Pixel_10` de las pantallas de cada bloque para que el usuario las compare con los prototipos (el agente no puede comparar imágenes en esta sesión).
- Contraste de los textos principales calculado sobre su fondo.
- Revisión con la fuente del sistema al máximo y TalkBack en las pantallas principales.

## 6. Decisiones que necesitan aprobación (Gate 2)

1. **Tema**: ¿seguir el ajuste del sistema (oscuro en modo oscuro, claro en modo claro) o forzar siempre el oscuro de los prototipos?
   - **Opción A (recomendada)**: seguir el ajuste del sistema, con la paleta oscura como identidad principal y la clara equivalente.
   - **Opción B**: forzar siempre el tema oscuro, para que la app se vea en todo momento como los prototipos.
2. **Pantallas de trabajador**: ¿se rediseñan también?
   - **Opción A (recomendada)**: sí, tienen prototipo (10 y 11) y la app debe ser una sola.
   - **Opción B**: se dejan como están para no tocar el flujo de validación.
3. **Componentes comunes**: ¿se extraen y se sustituyen los bloques duplicados?
   - **Opción A (recomendada)**: sí, un `MessageState` y unos botones/campos únicos. Más limpio y consistente, aunque toca muchas pantallas.
   - **Opción B**: solo cambiar colores y tipografía del tema sin tocar la estructura de cada pantalla. Menos riesgo, pero cada pantalla seguirá con su propio estilo en los detalles.
4. **Estados vacíos, de carga y de error**: ¿se rediseñan dentro del sistema?
   - **Opción A (recomendada)**: sí, con el mismo componente en toda la app (RNF-07 y RNF-09).
   - **Opción B**: solo las pantallas con contenido.
