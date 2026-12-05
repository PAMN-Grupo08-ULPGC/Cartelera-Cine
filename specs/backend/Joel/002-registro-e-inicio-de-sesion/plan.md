# Plan 002: Registro, inicio y cierre de sesión (backend)

> **Estado**: Aprobado en Gate 2 (2026-12-03). Tareas aprobadas en Gate 3 (2026-12-03); implementado y validado (2026-12-03).  
> **Fecha**: 2026-12-03  
> **Spec**: [`spec.md`](spec.md) (aprobada en Gate 1) · **Issues**: #12 y #14  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-010, ADR-012, ADR-014, ADR-015, ADR-020 (`MEMORY.md`) y la spec 001

Todo lo de este plan está en `backend/`. No toca la app ni el panel. Se apoya en lo que ya hizo la spec 001: `SessionRepository`, `PasswordHasher`, `authorizedFor`, `Validatable` y el formato de errores.

---

## 1. Dependencias nuevas

Ninguna. Todo se hace con lo que ya está en el proyecto.

---

## 2. Estructura de paquetes

Todo va en el paquete `auth/`, que ya existe. Archivos nuevos (✚) y modificados (✎):

```
src/main/kotlin/.../backend/
├── Application.kt               ✎ crea UserRepository y AuthService y monta authRoutes
├── errors/Validation.kt         ✎ reglas nuevas: minLength, notBlank y email
└── auth/
    ├── AuthDtos.kt              ✚ RegisterRequest, LoginRequest, AuthSession y UserResponse
    ├── UserRepository.kt        ✚ crear cliente, buscar por correo y por id
    ├── AuthService.kt           ✚ lógica de registro e inicio de sesión
    ├── AuthErrors.kt            ✚ InvalidCredentialsException y EmailAlreadyRegisteredException
    ├── AuthRoutes.kt            ✚ /auth/register, /auth/login, /auth/logout y /me
    ├── SessionRepository.kt     ✎ delete(huella) y creación dentro de una transacción ya abierta
    └── Authentication.kt        ✎ UserPrincipal guarda la huella del token de la petición
```

Siguiendo el ADR-020, `configureApplication` crea `UserRepository(database)` y `AuthService(database, users, sessions)` y se los pasa a `authRoutes(...)`.

---

## 3. Diseño por requisito

### DTO y validación (`AuthDtos.kt`, `Validation.kt`)
- `RegisterRequest(name, email, password)` y `LoginRequest(email, password)` son `@Serializable` con los nombres del contrato. Como el JSON es estricto (spec 001), un campo `role` en el registro da `400` sin código adicional (escenario 4).
- `RegisterRequest` implementa `Validatable` y valida los valores ya normalizados (correo recortado y en minúsculas, nombre recortado):
  - `name`: `notBlank` y `maxLength(100)`;
  - `email`: `email` (formato) y `maxLength(254)`;
  - `password`: `minLength(8)` y `maxLength(128)`, sin recortar.
- `LoginRequest` no implementa `Validatable`: si falta un campo, ya da `400` por la deserialización (spec 001, INF-05). Un correo con formato incorrecto simplemente no existe y da `401`.
- Reglas nuevas en `FieldRules`, con el mismo estilo que `maxLength`:
  - `minLength(field, value, min)`;
  - `notBlank(field, value)`;
  - `email(field, value)`: una arroba, texto a los dos lados, un punto en el dominio y sin espacios (`^[^\s@]+@[^\s@]+\.[^\s@]+$`). Es deliberadamente sencilla: comprobar de verdad un correo exige enviarle algo, y eso queda fuera de alcance.
- Normalización en un solo sitio: `fun normalizeEmail(email) = email.trim().lowercase()`. La usan el registro, el inicio de sesión y, más adelante, la recuperación de contraseña. El esquema ya obliga a guardar los correos en minúsculas (`CHECK (email = lower(email))`).
- Respuestas: `AuthSession(token, user)` y `UserResponse(id, name, email, role)`. `UserResponse` no tiene ningún campo de contraseña, así que no se puede filtrar por error.

### RF-01 · Registro (`AuthService.register`)
1. Calcula el hash de la contraseña **antes** de abrir la transacción: Argon2id tarda decenas de milisegundos y no debe tener una conexión del pool ocupada mientras tanto. Se calcula en `Dispatchers.Default`, porque es trabajo de CPU, no de espera (RNF-02).
2. En una sola transacción: inserta el usuario con rol `CUSTOMER` y crea su sesión. Si algo falla, no queda una cuenta sin sesión ni una sesión sin cuenta.
3. No se comprueba antes si el correo existe: se inserta directamente con `INSERT … ON CONFLICT DO NOTHING`. Si el `UNIQUE (email)` impide la fila, se insertan 0 filas y se lanza `EmailAlreadyRegisteredException`. No se captura el error `23505` de PostgreSQL porque Exposed reintenta las transacciones que fallan con una excepción SQL (cambio aprobado en T2.3). Así, dos registros simultáneos con el mismo correo dan un `201` y un `409`, nunca un `500` (escenario 11, RNF-03). Comprobar primero y después insertar dejaría un hueco entre las dos operaciones.
4. Responde `201` con `AuthSession`.

