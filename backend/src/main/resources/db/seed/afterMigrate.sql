-- Datos de prueba (INF-10). Flyway lo ejecuta tras cada migración, solo si SEED_DATA_ENABLED=true.
-- Es idempotente: UUID fijos y ON CONFLICT DO NOTHING, así que se puede ejecutar en cada arranque.

-- Cuentas de prueba (dominio .test, reservado: nunca es un correo real).
-- Contraseñas en .env.example; PasswordHasherTest comprueba que coinciden con estos hashes
INSERT INTO users (id, name, email, password_hash, role) VALUES
  ('e0000000-0000-0000-0000-000000000001', 'Cliente de Prueba', 'cliente@cartelera.test',
   '$argon2id$v=19$m=19456,t=2,p=1$Arfk7uz5H4zK0gznTmJuEw$0wKQPoUGikTe5MEVHnuCxnekCcGZ4RoLqJ8XVvmCM/4', 'CUSTOMER'),
  ('e0000000-0000-0000-0000-000000000002', 'Trabajador de Prueba', 'trabajador@cartelera.test',
   '$argon2id$v=19$m=19456,t=2,p=1$XPTQZZzFRok12OkiiJItTA$YCJXweSiAQ6MlOisamohbX7e04EumLt1w6pjcjMtp+Q', 'WORKER')
ON CONFLICT DO NOTHING;

-- Cines reales de Las Palmas de Gran Canaria (dirección pública; coordenadas de OpenStreetMap)
INSERT INTO cinemas (id, name, address, latitude, longitude) VALUES
  ('c0000000-0000-0000-0000-000000000001', 'OCINE Premium 7 Palmas',
   'Av. Pintor Felo Monzón, 44, 35019 Las Palmas de Gran Canaria', 28.0975186, -15.4558536),
  ('c0000000-0000-0000-0000-000000000002', 'Yelmo Cines Las Arenas',
   'Calle Pavía, 12, 35010 Las Palmas de Gran Canaria', 28.1282526, -15.4485466),
  ('c0000000-0000-0000-0000-000000000003', 'Yelmo Cines Premium Alisios',
   'Calle Hermanos Domínguez Santana, 35018 Las Palmas de Gran Canaria', 28.0949980, -15.4753110)
ON CONFLICT (id) DO NOTHING;

-- Dos salas por cine. Columnas de la cuadrícula = asientos por fila + 1 (el pasillo central)
INSERT INTO halls (id, cinema_id, name, grid_rows, grid_columns) VALUES
  ('a0000000-0000-0000-0000-000000000011', 'c0000000-0000-0000-0000-000000000001', 'Sala 1', 8, 13),
  ('a0000000-0000-0000-0000-000000000012', 'c0000000-0000-0000-0000-000000000001', 'Sala 2', 10, 15),
  ('a0000000-0000-0000-0000-000000000021', 'c0000000-0000-0000-0000-000000000002', 'Sala 1', 8, 13),
  ('a0000000-0000-0000-0000-000000000022', 'c0000000-0000-0000-0000-000000000002', 'Sala 2', 10, 15),
  ('a0000000-0000-0000-0000-000000000031', 'c0000000-0000-0000-0000-000000000003', 'Sala 1', 8, 13),
  ('a0000000-0000-0000-0000-000000000032', 'c0000000-0000-0000-0000-000000000003', 'Sala 2', 10, 15)
ON CONFLICT (id) DO NOTHING;

-- Asientos: filas A, B, C...; numerados de izquierda a derecha, saltando la columna del pasillo
INSERT INTO seats (hall_id, row_label, number, grid_row, grid_column)
SELECT h.id, chr(64 + r), n, r, n + CASE WHEN n > (h.grid_columns - 1) / 2 THEN 1 ELSE 0 END
FROM halls h
CROSS JOIN LATERAL generate_series(1, h.grid_rows) AS r
CROSS JOIN LATERAL generate_series(1, h.grid_columns - 1) AS n
WHERE h.cinema_id IN ('c0000000-0000-0000-0000-000000000001',
                      'c0000000-0000-0000-0000-000000000002',
                      'c0000000-0000-0000-0000-000000000003')
ON CONFLICT (hall_id, row_label, number) DO NOTHING;

