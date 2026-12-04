# Plan 005: Recuperación de contraseña (backend)

> **Estado**: Aprobado en Gate 2 (2026-12-04). Pendiente de las tareas (Gate 3).  
> **Fecha**: 2026-12-04  
> **Spec**: [`spec.md`](spec.md) (aprobada en Gate 1) · **Issue**: #51  
> **Capa**: backend · **Persona**: Joel Morera Apaza  
> **Decisiones en las que se basa**: ADR-006, ADR-012, ADR-014, ADR-015, ADR-018, ADR-019, ADR-020, ADR-021 (`MEMORY.md`) y las specs 001 y 002

Todo lo de este plan está en `backend/`. No cambia el contrato, la app ni el panel.

---

## 1. Dependencias nuevas

- **Eclipse Angus Mail 2.0.5** (`org.eclipse.angus:angus-mail`): la implementación de referencia de Jakarta Mail, que fija el ADR-018. Trae la API `jakarta.mail` como dependencia. Es la última versión estable en Maven Central (la 2.1.0 aún es un *milestone*).

---

## 2. Estructura de paquetes

```
backend/src/main/kotlin/.../backend/
├── email/                          (nuevo)
│   ├── EmailSender.kt              interfaz send(EmailMessage) y EmailMessage(to, subject, body), sin datos en toString()
│   ├── SmtpEmailSender.kt          SMTP de Gmail con Angus Mail (ADR-018)
│   ├── LogEmailSender.kt           envío de desarrollo: escribe el correo en el registro (decisión 4)
│   └── EmailQueue.kt               cola acotada con una única tarea que procesa las peticiones en orden
├── auth/
│   ├── PasswordResetTokensTable.kt describe la tabla de V1
│   ├── PasswordResetRepository.kt  crear, invalidar y gastar códigos; cambiar la contraseña y cerrar sesiones
│   ├── PasswordResetService.kt     las dos operaciones de la spec
│   ├── PasswordResetEmail.kt       texto del correo y enlace (decisiones 1 y 5)
│   ├── PasswordResetRoutes.kt      las dos rutas, dentro de /auth
│   ├── AuthDtos.kt                 + PasswordResetRequest y PasswordReset (nombres del contrato)
│   └── AuthErrors.kt               + ResetLinkInvalidException (410)
├── config/AppConfig.kt             + EmailConfig (Gmail opcional) y PASSWORD_RESET_URL
└── Application.kt                  crea el EmailSender según la configuración y monta las rutas
```

Los códigos se generan con `SessionTokens` (32 bytes aleatorios en Base64 URL, 43 caracteres) y se guardan con su huella SHA-256, exactamente como las sesiones (ADR-014).

---

## 3. Diseño por requisito

### Pedir el correo (`POST /auth/password-reset-requests`)
1. `RequestValidation` comprueba el correo con las mismas reglas que el registro (formato y 254 caracteres); si falla, `400`.
2. La ruta mete el correo normalizado en la cola y responde **`202` al momento**, sin consultar nada. Así el tiempo de respuesta es el mismo exista o no la cuenta (RNF-05), y un fallo del correo nunca llega a la respuesta.
3. Una única tarea de fondo saca las peticiones de la cola, de una en una:
   - **Transacción**: busca una cuenta **activa** con ese correo, de cualquier rol, tenga o no contraseña (decisión 3). Si no hay, termina sin hacer nada. Si la hay, borra sus códigos sin usar (`DELETE … WHERE user_id = ? AND used_at IS NULL`, decisión 2) e inserta el nuevo con `expires_at = ahora + 30 min`, con la hora del `Clock`.
   - **Después del commit**, y sin ocupar una conexión del pool, compone el correo y lo envía. Si el envío falla, se escribe en el registro solo «no se pudo enviar el correo de recuperación» y el tipo de error, sin correo ni código.