`EmailAlreadyRegisteredException` es una `ApiException` con `409`, `type` `/problems/email-already-registered` y `errors = [FieldError("email", …)]`, como pide el contrato, para que la app marque el campo.

### RF-02 · Inicio de sesión (`AuthService.login`)
1. Busca por correo normalizado el id, el rol, el hash y si la cuenta está activa.
2. Verifica **siempre** una contraseña con Argon2id:
   - si la cuenta existe y tiene hash → contra su hash;
   - si no existe o no tiene hash (trabajador sin contraseña) → contra un hash ficticio, calculado una vez al arrancar con los mismos parámetros.

   Así, el tiempo de respuesta no revela si el correo está registrado (decisión 3 de la clarificación).
3. Solo si la contraseña coincide **y** la cuenta está activa crea la sesión y responde `200`. En cualquier otro caso lanza `InvalidCredentialsException` (`401`, `/problems/invalid-credentials`), siempre con el mismo título y sin `detail` (escenarios 6 y 7).

### RF-03 · Cierre de sesión
- `UserPrincipal` pasa a llevar también la huella (SHA-256) del token con el que llegó la petición. El proveedor Bearer ya la calcula para buscar la sesión, así que no cuesta nada más.
- `POST /auth/logout`, dentro de `authorizedFor(CUSTOMER, WORKER, ADMIN)`, borra solo la fila de `sessions` con esa huella y responde `204`. Las demás sesiones del usuario siguen (escenario 9).
- Sin token, con un token que no existe o con uno ya cerrado, `authorizedFor` responde `401` antes de llegar a la ruta (escenario 10).

### Perfil (`GET /me`)
Dentro de `authorizedFor(CUSTOMER, WORKER, ADMIN)`: busca el usuario por el id del `UserPrincipal` y responde `UserResponse`. Si la cuenta se borrara justo entre la autenticación y la consulta, responde `401`.

### Registro de peticiones
No cambia: `CallLogging` ya solo registra método, ruta, estado y duración (spec 001, INF-12). Los mensajes de error nuevos no incluyen el correo.

---

## 4. Tests (arnés de la spec, sección 6)

Con `testApp { }` contra PostgreSQL real y correos únicos por test, como en la spec 001.

| Clase | Escenarios |
|---|---|
| `RegisterTest` | 1, 2, 3, 4 y 11 (este último lanza los dos registros a la vez con `async`); casos límite de longitudes, espacios y mayúsculas; la contraseña guardada no es la enviada |
| `LoginTest` | 5, 6 y 7; correo con mayúsculas y espacios; tiempo con correo inexistente parecido al de contraseña incorrecta |
| `LogoutTest` | 9 y 10; cerrar dos veces |
| `MeTest` | 8 |
| `FieldRulesTest` | unitario: `minLength`, `notBlank` y `email` |

- **Tiempo de respuesta**: el test compara la media de varios intentos con un margen amplio (el correo inexistente tarda al menos la mitad que la contraseña incorrecta). Sin el hash ficticio, la diferencia sería de decenas de milisegundos frente a uno, así que el test detecta el fallo sin ser frágil.
- **Escenario 7**: el test crea con una consulta directa un trabajador dado de baja y otro sin contraseña, porque el alta de trabajadores (HU-02) aún no existe.

---

## 5. Cambios en el contrato (`docs/spec/openapi.yaml`)

Ninguno. Las cuatro rutas, sus esquemas y los `type` `invalid-credentials` y `email-already-registered` ya están en la versión 1.1.0. El límite de 254 caracteres del correo no se añade: es el máximo de una dirección de correo, así que un correo más largo ya incumple `format: email`.

## 6. Base de datos

No hay migración nueva. La V1 ya tiene `users` (con `UNIQUE (email)` y el correo en minúsculas) y `sessions` tal como los necesita esta spec.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Muchos inicios de sesión a la vez saturan la CPU con Argon2id | Los parámetros son los mínimos de OWASP (19 MiB, 2 iteraciones). Si la prueba de carga de RNF-04 lo muestra, se limita el número de hash simultáneos |
| El test de tiempo falla de forma intermitente en la CI | Margen amplio y media de varios intentos; si aun así falla, se sustituye por un test que cuente las verificaciones |
| La detección del correo repetido depende de `ON CONFLICT DO NOTHING` | Es estándar en PostgreSQL y el escenario 11 lo comprueba contra PostgreSQL real |
