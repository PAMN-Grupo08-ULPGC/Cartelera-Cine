-- =============================================================================
-- ESQUEMA GLOBAL RELACIONAL DE BASE DE DATOS
-- Proyecto: [NOMBRE_DEL_PROYECTO]
-- =============================================================================

-- Extensiones comunes (descomentar según motor y necesidades)
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Convención: Nombres de tablas en plural minúscula (snake_case).
-- Toda tabla debe contar con id primario y marcas temporales de auditoría.

-- Ejemplo de tabla base:
-- CREATE TABLE IF NOT EXISTS items (
--     id BIGSERIAL PRIMARY KEY,
--     name VARCHAR(100) NOT NULL,
--     is_active BOOLEAN NOT NULL DEFAULT TRUE,
--     created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
--     updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
-- );

-- CREATE INDEX IF NOT EXISTS idx_items_created_at ON items (created_at DESC);
