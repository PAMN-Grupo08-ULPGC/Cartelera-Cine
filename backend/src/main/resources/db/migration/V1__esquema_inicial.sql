-- V1: esquema inicial de Cartelera de Cine (ADR-013, ADR-016, ADR-021)

-- Usuarios y autenticación ---------------------------------------------------

CREATE TABLE users (
    id            uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    name          varchar(100) NOT NULL,
    email         varchar(254) NOT NULL UNIQUE,
    password_hash text,          -- nulo hasta que el trabajador pone su primera contraseña
    role          text         NOT NULL CHECK (role IN ('CUSTOMER', 'WORKER', 'ADMIN')),
    is_active     boolean      NOT NULL DEFAULT true,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    updated_at    timestamptz  NOT NULL DEFAULT now(),
    CHECK (email = lower(email)),
    CHECK (role = 'WORKER' OR password_hash IS NOT NULL)
);

CREATE TABLE sessions (
    token_hash char(64)    PRIMARY KEY,   -- SHA-256 del token en hexadecimal (ADR-014)
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL
);
CREATE INDEX idx_sessions_user_id ON sessions (user_id);

CREATE TABLE password_reset_tokens (
    token_hash char(64)    PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    used_at    timestamptz   -- nulo mientras no se ha usado (un solo uso, RF-15)
);
CREATE INDEX idx_password_reset_tokens_user_id ON password_reset_tokens (user_id);

-- Catálogo: cines, salas, asientos, películas y sesiones ---------------------

CREATE TABLE cinemas (
    id        uuid             PRIMARY KEY DEFAULT gen_random_uuid(),
    name      varchar(100)     NOT NULL,
    address   varchar(200)     NOT NULL,
    latitude  double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    time_zone text             NOT NULL DEFAULT 'Atlantic/Canary'  -- el día del aforo es el local (RF-14)
);

CREATE TABLE halls (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    cinema_id    uuid        NOT NULL REFERENCES cinemas (id),
    name         varchar(50) NOT NULL,
    grid_rows    integer     NOT NULL CHECK (grid_rows > 0),
    grid_columns integer     NOT NULL CHECK (grid_columns > 0),
    UNIQUE (cinema_id, name)
);

CREATE TABLE seats (
    id          uuid       PRIMARY KEY DEFAULT gen_random_uuid(),
    hall_id     uuid       NOT NULL REFERENCES halls (id),
    row_label   varchar(3) NOT NULL,
    number      integer    NOT NULL CHECK (number > 0),
    grid_row    integer    NOT NULL CHECK (grid_row > 0),
    grid_column integer    NOT NULL CHECK (grid_column > 0),
    UNIQUE (hall_id, row_label, number),
    UNIQUE (hall_id, grid_row, grid_column)
);

CREATE TABLE movies (
    id               uuid         PRIMARY KEY DEFAULT gen_random_uuid(),
    title            varchar(200) NOT NULL,
    genre            varchar(50)  NOT NULL,
    duration_minutes integer      NOT NULL CHECK (duration_minutes > 0),
    age_rating       varchar(10)  NOT NULL,
    poster_url       text         NOT NULL,
    synopsis         text         NOT NULL
);

CREATE TABLE showtimes (
    id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    movie_id    uuid        NOT NULL REFERENCES movies (id),
    hall_id     uuid        NOT NULL REFERENCES halls (id),
    starts_at   timestamptz NOT NULL,
    price_cents integer     NOT NULL CHECK (price_cents >= 0),
    UNIQUE (hall_id, starts_at)
);
CREATE INDEX idx_showtimes_movie_id_starts_at ON showtimes (movie_id, starts_at);

-- Reservas, compras y entradas (ADR-016) -------------------------------------

CREATE TABLE bookings (
    id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id uuid        NOT NULL REFERENCES users (id),
    showtime_id uuid        NOT NULL REFERENCES showtimes (id),
    status      text        NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN ('PENDING', 'PAID', 'CANCELLED', 'EXPIRED')),
    total_cents integer     NOT NULL CHECK (total_cents >= 0),
    created_at  timestamptz NOT NULL DEFAULT now(),
    expires_at  timestamptz NOT NULL,   -- fin de los 8 minutos para pagar (RF-07)
    paid_at     timestamptz,            -- una compra es una reserva PAID (ADR-021)
    CHECK ((status = 'PAID') = (paid_at IS NOT NULL))
);
-- Como máximo una reserva sin pagar por cliente, aunque pida dos a la vez
CREATE UNIQUE INDEX uq_bookings_one_pending_per_customer
    ON bookings (customer_id) WHERE status = 'PENDING';
-- Historial de compras del cliente (RF-09)
CREATE INDEX idx_bookings_customer_id_paid_at ON bookings (customer_id, paid_at);
-- Reservas sin pagar que la tarea periódica revisa para darlas por caducadas (RF-11)
CREATE INDEX idx_bookings_pending_expires_at ON bookings (expires_at) WHERE status = 'PENDING';

-- Asientos de reservas vivas: la clave primaria impide vender un asiento dos veces
CREATE TABLE booking_seats (
    showtime_id uuid NOT NULL REFERENCES showtimes (id),
    seat_id     uuid NOT NULL REFERENCES seats (id),
    booking_id  uuid NOT NULL REFERENCES bookings (id),
    PRIMARY KEY (showtime_id, seat_id)
);
CREATE INDEX idx_booking_seats_booking_id ON booking_seats (booking_id);

CREATE TABLE tickets (
    id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id   uuid        NOT NULL REFERENCES bookings (id),
    showtime_id  uuid        NOT NULL,
    seat_id      uuid        NOT NULL,
    used_at      timestamptz,          -- nulo hasta que un trabajador la valida (RF-10)
    validated_by uuid        REFERENCES users (id),
    UNIQUE (showtime_id, seat_id),
    FOREIGN KEY (showtime_id, seat_id) REFERENCES booking_seats (showtime_id, seat_id),
    CHECK ((used_at IS NULL) = (validated_by IS NULL))
);
CREATE INDEX idx_tickets_booking_id ON tickets (booking_id);
