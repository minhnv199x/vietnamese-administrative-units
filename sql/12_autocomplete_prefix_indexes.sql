-- Prefix indexes for address autocomplete.
-- Generated as_ci columns keep accent-sensitive, case-insensitive LIKE 'q%'.
-- Safe to re-run on MariaDB.

ALTER TABLE address
    ADD COLUMN IF NOT EXISTS raw_address_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (raw_address) VIRTUAL,
    ADD COLUMN IF NOT EXISTS normalized_address_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (normalized_address) VIRTUAL;

ALTER TABLE address_alias
    ADD COLUMN IF NOT EXISTS alias_raw_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (alias_raw) VIRTUAL;

ALTER TABLE building
    ADD COLUMN IF NOT EXISTS name_as_ci VARCHAR(255)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (name) VIRTUAL,
    ADD COLUMN IF NOT EXISTS display_name_as_ci VARCHAR(280)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (display_name) VIRTUAL;

ALTER TABLE building_alias
    ADD COLUMN IF NOT EXISTS alias_raw_as_ci VARCHAR(255)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (alias_raw) VIRTUAL;

CREATE INDEX IF NOT EXISTS idx_address_raw_address_as_ci ON address (raw_address_as_ci);
CREATE INDEX IF NOT EXISTS idx_address_normalized_address_as_ci ON address (normalized_address_as_ci);
CREATE INDEX IF NOT EXISTS idx_address_alias_raw_as_ci ON address_alias (alias_raw_as_ci);
CREATE INDEX IF NOT EXISTS idx_building_name_as_ci ON building (name_as_ci);
CREATE INDEX IF NOT EXISTS idx_building_display_name_as_ci ON building (display_name_as_ci);
CREATE INDEX IF NOT EXISTS idx_building_alias_raw_as_ci ON building_alias (alias_raw_as_ci);