4. Como la tarea procesa las peticiones en orden, dos peticiones seguidas de la misma cuenta nunca se cruzan.
5. La cola tiene un tamaño máximo (100). Si se llena, la petición se descarta y se avisa en el registro; la respuesta sigue siendo `202`. Evita que una avalancha de peticiones llene la memoria.
6. Al parar el servidor, la tarea se cancela y se espera a que termine la petición en curso, igual que la limpieza de reservas.

### Poner la contraseña nueva (`POST /auth/password-resets`)
1. `RequestValidation`: `token` no vacío y `newPassword` de 8 a 128 caracteres; si falla, `400` y el código no se gasta.
2. Se calcula el hash Argon2id de la contraseña **antes** de abrir la transacción (es trabajo de CPU, igual que en el registro).
3. **Una sola transacción**:
   - `SELECT user_id FROM password_reset_tokens WHERE token_hash = ? AND used_at IS NULL AND expires_at > ahora FOR UPDATE`. Si no hay fila → `410` (inventado, usado, sustituido o caducado; a partir de `expiresAt`, incluido, cuenta como caducado).
   - `UPDATE password_reset_tokens SET used_at = ahora` de ese código.
   - `UPDATE users SET password_hash = ?, updated_at = ahora WHERE id = ? AND is_active`. Si no cambia ninguna fila (cuenta de baja) → `410`, y la excepción deshace también el paso anterior.
   - `DELETE FROM sessions WHERE user_id = ?`: se cierran todas las sesiones (ADR-021).
4. Respuesta `204` sin cuerpo.

**Concurrencia (escenario 9)**: el `FOR UPDATE` hace esperar a la segunda petición con el mismo código; cuando la primera confirma, PostgreSQL vuelve a evaluar la condición, ve `used_at` ya puesto y no devuelve fila → `410`. Orden de bloqueo: `password_reset_tokens` → `users` → `sessions`. Nada de lo que hay hoy bloquea en otro orden; la baja de trabajadores (HU-02) tendrá que respetarlo.

### Correo (decisiones 1, 4 y 5)
- **Enlace**: `PASSWORD_RESET_URL` + `?token=<código>` (o `&token=` si la dirección ya lleva `?`). El código es Base64 URL, así que no hay que escaparlo.
- **Texto**: en español, texto plano en UTF-8, con el asunto «Restablece tu contraseña de Cartelera de Cine», el nombre del usuario, el enlace, el código, la caducidad de 30 minutos y «Si no has pedido este cambio, ignora este correo: tu contraseña no cambia».
- **`SmtpEmailSender`**: `smtp.gmail.com:587` con STARTTLS obligatorio y autenticación, tiempos máximos de conexión, lectura y escritura de 10 s, y el envío en `Dispatchers.IO`. El remitente es la propia cuenta de Gmail.
- **`LogEmailSender`**: escribe el destinatario, el asunto y el cuerpo en el registro con el prefijo `[correo de desarrollo]`.

### Configuración
| Variable | Obligatoria | Uso |
|---|---|---|
| `PASSWORD_RESET_URL` | Sí | Dirección base del enlace; tiene que ser una URI con esquema. Sin ella el servidor no arranca |
| `GMAIL_ADDRESS` | No | Cuenta de Gmail que envía los correos |
| `GMAIL_APP_PASSWORD` | No | Su contraseña de aplicación (ADR-018) |

- Con las dos variables de Gmail → `SmtpEmailSender`. Sin ninguna → `LogEmailSender` y un aviso al arrancar: «Correo sin configurar: los correos solo se escriben en el registro. Nunca en producción.» Con solo una → el servidor no arranca y dice cuál falta, sin escribir su valor.
- `toString()` de la configuración no muestra la contraseña de aplicación (RNF-10).
- `.env.example` lleva un `PASSWORD_RESET_URL` ficticio y las dos de Gmail comentadas, con una nota de cómo crear la contraseña de aplicación.