-- Películas: título real, sinopsis propia y cartel oficial enlazado desde TMDB (themoviedb.org).
-- Solo se guarda el enlace: las imágenes no están en el repositorio. Si no cargan, la app pinta un cartel de color.
-- (*) Duración aproximada: no figuraba en los datos recogidos. Edades orientativas: revisar.
INSERT INTO movies (id, title, genre, duration_minutes, age_rating, poster_url, synopsis) VALUES
  ('f0000000-0000-0000-0000-000000000001', 'Vengadores: Doomsday', 'Ciencia ficción', 150, '12',  -- (*)
   'https://image.tmdb.org/t/p/w500/7bQczUMnjz8iwxNP9YrmLkfI8od.jpg',
   'Los Vengadores y otros héroes unen fuerzas frente a Doctor Doom, una amenaza para varios universos.'),
  ('f0000000-0000-0000-0000-000000000002', 'Dune: Parte Tres', 'Aventuras', 165, '12',          -- (*)
   'https://image.tmdb.org/t/p/w500/uj4EuGmFNAc4CHBVEtRZ04MXzka.jpg',
   'Años después de llegar al poder, Paul Atreides gobierna un imperio que empieza a escapársele de las manos.'),
  ('f0000000-0000-0000-0000-000000000003', 'Los juegos del hambre: Amanecer en la cosecha', 'Acción', 140, '12', -- (*)
   'https://image.tmdb.org/t/p/w500/jIsgnEnvk6JWNkzUBi4pCtXhh5t.jpg',
   'En los quincuagésimos Juegos del Hambre, el joven Haymitch Abernathy tiene que sobrevivir a la arena.'),
  ('f0000000-0000-0000-0000-000000000004', 'Street Fighter', 'Acción', 119, '12',
   'https://image.tmdb.org/t/p/w500/2kdEEUkbkJe08kTDMCUbBrZ71Aw.jpg',
   'Luchadores de todo el mundo se enfrentan en un torneo donde está en juego mucho más que un título.'),
  ('f0000000-0000-0000-0000-000000000005', 'Cars (20 Aniversario)', 'Animación', 117, 'TP',
   'https://image.tmdb.org/t/p/w500/hcQFxfTrkC00hAk9Jwz38wuxNV6.jpg',
   'Rayo McQueen, perdido en un pueblo de la Ruta 66, descubre que ganar carreras no lo es todo.'),
  ('f0000000-0000-0000-0000-000000000006', 'Sentido y sensibilidad', 'Drama', 131, '7',
   'https://image.tmdb.org/t/p/w500/9BvQHFAQ3BhKk5NSYxtYSMn5lrb.jpg',
   'Dos hermanas de carácter opuesto afrontan el amor y los apuros económicos en la Inglaterra del siglo XIX.')
ON CONFLICT (id) DO UPDATE SET poster_url = EXCLUDED.poster_url;  -- corrige el cartel en bases ya creadas

-- Sesiones de hoy y de los 7 días siguientes, a las 16:00, 19:00 y 22:00 en la hora local de cada cine
-- (más la de mediodía de la Sala 1, abajo).
-- En cada arranque se añaden los días que falten, así que en local siempre hay sesiones futuras.
-- La película rota según la sala, la franja y el día. 3 horas entre franjas > 165 min de la más larga.
WITH seed_halls (hall_id, hall_number) AS (VALUES
       ('a0000000-0000-0000-0000-000000000011'::uuid, 1), ('a0000000-0000-0000-0000-000000000012'::uuid, 2),
       ('a0000000-0000-0000-0000-000000000021'::uuid, 3), ('a0000000-0000-0000-0000-000000000022'::uuid, 4),
       ('a0000000-0000-0000-0000-000000000031'::uuid, 5), ('a0000000-0000-0000-0000-000000000032'::uuid, 6)),
     seed_movies (ids) AS (SELECT ARRAY[
       'f0000000-0000-0000-0000-000000000001', 'f0000000-0000-0000-0000-000000000002',
       'f0000000-0000-0000-0000-000000000003', 'f0000000-0000-0000-0000-000000000004',
       'f0000000-0000-0000-0000-000000000005', 'f0000000-0000-0000-0000-000000000006']::uuid[]),
     time_slots (slot, local_time) AS (VALUES (1, time '16:00'), (2, time '19:00'), (3, time '22:00'))
INSERT INTO showtimes (movie_id, hall_id, starts_at, price_cents)
SELECT (SELECT ids FROM seed_movies)[1 + (sh.hall_number + ts.slot + day) % 6],
       sh.hall_id,
       (((now() AT TIME ZONE c.time_zone)::date + day) + ts.local_time) AT TIME ZONE c.time_zone,
       750
FROM seed_halls sh
JOIN halls h ON h.id = sh.hall_id
JOIN cinemas c ON c.id = h.cinema_id
CROSS JOIN time_slots ts
CROSS JOIN generate_series(0, 7) AS day
ON CONFLICT (hall_id, starts_at) DO NOTHING;

-- Sesión de mediodía: Cars, la película más corta (117 min), a las 14:00 en la Sala 1 de cada cine.
-- Termina antes de la sesión de las 16:00 de la misma sala. Sirve para enseñar la validación del QR
-- en una demo a mediodía: se puede comprar hasta las 14:00 y validar desde las 13:30.
INSERT INTO showtimes (movie_id, hall_id, starts_at, price_cents)
SELECT 'f0000000-0000-0000-0000-000000000005'::uuid,
       h.id,
       (((now() AT TIME ZONE c.time_zone)::date + day) + time '14:00') AT TIME ZONE c.time_zone,
       750
FROM halls h
JOIN cinemas c ON c.id = h.cinema_id
CROSS JOIN generate_series(0, 7) AS day
WHERE h.id IN ('a0000000-0000-0000-0000-000000000011', 'a0000000-0000-0000-0000-000000000021',
               'a0000000-0000-0000-0000-000000000031')
ON CONFLICT (hall_id, starts_at) DO NOTHING;
