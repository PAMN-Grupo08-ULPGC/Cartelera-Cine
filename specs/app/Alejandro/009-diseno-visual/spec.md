# Spec app/Alejandro/009: Diseño visual según los prototipos

> **Estado**: Gate 1 aprobado (2026-12-13)
> **Fecha**: 2026-12-13
> **Trazabilidad**: RNF-09 (usabilidad y accesibilidad); prototipos de Figma de `docs/memoria/figuras/mockups/`
> **Capa**: app · **Persona**: Alejandro
> **Specs relacionadas**: las specs `app/Alejandro/001` a `008` y las de `app/Joel/`. Esta spec no reabre su funcionalidad: se acordó hacer el pulido visual al terminar el frontend y no cambiar lo ya validado.
> **Issue de GitHub**: ninguna (acordado el 2026-12-13)

## 1. Resumen y contexto

- **Objetivo**: que la app se vea como los prototipos de Figma y deje de ser pantallas planas del estilo por defecto de Material: una identidad propia (tema oscuro, acento azul claro, tarjetas, tipografía y componentes consistentes), aplicada a todas las pantallas, sin cambiar lo que hacen.
- **Actores**: todos los que usan la app (ACT-01 invitado, ACT-02 cliente, ACT-03 trabajador).
- **Fuente de verdad visual**: los 12 prototipos de `docs/memoria/figuras/mockups/` (cartelera sin registrar y registrado, inicio de sesión, registro, mis entradas, escoger asiento, pago simulado, detalle de película, detalle de entrada, detalle de entrada de trabajador, pantalla de cámara y menú de cuenta).
- **Identidad extraída de los prototipos** (muestreo de píxeles de los PNG, para fijar la dirección; el plan definirá el papel de cada color):
  - Fondo: `#10141A`. Superficies: `#1C2026` y `#262A31`.
  - Acento: `#8ED5FF` (azul claro). Bordes y campos: `#222F3A`, `#20313E`, `#354552`, `#414850`.
  - Texto: blanco y grises claros (`#DFE2EB`, `#BDC8D1`).
  - Detalle verde oscuro en la pantalla de trabajador (`#1D2C2A`).
  - Aspecto general: tema oscuro, esquinas redondeadas, tarjetas y jerarquía marcada por tamaño y color.
- **Alcance incluido**:
  - Tema visual global: colores, tipografía, formas, elevación y espaciados.
  - Componentes comunes con aspecto propio: botones, campos de texto, chips, tarjetas, barras superiores, diálogos, indicadores de carga y mensajes de error.
  - Todas las pantallas de la app: catálogo, detalle de película, asientos, pago, entradas, detalle de entrada, QR, escaneo, resultado de validación, aforo, consulta de aforo, inicio de sesión, registro, recuperación de contraseña y cuenta.
  - Los estados de carga, vacío y error con el mismo estilo.
  - Accesibilidad: contraste suficiente sobre fondo oscuro, 48 dp, descripciones y fuente máxima.
- **Fuera de alcance**:
  - Cualquier cambio funcional, de navegación o de contrato: los flujos y los textos de negocio se mantienen.
  - El panel de administración web (tiene su propio tema según ADR-026).
  - Animaciones y microinteracciones nuevas (salvo decisión en el Gate 1).
  - Un manual de marca o logotipo nuevo.

## 2. Requisitos de diseño

No se añade ningún RF a la memoria: es un pulido de presentación que afecta a RNF-09 (interfaz consistente y legible).

- **Sistema de diseño común**: una sola paleta, escala tipográfica, formas y espaciados para toda la app; ninguna pantalla con colores o estilos propios fuera de ese sistema.
- **Fidelidad a los prototipos**: cada pantalla con prototipo debe reconocerse como la del prototipo en colores, jerarquía y composición, sin copiar textos que no existan en la app.
- **Tema**: oscuro por defecto, como los prototipos, con una paleta clara equivalente que respeta el ajuste del sistema.
- **Imágenes**: los pósteres y las imágenes ocupan el lugar que marca el prototipo, con un sustituto elegante cuando no cargan.
- **QR**: siempre sobre fondo blanco y con contraste suficiente para poder escanearlo.
- **Estados**: carga, vacío y error comparten el estilo del sistema y nunca dejan pantallas en blanco (RNF-07).
- **Accesibilidad (RNF-09)**: contraste mínimo 4,5:1 para el texto normal sobre su fondo, áreas táctiles de 48 dp, descripciones de contenido y nada de texto cortado con la fuente del sistema al máximo.

## 3. Criterios de aceptación (Gherkin)

### 3.1 Identidad visual

- **Escenario 1: identidad común**
  - **Dado** que abro cualquier pantalla de la app,
  - **Cuando** se dibuja,
  - **Entonces** usa el fondo oscuro, el acento azul claro y la tipografía del sistema de diseño, con la misma barra superior y el mismo estilo de botones y tarjetas.