### Respuestas y errores
- `202` y `204` sin cuerpo.
- `ResetLinkInvalidException`: `410` `/problems/reset-link-invalid`, «The reset link has expired or was already used».
- `toString()` de los DTO y de `EmailMessage` no muestra el correo, el código ni la contraseña.

---

## 4. Tests (arnés de la spec, sección 6)

`testApp { }` recibe un `RecordingEmailSender` que guarda los correos y permite esperar al siguiente. Como la cola procesa en orden, para comprobar que **no** se envía nada (escenario 2) se pide después el correo de una cuenta que sí existe y se comprueba que es el único que llega.

| Clase | Escenarios |
|---|---|
| `PasswordResetRequestTest` | 1, 2 (las dos respuestas son idénticas), 7 (correo mal formado), 8 (petición de una cuenta de baja), 10 (dos correos: solo sirve el último), 11 (trabajador sin contraseña) |
| `PasswordResetTest` | 3 (contraseña nueva, la anterior da `401` y las dos sesiones también), 4, 5 (y el instante exacto de `expiresAt`), 6, 7 (contraseña corta o sin código; el código sigue sirviendo), 8 (código anterior a la baja) |
| `ConcurrentPasswordResetTest` | 9: dos cambios a la vez con el mismo código, en varias rondas → un `204`, un `410` y la contraseña es la del `204` |
| `PasswordResetLogTest` | 12: captura todo el registro durante la petición y el cambio y comprueba que no están el código, la contraseña ni el correo |
| `PasswordResetEmailTest` (unitario) | El enlace con `?` y con `&`, y que el texto lleva el nombre, el enlace, el código y los 30 minutos |
| `SmtpEmailSenderTest` (unitario) | El mensaje que se construye: remitente, destinatario, asunto y cuerpo en UTF-8; sin conectarse a Gmail |
| `AppConfigTest` | `PASSWORD_RESET_URL` ausente o sin esquema; solo una variable de Gmail; `toString()` sin la contraseña de aplicación |

El envío real por Gmail no se prueba en los tests automáticos: se comprueba a mano en la T4.1 con una cuenta del proyecto, cuyas credenciales pone el usuario en su `.env`.

---

## 5. Cambios en el contrato

Ninguno. Las dos rutas, sus cuerpos y sus respuestas (`202`, `204`, `400`, `410`) ya están en `docs/spec/openapi.yaml`.

## 6. Base de datos

No hay migración nueva. La V1 ya tiene `password_reset_tokens` (huella como clave primaria, `user_id` con `ON DELETE CASCADE`, `expires_at` y `used_at`) y su índice por `user_id`, que usa el borrado de los códigos anteriores.

---

## 7. Riesgos y cómo se mitigan

| Riesgo | Mitigación |
|---|---|
| Descubrir qué correos están registrados por la respuesta o por su tiempo | Respuesta `202` idéntica y al momento; todo el trabajo va en la cola. Lo comprueba el escenario 2 |
| El código o la contraseña de Gmail acaban en el registro o en el repositorio | Solo se guarda la huella del código; `toString()` sin datos; credenciales solo del entorno y `.env.example` ficticio. Lo comprueban el escenario 12 y `AppConfigTest` |
| Un código usado dos veces a la vez | `FOR UPDATE` sobre el código y `used_at` comprobado después del bloqueo. Lo comprueba el escenario 9 |
| Gmail lento o caído bloquea el servidor | El envío va fuera de la transacción, en la cola, con tiempos máximos de 10 s; la respuesta nunca lo espera |
| Una avalancha de peticiones llena la memoria | Cola de tamaño máximo; lo que no cabe se descarta y se avisa en el registro |
| Gmail limita los envíos o marca los correos como spam | Es una cuenta de pruebas con pocos envíos; si pasa, se ve en la T4.1 y se anota como limitación |
| El `LogEmailSender` se queda activo fuera de local | Aviso claro al arrancar; el despliegue (por decidir) tendrá que configurar Gmail |
