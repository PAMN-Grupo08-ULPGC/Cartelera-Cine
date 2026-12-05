# Plan técnico app/Joel/001: Registro, inicio y cierre de sesión (app)

> **Estado**: Gate 2 aprobado (2026-12-05). Pendiente de las tareas (Gate 3).  
> **Spec**: `specs/app/Joel/001-registro-e-inicio-de-sesion/spec.md`  
> **Arquitectura**: MVVM (ADR-008) con las librerías del ADR-025 y la estructura de `app/AGENTS.md`.

---

## 1. Contrato

No cambia `docs/spec/openapi.yaml`. Se usan `POST /auth/register`, `POST /auth/login` y `POST /auth/logout`, que ya están en el backend de `develop`.

---

## 2. Capa de datos (`data/`)

| Archivo | Contenido |
|---|---|
| `remote/dto/AuthDtos.kt` | Añade `RegisterRequest(name, email, password)` y `LoginRequest(email, password)`. |
| `remote/dto/ProblemDetail.kt` | `ProblemDetail(type, title, status, detail?, errors?)` y `FieldError(field, message)`, como en el contrato. |
| `remote/ApiService.kt` | `register`, `login` y `logout`. `logout` devuelve `Response<Unit>` y acepta una cabecera `Authorization` opcional para cerrar una sesión que no se ha guardado. |
| `remote/ApiError.kt` | `sealed interface ApiError`: `Network` (sin conexión o tiempo agotado), `Problem(type, fieldErrors)` (error del contrato) y `Unexpected` (500 sin cuerpo, JSON que no se entiende…). Una función convierte la excepción de Retrofit u OkHttp en uno de los tres. |
| `auth/AuthRepository.kt` | Junta `ApiService` y `SessionStore`. Devuelve un resultado propio (éxito con el usuario o un `ApiError`), sin lanzar excepciones hacia la interfaz. |

**Reglas de `AuthRepository`:**
- `register` y `login` guardan la sesión al recibir la respuesta.
- Si el usuario que entra es `ADMIN`, no guarda la sesión y llama a `logout` con su token para no dejar una sesión abierta en el servidor; devuelve un resultado «cuenta de administración» (escenario 5).
- `logout` borra la sesión del dispositivo siempre, después de intentar avisar al servidor, aunque falle la red o el servidor responda 401 (escenarios 9 y 10).

Se añade `AuthRepository` al `AppContainer`.

---

## 3. Capa de interfaz (`ui/`)

| Paquete | Contenido |
|---|---|
| `ui/auth/AuthValidation.kt` | Funciones puras que validan nombre, correo y contraseña y devuelven el tipo de error (`enum`), no el texto. Recortan los espacios antes de validar. |
| `ui/login/` | `LoginScreen` y `LoginViewModel`. |
| `ui/register/` | `RegisterScreen` y `RegisterViewModel`. |
| `ui/account/` | `AccountDialog` y `AccountViewModel`. |

**Estado de los formularios.** Cada ViewModel expone un `StateFlow` con un `data class` de estado: lo escrito, el error de cada campo, el error general, si hay una petición en curso y el resultado (el rol al iniciar sesión, la cuenta creada o la sesión cerrada). Los formularios no usan el `UiState` común porque está pensado para cargar datos (cargando, éxito, vacío y error) y no para errores por campo ni para conservar lo escrito. RNF-07 se cumple igual: hay estado de carga y de error.

**Resultados y navegación.** Cuando el estado trae un resultado, la pantalla llama a su callback (`onLoggedIn(role)`, `onRegistered()`, `onLoggedOut()`) y avisa al ViewModel de que ya lo ha consumido. Las pantallas no navegan: reciben también `onGoToRegister`, `onGoToLogin`, `onForgotPassword` y `onContinueAsGuest`, que se conectarán a la navegación del #10. `MainActivity` no se toca.

**Doble envío.** Mientras hay una petición en curso, el ViewModel ignora nuevos envíos y el botón está desactivado (escenario 8).

**Textos.** Todos en `res/values/strings.xml`. El ViewModel devuelve tipos de error y la pantalla elige el texto, así no depende de `Context` y se puede probar sin Android.

**Accesibilidad (RNF-09).** Iconos con `contentDescription` (los decorativos, con `null`), botones y campos de al menos 48 dp, colores del tema y tamaños de texto en `sp`.

---

## 4. Dependencias nuevas

- `androidx.compose.material:material-icons-extended`: iconos de los prototipos (ojo, sobre, candado, persona y flecha atrás). La versión la fija el BOM de Compose; R8 elimina en la versión final los que no se usan.
- `org.jetbrains.kotlinx:kotlinx-coroutines-test` (solo en tests): controla el tiempo de las corrutinas de los ViewModel.

---

## 5. Tests (`app/src/test`)

- `AuthValidationTest`: nombre vacío o de espacios, 100 y 101 caracteres, formatos de correo, contraseñas de 7, 8, 128 y 129 caracteres.
- `ApiErrorTest`: sin red, 401 `invalid-credentials`, 409 con `errors` en `email`, 500 sin cuerpo.
- `LoginViewModelTest`, `RegisterViewModelTest` y `AccountViewModelTest`, con un `ApiService` falso y el `InMemorySessionStore`: escenarios 1 a 10 de la spec.

La revisión visual se hace con `@Preview` de cada pantalla en sus estados.

---

## 6. Integración (T4)

Cuando el #10 esté en `develop`: añadir las rutas de inicio de sesión y registro al `NavHost`, conectar los callbacks y limpiar la pila al cerrar sesión para que «Atrás» no vuelva a pantallas privadas (RF-03). Se prueba en el emulador contra el backend local.
