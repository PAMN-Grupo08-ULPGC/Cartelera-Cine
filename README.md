# Cartelera-Cine

Aplicación móvil nativa en Android (Kotlin), con backend propio en Kotlin con Ktor, para consultar la cartelera de cine, reservar asientos, comprar entradas (pago simulado) y validarlas escaneando su código QR en el acceso a la sala. Trabajo Final de PAMN (EII - ULPGC).

**Equipo**: Joel Morera Apaza y Alejandro Celis Hernández Delgado.

> **Estado**: versión **1.0.2** publicada (etiqueta [`v1.0.2`](https://github.com/PAMN-Grupo08-ULPGC/Cartelera-Cine/releases/tag/v1.0.2)). Todas las historias de usuario están implementadas en la app, el backend y el panel, y el sistema está desplegado para la demostración (ver [Despliegue](#despliegue)). Los requisitos, el diseño, las pruebas y el proceso están en la [memoria](docs/memoria/memoria.tex); el contrato de la API, en [`docs/spec/openapi.yaml`](docs/spec/openapi.yaml), y las decisiones de arquitectura, en [MEMORY.md](MEMORY.md).

---

## Objetivos

Ofrecer un recorrido completo desde la consulta de la cartelera hasta el acceso a la sala: el cliente elige sesión y asientos, paga y obtiene sus entradas con QR (también sin conexión), y el trabajador del cine valida esas entradas en la puerta. El sistema debe garantizar que un mismo asiento nunca se vende dos veces aunque varios usuarios compren a la vez.

## Funcionalidades

Implementadas según los requisitos de la memoria (RF-01 a RF-17):

- Cartelera visible sin iniciar sesión; para el resto de funciones hay que iniciar sesión.
- Cartelera del cine más cercano según la ubicación, con selector para cambiar de cine.
- Registro e inicio de sesión de clientes. Las cuentas de trabajador las crea el administrador desde un panel de administración web sencillo.
- Recuperación de contraseña mediante un enlace enviado por correo electrónico.
- Búsqueda por título y género, y caché de la cartelera sin conexión.
- Detalle de película con sus sesiones.
- Selección de asientos en el mapa de la sala con bloqueo temporal de 8 minutos.
- Pago simulado y generación de entradas con código QR.
- Consulta de mis entradas, también sin conexión, e historial de compras pasadas.
- Aviso por notificación una hora antes de cada sesión, que se puede desactivar en cada entrada.
- Envío de la entrada a otra persona como imagen (por ejemplo, por WhatsApp).
- Validación de entradas escaneando el QR (trabajador) y consulta del aforo de cada sesión.
- Liberación automática de las reservas no pagadas.

## Capturas de pantalla

Capturas de la versión entregada (más en el apartado 3 de la memoria, junto con los prototipos de Figma y los cambios respecto a ellos):

| Cartelera | Detalle y sesiones | Selección de asientos |
| :---: | :---: | :---: |
| <img src="docs/memoria/figuras/capturas/cartelera.png" width="220" alt="Cartelera con la película destacada y filtros por género"> | <img src="docs/memoria/figuras/capturas/detalle.png" width="220" alt="Detalle de película con sus sesiones"> | <img src="docs/memoria/figuras/capturas/asientos.png" width="220" alt="Mapa de la sala con dos asientos seleccionados"> |
| **Pago simulado** | **Mis entradas** | **Entrada con QR** |
| <img src="docs/memoria/figuras/capturas/pago.png" width="220" alt="Formulario de pago simulado"> | <img src="docs/memoria/figuras/capturas/mis-entradas.png" width="220" alt="Listado de entradas próximas"> | <img src="docs/memoria/figuras/capturas/entrada-qr.png" width="220" alt="Entrada con su código QR y el aviso previo"> |
| **Sin conexión** | **Escáner del trabajador** | **Aforo de una sesión** |
| <img src="docs/memoria/figuras/capturas/sin-conexion.png" width="220" alt="Cartelera guardada mostrada sin conexión"> | <img src="docs/memoria/figuras/capturas/escaneo.png" width="220" alt="Pantalla de escaneo de entradas"> | <img src="docs/memoria/figuras/capturas/aforo.png" width="220" alt="Capacidad, vendidas y validadas de una sesión"> |

Panel de administración:

<img src="docs/memoria/figuras/capturas/panel.png" width="660" alt="Lista de trabajadores en el panel de administración">

## Tecnologías

| Parte | Tecnología | Versión |
| :--- | :--- | :--- |
| App | Android nativo con Kotlin y Jetpack Compose; Navigation Compose y Retrofit | Kotlin 2.2.10, Compose BOM 2026.02.01, Retrofit 3.0.0; SDK mínimo 28, objetivo 37 |
| Backend | Kotlin con Ktor | Ktor 3.6.2, Kotlin 2.4.21, JDK 25 |
| Base de datos | PostgreSQL | 18 |
| Panel de administración | Angular y Angular Material (CRUD de trabajadores) | Angular 21.2, TypeScript 5.9, Node.js 24 |
| Envío de correo | SMTP de una cuenta de Gmail con contraseña de aplicación | Recuperación de contraseña y alta de trabajadores |
| Despliegue | Render (backend en Docker), Neon (PostgreSQL) y Netlify (panel) | Capa gratuita |

## Arquitectura

- **App Android** (Kotlin) con arquitectura **MVVM**: la vista muestra el estado, el VistaModelo lo prepara y reacciona a las acciones del usuario, y el modelo agrupa los datos y su acceso.
- **Backend** en Kotlin con **Ktor**: concentra la lógica de negocio y es el único que accede a la base de datos **PostgreSQL**.
- **Panel de administración** en **Angular**: CRUD de las cuentas de trabajador.
- La app y el panel se comunican con el backend mediante la API de [`docs/spec/openapi.yaml`](docs/spec/openapi.yaml).

Más detalle en el apartado 4 de la memoria.

## Configuración, compilación y ejecución

### Backend

Necesitas un JDK 17 o superior para ejecutar Gradle (el JDK 25 del backend lo descarga Gradle) y Docker Desktop para la base de datos local y los tests. Desde la carpeta `backend/`:

1. Copia la configuración de ejemplo: `cp .env.example .env` (en PowerShell, `Copy-Item .env.example .env`). Sus valores son ficticios y sirven tal cual en local; `.env` no se sube a Git. Sin `QR_SECRET` (la clave que firma los QR de las entradas) el servidor no arranca: si tu `.env` es anterior, añádela desde `.env.example`. Lo mismo con `PASSWORD_RESET_URL`, la dirección del enlace del correo de recuperación de contraseña. Sin `GMAIL_ADDRESS` ni `GMAIL_APP_PASSWORD`, los correos no se envían: se escriben en el registro del servidor, enlace incluido, para probarlos en local. Para enviarlos de verdad, pon en `.env` una cuenta de Gmail con la verificación en dos pasos activada y una contraseña de aplicación creada en la página de contraseñas de aplicación de esa cuenta.
2. Levanta PostgreSQL: `docker compose up -d`. Está listo cuando `docker compose ps` lo muestra como `healthy`.
3. Arranca el servidor: `./gradlew run` (en Windows, `gradlew.bat run`). Al arrancar aplica las migraciones, carga los datos de prueba si `SEED_DATA_ENABLED=true` y crea el administrador inicial con `ADMIN_EMAIL` y `ADMIN_PASSWORD` si todavía no hay ninguno.
4. Comprueba que funciona: `http://localhost:8080/api/v1/health` responde `{"status":"UP"}`. Si la base de datos no contesta en 2 segundos, responde `503`; el registro del servidor explica por qué no conecta.

| Acción | Comando |
| :--- | :--- |
| Ejecutar los tests (con Docker Desktop abierto) | `./gradlew test` |
| Parar la base de datos | `docker compose stop` |
| Borrar la base de datos y empezar de cero | `docker compose down -v` |

**Cuentas de prueba** (solo con `SEED_DATA_ENABLED=true`): `cliente@cartelera.test` y `trabajador@cartelera.test`. Sus contraseñas, ficticias, están en `backend/.env.example`. El administrador es el de `ADMIN_EMAIL` en tu `.env`.

El servidor escucha en el puerto 8080; para usar otro, cambia `PORT` en `.env`. Cada variable está explicada en `.env.example`.

### App Android

Necesitas Android Studio con el SDK de Android (la app pide como mínimo Android 9, API 28) y un emulador o un móvil.

1. Abre la raíz del repositorio en Android Studio. El SDK se configura en `local.properties`, que Android Studio crea solo y no se sube a Git.
2. Arranca el backend (apartado anterior). La app llama por defecto a `http://10.0.2.2:8080/api/v1/`, que es el `localhost` del PC visto desde el emulador.
3. Lanza la configuración `app` desde Android Studio.

| Acción | Comando (desde la raíz) |
| :--- | :--- |
| Tests unitarios | `./gradlew test` |
| APK de debug | `./gradlew assembleDebug` |
| Tests instrumentados (con emulador o móvil) | `./gradlew connectedAndroidTest` |

Mientras una ruta no esté en el backend de `develop`, la app puede usar un servidor simulado que responde con los ejemplos del contrato: `npx @stoplight/prism-cli mock -h 0.0.0.0 -p 4010 docs/spec/openapi.yaml` y la línea `api.baseUrl=http://10.0.2.2:4010/` en `local.properties`. Los detalles están en [`app/AGENTS.md`](app/AGENTS.md).

### Panel de administración

Necesitas Node.js 24 y el backend arrancado. Desde la carpeta `admin/`:

1. Instala las dependencias: `npm ci`.
2. Arranca el panel: `npm start`. Se abre en `http://localhost:4200` y reenvía las peticiones `/api` al backend de `http://localhost:8080` (`proxy.conf.json`), así que no hace falta configurar CORS.
3. Inicia sesión con el administrador de `ADMIN_EMAIL` y `ADMIN_PASSWORD` del `.env` del backend.

| Acción | Comando (desde `admin/`) |
| :--- | :--- |
| Tests (Vitest) | `npm test` |
| Compilación de producción | `npx ng build` (en `dist/cartelera-admin/browser`) |

### Integración continua

GitHub Actions comprueba cada pull request y cada push a `main` y `develop`, solo para la parte que cambia:

| Workflow | Se lanza con cambios en | Qué hace | Artefacto |
| :--- | :--- | :--- | :--- |
| [Backend](.github/workflows/backend.yml) | `backend/` | Tests y JAR ejecutable | `backend-jar` |
| [App Android](.github/workflows/android.yml) | `app/` y el build de Gradle | Tests unitarios y APK de debug | `app-debug-apk` |
| [Panel de administración](.github/workflows/admin.yml) | `admin/` | Tests y compilación | — |

Los artefactos se descargan durante 7 días desde la página de cada ejecución en la pestaña *Actions*.

### Despliegue

El sistema está desplegado en servicios con capa gratuita para la demostración:

| Parte | Servicio | Dirección |
| :--- | :--- | :--- |
| Backend | Render, imagen Docker de [`backend/Dockerfile`](backend/Dockerfile), configurado en [`render.yaml`](render.yaml) | `https://cartelera-cine-api.onrender.com/api/v1/health` |
| Base de datos | Neon (PostgreSQL gestionado) | Solo accesible desde el backend |
| Panel | Netlify, configurado en [`netlify.toml`](netlify.toml) | `https://cartelera-cine-admin.netlify.app` |

Render vuelve a desplegar el backend con cada versión publicada en `main`. Las credenciales se configuran como variables de entorno en cada servicio y no están en el repositorio. El backend gratuito se suspende tras unos 15 minutos sin peticiones (la primera tarda alrededor de un minuto) y no puede enviar correo por SMTP, así que los correos se escriben en su registro. Los pasos están en [`docs/despliegue.md`](docs/despliegue.md).

Para usar la app contra el despliegue, añade a `local.properties` la línea `api.baseUrl=https://cartelera-cine-api.onrender.com/api/v1/` y genera la APK con `./gradlew assembleDebug`.

## Librerías, recursos y licencias

Todas las dependencias se descargan con Gradle o npm; no se ha copiado código de terceros en el repositorio.

| Parte | Librería | Versión | Licencia |
| :--- | :--- | :--- | :--- |
| App | AndroidX (Core, Activity, Lifecycle, Navigation Compose), Jetpack Compose y Material 3 | BOM 2026.02.01, Navigation 2.10.2 | Apache 2.0 |
| App | Retrofit y OkHttp | 3.0.0 | Apache 2.0 |
| App | kotlinx.serialization y kotlinx.coroutines | 1.9.0 y 1.10.2 | Apache 2.0 |
| App | Coil (carga de carteles) | 3.3.0 | Apache 2.0 |
| App | ZXing Core (dibujar el QR) | 3.5.3 | Apache 2.0 |
| App | CameraX | 1.7.0 | Apache 2.0 |
| App | ML Kit Barcode Scanning (leer el QR) | 17.3.0 | Términos de servicio de ML Kit (Google) |
| Backend | Ktor | 3.6.2 | Apache 2.0 |
| Backend | Exposed | 1.6.1 | Apache 2.0 |
| Backend | HikariCP | 7.1.0 | Apache 2.0 |
| Backend | Flyway | 13.13.0 | Apache 2.0 |
| Backend | Driver JDBC de PostgreSQL | 42.7.15 | BSD-2-Clause |
| Backend | Password4j (Argon2id) | 1.8.4 | Apache 2.0 |
| Backend | Angus Mail | 2.0.5 | EPL 2.0 / GPL 2.0 con excepción de Classpath |
| Backend | Logback | 1.6.8 | EPL 1.0 / LGPL 2.1 |
| Backend (tests) | Testcontainers | 2.0.5 | MIT |
| Panel | Angular, Angular CDK y Angular Material | 21.2 | MIT |
| Panel | RxJS | 7.8 | Apache 2.0 |
| Panel (tests) | Vitest y jsdom | 4.0 y 28 | MIT |

**Recursos gráficos:**

- Carteles de las películas: se cargan desde el servicio de imágenes de [The Movie Database (TMDB)](https://www.themoviedb.org). *This product uses the TMDB API but is not endorsed or certified by TMDB.* Los datos de las películas y los cines son de prueba.
- Iconos de la app y del panel: Material Icons / Material Symbols de Google (Apache 2.0).
- Tipografías del panel: Inter y Space Grotesk, de Google Fonts (SIL Open Font License 1.1). La app usa la tipografía del sistema.
- Prototipos: diseñados por el equipo en Figma ([`docs/memoria/figuras/mockups/`](docs/memoria/figuras/mockups/)).

## Versión entregada

La versión entregada es la **1.0.2**, identificada por la etiqueta [`v1.0.2`](https://github.com/PAMN-Grupo08-ULPGC/Cartelera-Cine/releases/tag/v1.0.2) en `main`. El commit exacto es el que señala esa etiqueta (`git rev-list -n 1 v1.0.2`) y también figura en el documento de la entrega.

| Versión | Contenido |
| :--- | :--- |
| 1.0.0 | Primera versión completa: app, backend, panel y despliegue. |
| 1.0.1 | Sesión diaria a las 14:00 en la Sala 1 de cada cine para la demostración. |
| 1.0.2 | Memoria y README actualizados para la entrega. |

Las versiones se publican en `main` con una etiqueta `vX.Y.Z` (SemVer) siguiendo Gitflow; el historial está en la [lista de etiquetas](https://github.com/PAMN-Grupo08-ULPGC/Cartelera-Cine/tags).

---

## Aportaciones individuales

Síntesis de lo que aportó cada integrante (no aparece en la memoria, que se entrega sin nombres). Las decisiones de arquitectura y el contrato de la API se acordaron entre los dos; el 3 de diciembre se repartieron las historias de usuario y cada uno llevó las suyas de principio a fin: servidor, aplicación o panel y tests.

| Integrante | Aportaciones |
|---|---|
| **Joel Morera Apaza** ([`YoelRuso`](https://github.com/YoelRuso)) | Infraestructura base del servidor; registro, inicio y cierre de sesión, reserva de asientos con control de concurrencia, pago simulado, recuperación de contraseña y cuentas de trabajador en el servidor; sus pantallas en la aplicación (HU-01, HU-03, HU-06, HU-07 y HU-12) y el panel de administración en Angular (HU-02). Al final, el estilo oscuro de la aplicación, los carteles de TMDB, el despliegue en Render, Neon y Netlify, y las versiones 1.0.0, 1.0.1 y 1.0.2. |
| **Alejandro Celis Hernández Delgado** ([`alejandrohdelgado`](https://github.com/alejandrohdelgado)) | Estructura y navegación de la aplicación; cartelera, cine más cercano, detalle de película, Mis entradas, validación por QR, aforo, aviso previo y compartir entrada en la aplicación (HU-04, HU-05, HU-08 a HU-11 y HU-13, y RF-13); diseño visual; y la cartelera, el detalle, Mis entradas, la validación y el aforo en el servidor. |

Las especificaciones de cada uno están en `specs/<capa>/Joel/` y `specs/<capa>/Alejandro/`, y sus issues y pull requests, asignados en GitHub.

---

## 1. Estructura del Repositorio

```
.agents/         → agentes, comandos y skills del flujo SDD asistido por IA
app/             → proyecto Android (Kotlin)
backend/         → servidor Ktor (proyecto Gradle independiente)
admin/           → panel de administración web (Angular)
docs/            → enunciado, memoria, diagramas, datos de prueba, constitución y contratos (ver docs/README.md)
specs/           → especificaciones por capa y persona (specs/backend/<persona>/, specs/app/<persona>/, specs/admin/<persona>/), cada una con su <numero>-<nombre>/ y sus spec.md, plan.md y tasks.md
AGENTS.md        → reglas siempre activas para los asistentes de IA
CLAUDE.md        → contexto del proyecto y reglas de Git, commits y nombres
MEMORY.md        → estado vivo del proyecto, ADRs y roadmap de specs
MEMORY.Alejandro.local.md → memoria personal de Alejandro (no se versiona)
MEMORY.Joel.local.md      → memoria personal de Joel (no se versiona)
```

### Reparto del equipo

Los dos miembros trabajan en todas las capas; el reparto es por tarea y spec. Cada uno escribe sus specs en su carpeta (`specs/<capa>/<persona>/`) y no edita las de la otra persona. `MEMORY.md` es el estado global; cada `MEMORY.<persona>.local.md` es personal y está excluido de Git. La estructura completa está en [`specs/README.md`](specs/README.md).

Cada persona lleva sus historias de punta a punta (backend, app o panel y tests); el detalle está en [Aportaciones individuales](#aportaciones-individuales).

Las reglas de cada parte están en [`backend/AGENTS.md`](backend/AGENTS.md), [`app/AGENTS.md`](app/AGENTS.md) y [`admin/AGENTS.md`](admin/AGENTS.md).

---

## 2. Metodología: Spec-Driven Development (SDD)

Cada funcionalidad se especifica antes de programarla, partiendo de las historias de usuario (HU) y requisitos (RF/RNF) de la memoria. Los comandos de `.agents/commands/` se usan en este orden:

`/sdd-constitution` → `/sdd-spec` → `/sdd-clarify` → `/sdd-plan` → `/sdd-tasks` → `/sdd-implement` → `/sdd-validate`

Además, `/sdd-change` propaga cambios a una spec ya aprobada y `/sdd-status` informa del estado.

### Los 4 Agentes Especializados (`.agents/agents/`)

| Agente | Archivo | Rol | Permisos |
| :--- | :--- | :--- | :--- |
| **Coordinador** | [`coordinador.md`](.agents/agents/coordinador.md) | Director de proyecto y único interlocutor con el usuario. | Custodia el control humano y coordina iteraciones. No modifica código. |
| **Planificador** | [`planificador.md`](.agents/agents/planificador.md) | Analista de requisitos y diseñador técnico. | **Solo lectura** sobre el código. Redacta specs en `specs/`, planes técnicos y contratos OpenAPI/SQL. |
| **Implementador** | [`implementador.md`](.agents/agents/implementador.md) | Desarrollador de la app Android y del backend. | Edición de código y ejecución de tests. **Entregas didácticas de máx. ~50 líneas por bloque con explicación previa**. |
| **Revisor** | [`revisor.md`](.agents/agents/revisor.md) | Auditor independiente de calidad y QA. | Inspección y ejecución de verificaciones. Emite dictamen de "Aprobado" o "Rechazado con causas". |

### Las 3 Puertas de Aprobación Humana

```mermaid
flowchart LR
    A["/sdd-spec"] --> B["/sdd-clarify"]
    B --> G1{"🔒 GATE 1\n¿Usuario aprueba spec.md?"}
    G1 -- Sí --> C["/sdd-plan"]
    C --> G2{"🔒 GATE 2\n¿Usuario aprueba Plan y OpenAPI?"}
    G2 -- Sí --> D["/sdd-tasks"]
    D --> G3{"🔒 GATE 3\n¿Usuario aprueba tareas T1..Tn?"}
    G3 -- Sí --> E["/sdd-implement (Tarea a Tarea)"]
    E --> F["/sdd-validate"]
```

1. **Gate 1 (`/sdd-clarify`)**: Aprobación de los requisitos de la funcionalidad y resolución de dudas antes de diseñar.
2. **Gate 2 (`/sdd-plan`)**: Aprobación del diseño técnico, del esquema de datos y de los cambios en `docs/spec/openapi.yaml`.
3. **Gate 3 (`/sdd-tasks`)**: Aprobación de la lista ordenada de tareas atómicas antes de tocar una sola línea de código.

Estas puertas no sustituyen la revisión en GitHub: todo cambio llega a `develop` (y de ahí a `main` en cada versión) mediante un pull request revisado por el otro miembro del equipo.

---

## 3. Documentos de Referencia

- [`docs/constitution.md`](docs/constitution.md): leyes inmutables del proyecto (Contract-First, aislamiento de datos, RFC 7807, estados de UI, calidad de tests).
- [`docs/spec/openapi.yaml`](docs/spec/openapi.yaml): contrato API único entre la app, el panel y el backend, acordado para todas las HU; cada `/sdd-plan` lo ajusta si hace falta.
- `backend/src/main/resources/db/migration/`: migraciones de Flyway con el esquema de la base de datos.
- [`specs/templates/SPEC-TEMPLATE.md`](specs/templates/SPEC-TEMPLATE.md): plantilla para nuevas especificaciones con criterios Gherkin.
- [`.agents/skills/`](.agents/skills/): skills de apoyo: `frontend-desing`, `ui-taste` e `ios-design` (criterios de diseño de interfaz) y `chrome-devtools` (depuración en navegador, solo útil si alguna parte del proyecto es web). `skills-lock.json` registra el origen y la versión de `ui-taste` e `ios-design`.