- **Escenario 2: cartelera**
  - **Dado** que abro la cartelera sin sesión o con sesión,
  - **Cuando** llegan las películas,
  - **Entonces** cada película se ve como en el prototipo (póster, título, género y datos) en tarjetas del sistema, con el selector de cine y los filtros con su aspecto propio.

- **Escenario 3: inicio de sesión y registro**
  - **Dado** que estoy en el inicio de sesión o en el registro,
  - **Cuando** se muestra el formulario,
  - **Entonces** los campos, los iconos y el botón principal se ven como en el prototipo, y los errores de validación se leen con el estilo de error del sistema.

- **Escenario 4: mis entradas y detalle de la entrada**
  - **Dado** que abro mis entradas o una entrada,
  - **Cuando** se muestran,
  - **Entonces** las tarjetas y pestañas siguen el sistema, y el QR se ve sobre fondo blanco con el resto de datos jerarquizados como en el prototipo.

- **Escenario 5: asientos y pago**
  - **Dado** que elijo asientos o pago,
  - **Cuando** avanzo por el flujo,
  - **Entonces** el mapa de la sala (con sus leyendas y asientos elegidos), el resumen y la tarjeta de prueba se ven como en los prototipos.

- **Escenario 6: pantallas de trabajador**
  - **Dado** que un trabajador escanea una entrada o ve el resultado,
  - **Cuando** se muestran,
  - **Entonces** siguen el sistema, con el color de resultado (válido o rechazado) legible y distinguible sin depender solo del color.

- **Escenario 7: pantallas sin prototipo**
  - **Dado** que abro una pantalla sin prototipo (aforo, consulta de aforo, recuperación de contraseña, cuenta),
  - **Cuando** se dibuja,
  - **Entonces** hereda el mismo sistema de diseño, sin inventar estilos propios.

- **Escenario 8: diálogos y menús**
  - **Dado** que abro el menú de cuenta o el selector de cine,
  - **Cuando** aparece,
  - **Entonces** el diálogo y los menús usan las superficies y la tipografía del sistema.

### 3.2 Accesibilidad y límites

- **Escenario 9: contraste**
  - **Dado** cualquier texto de la app,
  - **Cuando** se muestra sobre su fondo,
  - **Entonces** el contraste es al menos 4,5:1 y las áreas táctiles miden al menos 48 dp.

- **Escenario 10: fuente máxima**
  - **Dado** que el sistema usa el tamaño de fuente máximo,
  - **Cuando** recorro las pantallas principales,
  - **Entonces** no hay texto cortado ni controles inaccesibles, y las pantallas siguen siendo reconocibles.

## 4. Contrato asociado

Ninguno: no cambia `docs/spec/openapi.yaml` ni los datos que usa la app.

## 5. Casos límite y errores esperados

- Tema claro del sistema: se usa la paleta clara equivalente, igual de legible.
- Póster o imagen que no cargan: sustituto con el color y el icono del sistema, sin romper la composición.
- Textos muy largos (títulos de película o cines): se recortan con puntos suspensivos sin solaparse con el resto.
- Pantallas pequeñas u orientación horizontal: la información principal sigue visible y desplazable.
- Fuente del sistema al máximo: nada se corta ni se solapa.
- QR sobre fondo oscuro: siempre se dibuja sobre blanco.
- Modo de alto contraste o inversión de colores del sistema: la app no pierde información.
- Estados vacíos y de error: se ven con el estilo del sistema, nunca en blanco.

## 6. Verificación

- **App Android**:
  - Capturas del AVD `Pixel_10` de cada pantalla principal comparadas una a una con su prototipo.
  - Comprobación de los colores y del contraste de los textos sobre su fondo.
  - Revisión con la fuente del sistema al máximo y con TalkBack en las pantallas principales.
  - Las pruebas de interfaz existentes siguen pasando; solo se adaptan las que dependan de un texto o estilo concreto si cambia.
- **Accesibilidad (RNF-09)**: contraste, 48 dp, descripciones y fuente máxima.
- **Casos de prueba de la memoria**: los de la tabla CP que dependan de la interfaz, revisados con el nuevo aspecto.

## 7. Decisiones de clarificación

Respondidas por Alejandro el 2026-12-13 (todas las opciones recomendadas).

1. **Tema**: oscuro por defecto como los prototipos, con paleta clara equivalente que respeta el ajuste del sistema.
2. **Color dinámico**: se desactiva Material You para que la app se vea como los prototipos.
3. **Tipografía**: la del sistema, con pesos y tamaños ajustados a los prototipos. Sin fuente propia.
4. **Alcance**: primero el sistema común y después todas las pantallas por bloques de flujo (acceso, compra, entradas y trabajador).
5. **Animaciones**: solo las transiciones estándar; sin animaciones nuevas.
