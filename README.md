# Cartelera-Cine

Aplicación móvil nativa en Android (Kotlin), con backend propio en Kotlin con Ktor, para consultar la cartelera de cine, reservar asientos, comprar entradas (pago simulado) y validarlas escaneando su código QR en el acceso a la sala. Trabajo Final de PAMN (EII - ULPGC).

**Equipo**: Joel Morera Apaza y Alejandro Celis Hernández Delgado.

> **Estado**: fase de implementación. El contrato de la API está acordado en [`docs/spec/openapi.yaml`](docs/spec/openapi.yaml). Los requisitos y casos de uso están en la [memoria](docs/memoria/memoria.tex); el stack y la arquitectura están en [MEMORY.md](MEMORY.md).
>
> | Parte | Hecho | Siguiente |
> | :--- | :--- | :--- |
> | Backend | Infraestructura base (spec [`backend/Joel/001`](specs/backend/Joel/001-infraestructura-base/)): configuración, PostgreSQL con migraciones y datos de prueba, errores `problem+json`, validación, contraseñas, sesiones por token, autorización por rol, administrador inicial, `/health` con comprobación de la base de datos y registro de peticiones sin datos sensibles. Registro, inicio y cierre de sesión y perfil (spec [`backend/Joel/002`](specs/backend/Joel/002-registro-e-inicio-de-sesion/)). Mapa de asientos, reserva de 8 minutos sin ventas dobles, cancelación y liberación de reservas caducadas (spec [`backend/Joel/003`](specs/backend/Joel/003-reserva-de-asientos/)). Pago simulado con una entrada por asiento y su QR firmado, sin entradas duplicadas al reintentar (spec [`backend/Joel/004`](specs/backend/Joel/004-pago-de-la-reserva/)). Recuperación de contraseña por correo con un código de 30 minutos y un solo uso (spec [`backend/Joel/005`](specs/backend/Joel/005-recuperacion-de-contrasena/)). Cuentas de trabajador para el panel: alta con correo de bienvenida, lista, modificación, baja y reactivación (spec [`backend/Joel/006`](specs/backend/Joel/006-cuentas-de-trabajador/)) | «Mis entradas», validación por QR y aforo (HU-08, HU-09, HU-11) |
> | App Android | Estructura base: tema, navegación por rol con pantallas provisionales, cliente de red y sesión en memoria | Pantallas de cada historia de usuario |
> | Panel de administración | — | Crear el proyecto (HU-02) |

---

## Objetivos

Ofrecer un recorrido completo desde la consulta de la cartelera hasta el acceso a la sala: el cliente elige sesión y asientos, paga y obtiene sus entradas con QR (también sin conexión), y el trabajador del cine valida esas entradas en la puerta. El sistema debe garantizar que un mismo asiento nunca se vende dos veces aunque varios usuarios compren a la vez.

## Funcionalidades

Previstas según los requisitos de la memoria (RF-01 a RF-17):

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

Prototipos diseñados en Figma (todavía no son capturas de la app implementada):

| Inicio de sesión | Cartelera | Detalle de película |
| :---: | :---: | :---: |
| <img src="docs/memoria/figuras/mockups/03-iniciar-sesion.png" width="220" alt="Pantalla de inicio de sesión"> | <img src="docs/memoria/figuras/mockups/02-cartelera-registrado.png" width="220" alt="Cartelera de películas"> | <img src="docs/memoria/figuras/mockups/08-detalle-pelicula.png" width="220" alt="Detalle de película con sus sesiones"> |
| **Pago simulado** | **Mis entradas** | **Entrada con QR** |
| <img src="docs/memoria/figuras/mockups/07-pago-simulado.png" width="220" alt="Formulario de pago simulado"> | <img src="docs/memoria/figuras/mockups/05-mis-entradas.png" width="220" alt="Listado de mis entradas"> | <img src="docs/memoria/figuras/mockups/09-detalle-entrada.png" width="220" alt="Entrada con código QR"> |
| **Registro** | **Cartelera sin sesión** | **Escáner del trabajador** |
| <img src="docs/memoria/figuras/mockups/04-registro.png" width="220" alt="Formulario de registro"> | <img src="docs/memoria/figuras/mockups/01-cartelera-sin-registrar.png" width="220" alt="Cartelera sin iniciar sesión"> | <img src="docs/memoria/figuras/mockups/11-pantalla-camara.png" width="220" alt="Escáner de códigos QR"> |
| **Selección de asientos** | **Resultado de validación** | **Menú de cuenta** |
| <img src="docs/memoria/figuras/mockups/06-escoger-asiento.png" width="220" alt="Mapa de la sala para elegir butacas"> | <img src="docs/memoria/figuras/mockups/10-detalle-entrada-trabajador.png" width="220" alt="Resultado de validar una entrada"> | <img src="docs/memoria/figuras/mockups/12-menu-cuenta.png" width="220" alt="Menú de cuenta con cierre de sesión"> |

## Tecnologías

| Parte | Tecnología | Versión |
| :--- | :--- | :--- |
| App | Android nativo con Kotlin y Jetpack Compose; Navigation Compose y Retrofit | Kotlin 2.2.10, Compose BOM 2026.02.01, Retrofit 3.0.0; SDK mínimo 28, objetivo 37 |
| Backend | Kotlin con Ktor | Ktor 3.6.2, Kotlin 2.4.21, JDK 25 |
| Base de datos | PostgreSQL | 18 |
| Panel de administración | Angular (CRUD de trabajadores) | *Pendiente* |
| Envío de correo | SMTP de una cuenta de Gmail con contraseña de aplicación | Recuperación de contraseña |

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

*Pendiente.* Incluirá los requisitos, la configuración necesaria y los pasos para arrancarlo.

### Integración continua

GitHub Actions comprueba cada pull request y cada push a `main` y `develop`, solo para la parte que cambia:

| Workflow | Se lanza con cambios en | Qué hace | Artefacto |
| :--- | :--- | :--- | :--- |
| [Backend](.github/workflows/backend.yml) | `backend/` | Tests y JAR ejecutable | `backend-jar` |
| [App Android](.github/workflows/android.yml) | `app/` y el build de Gradle | Tests unitarios y APK de debug | `app-debug-apk` |

Los artefactos se descargan durante 7 días desde la página de cada ejecución en la pestaña *Actions*.

## Librerías, recursos y licencias

*Pendiente.* Se listarán las librerías, recursos gráficos y fragmentos reutilizados con su fuente y licencia.

## Versión entregada

*Pendiente.* Se identificará mediante una etiqueta o *release* de GitHub y su commit.

---

## 1. Estructura del Repositorio

```
.agents/         → agentes, comandos y skills del flujo SDD asistido por IA
app/             → proyecto Android (Kotlin)
backend/         → servidor Ktor (proyecto Gradle independiente)
admin/           → panel de administración web (Angular; proyecto pendiente de crear)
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

Cada persona lleva sus historias de punta a punta (backend, app o panel y tests); las issues están asignadas en GitHub:

- **Joel** (cuentas y compra): HU-01 Registro, HU-03 Inicio y cierre de sesión, HU-06 Reserva de asientos, HU-07 Pago, HU-12 Recuperación de contraseña y HU-02 Panel de administración, además de la infraestructura base del backend.
- **Alejandro** (cartelera, entradas y trabajador): estructura base y navegación de la app, HU-04 Cartelera, RF-13 Cine más cercano, HU-05 Detalle de película, HU-08 Mis entradas, HU-09 Validación por QR, HU-11 Aforo, HU-10 Aviso previo y HU-13 Compartir entrada.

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
