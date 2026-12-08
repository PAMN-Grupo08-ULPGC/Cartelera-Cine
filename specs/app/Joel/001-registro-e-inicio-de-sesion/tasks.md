# Tareas app/Joel/001: Registro, inicio y cierre de sesión (app)

> **Estado**: Gate 3 aprobado (2026-12-05). T3.1–T3.9 completadas; T4.1 bloqueada por el #10.  
> **Fecha**: 2026-12-05  
> **Spec**: [`spec.md`](spec.md) (Gate 1) · **Plan**: [`plan.md`](plan.md) (Gate 2) · **Issues**: #12 y #14  
> **Capa**: app · **Persona**: Joel Morera Apaza  
> **Rama**: `feature/14-acceso-app`, desde `develop`.

Reglas para todas las tareas:
- Van en orden, porque cada una depende de las anteriores.
- Se entregan en bloques de unas 50 líneas como máximo, con la explicación antes del código.
- Una tarea está terminada cuando `.\gradlew.bat test` pasa completo y se cumple su criterio de «Hecho». Entonces se commitea por separado, con Conventional Commits y «Relacionado con #12» o «Relacionado con #14».

> **Progreso**: T3.1–T3.9 completadas (35 tests en verde). Revisión manual en el emulador contra el backend local (2026-12-05), con un `MainActivity` temporal que no se subió: errores de campos vacíos, registro (`201`), cierre de sesión (`204`), login incorrecto (`401`) y correcto (`200`). Pendiente: T4.1 cuando el #10 esté en `develop`, y T4.2.

---

## T1 · Persistencia y T2 · Backend

Sin tareas: el backend de la spec `backend/Joel/002` ya está en `develop`.

---

## T3 · App Android

### T3.1 Dependencias nuevas
- **Archivos**: `gradle/libs.versions.toml`, `app/build.gradle.kts`.
- **Qué**: `material-icons-extended` (versión del BOM de Compose) y `kotlinx-coroutines-test` solo para tests (plan, sección 4).
- **Hecho**: `.\gradlew.bat :app:assembleDebug` compila.
- **Commit**: `chore: añadir los iconos de Material y coroutines-test`

### T3.2 Errores de la API
- **Archivos**: `data/remote/dto/AuthDtos.kt`, `data/remote/dto/ProblemDetail.kt`, `data/remote/ApiError.kt`, `ApiErrorTest`.
- **Qué**: `RegisterRequest`, `LoginRequest`, `ProblemDetail`, `FieldError` y la conversión de una excepción en `ApiError` (`Network`, `Problem`, `Unexpected`).
- **Hecho**: los tests cubren sin red, 401 `invalid-credentials`, 409 con `errors` en `email` y 500 sin cuerpo.
- **Commit**: `feat: traducir los errores de la API a ApiError`

### T3.3 Repositorio de autenticación
- **Archivos**: `data/remote/ApiService.kt`, `data/auth/AuthRepository.kt`, `di/AppContainer.kt`, `AuthRepositoryTest`.
- **Qué**: `register`, `login` y `logout` en `ApiService`; `AuthRepository` guarda la sesión, rechaza la cuenta `ADMIN` cerrando su sesión en el servidor y borra siempre la sesión al cerrar.
- **Hecho**: los tests cubren registro y login correctos, ADMIN, y cierre de sesión con red, sin red y con 401.
- **Spec**: escenarios 1, 4, 5, 9 y 10.
- **Commit**: `feat: añadir el repositorio de autenticación`

### T3.4 Validación en la app
- **Archivos**: `ui/auth/AuthValidation.kt`, `AuthValidationTest`.
- **Qué**: validación de nombre, correo y contraseña que devuelve el tipo de error.
- **Hecho**: los tests cubren los límites de la sección 5 de la spec.
- **Spec**: escenario 2.
- **Commit**: `feat: validar nombre, correo y contraseña en la app`

### T3.5 ViewModel del inicio de sesión
- **Archivos**: `ui/login/LoginViewModel.kt`, `LoginViewModelTest`.
- **Hecho**: los tests cubren cliente, trabajador, ADMIN, 401, sin red y doble envío.
- **Spec**: escenarios 4 a 8.
- **Commit**: `feat: añadir el ViewModel del inicio de sesión`

### T3.6 Pantalla del inicio de sesión
- **Archivos**: `ui/login/LoginScreen.kt`, `res/values/strings.xml`.
- **Hecho**: compila y las previews muestran los estados vacío, con errores y cargando.
- **Commit**: `feat: añadir la pantalla de inicio de sesión`

### T3.7 ViewModel del registro
- **Archivos**: `ui/register/RegisterViewModel.kt`, `RegisterViewModelTest`.
- **Hecho**: los tests cubren registro correcto, datos no válidos sin petición, 409, sin red y doble envío.
- **Spec**: escenarios 1, 2, 3, 7 y 8.
- **Commit**: `feat: añadir el ViewModel del registro`

### T3.8 Pantalla del registro
- **Archivos**: `ui/register/RegisterScreen.kt`, `res/values/strings.xml`.
- **Hecho**: compila y las previews muestran los estados vacío, con errores y cargando.
- **Commit**: `feat: añadir la pantalla de registro`

### T3.9 Diálogo de la cuenta
- **Archivos**: `ui/account/AccountViewModel.kt`, `ui/account/AccountDialog.kt`, `AccountViewModelTest`.
- **Hecho**: los tests cubren el cierre con y sin red; la preview muestra el diálogo.
- **Spec**: escenarios 9 y 10.
- **Commit**: `feat: añadir el diálogo de la cuenta con cierre de sesión`

---

## T4 · Integración

### T4.1 Navegación y prueba en el emulador
- **Bloqueada** hasta que el #10 esté en `develop`.
- **Qué**: rutas de inicio de sesión y registro en el `NavHost`, callbacks conectados y pila limpia al cerrar sesión (RF-03); prueba manual contra el backend local.

### T4.2 Validación
- **Qué**: `/sdd-validate` del Revisor y estado de la spec actualizado.
