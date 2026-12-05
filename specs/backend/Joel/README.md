# Specs de backend de Joel

Aquí van las specs de backend que trabaje Joel. Cada una en su carpeta `NNN-nombre/`, con `spec.md`, `plan.md` y `tasks.md`.

| Spec | Qué cubre | Estado |
| :--- | :--- | :--- |
| [`001-infraestructura-base/`](001-infraestructura-base/) | Base técnica del backend: configuración, base de datos, errores, validación, contraseñas, sesiones, autorización por rol, administrador inicial, `/health` y registro de peticiones (RNF-01, 03, 04, 05, 07 y 10; issue #58) | Validada y fusionada en `develop` (PR #64 y #65) |
| [`002-registro-e-inicio-de-sesion/`](002-registro-e-inicio-de-sesion/) | Registro de clientes, inicio y cierre de sesión y perfil: `/auth/register`, `/auth/login`, `/auth/logout` y `/me` (HU-01, HU-03; issues #12 y #14) | Validada; en revisión en el PR #67 |
| [`003-reserva-de-asientos/`](003-reserva-de-asientos/) | Mapa de asientos, reserva de 1 a 8 asientos durante 8 minutos sin ventas dobles, cancelación y liberación de las caducadas: `/showtimes/{id}/seats` y `/bookings` (HU-06, RF-07, RF-11, RNF-03; issues #17 y #22) | Validada; en revisión en el PR #68. Contrato fusionado (PR #66) |
| [`004-pago-de-la-reserva/`](004-pago-de-la-reserva/) | Pago simulado de una reserva vigente: una entrada por asiento con su QR firmado, pago repetido sin duplicados y `410` si caducó: `/bookings/{id}/payment` (HU-07, RF-08, RNF-03, RNF-05; issue #18) | Implementada y validada. Contrato en el PR #69 |
| [`005-recuperacion-de-contrasena/`](005-recuperacion-de-contrasena/) | Recuperación de contraseña por correo: la misma respuesta exista o no la cuenta, código de 30 minutos y un solo uso, contraseña nueva que cierra todas las sesiones, y envío por Gmail o al registro en desarrollo: `/auth/password-reset-requests` y `/auth/password-resets` (HU-12, RF-15, RNF-05; issue #51) | Implementada y validada |
| [`006-cuentas-de-trabajador/`](006-cuentas-de-trabajador/) | Cuentas de trabajador desde el panel: alta con correo de bienvenida para poner la primera contraseña, lista, consulta, modificación, baja (cierra sus sesiones) y reactivación, solo para el administrador: `/admin/workers` (HU-02, RF-16, CP-15; issue #13) | Implementada y validada |

Con la 006 termina la parte de backend de Joel según el reparto.
