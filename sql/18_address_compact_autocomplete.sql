-- Compact address/component search keys so NguyễnTrãi matches Nguyễn Trãi.
-- Accent-sensitive, case-insensitive. Safe to re-run. Does not rewrite stored text.

ALTER TABLE address
    ADD COLUMN IF NOT EXISTS normalized_address_compact_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(normalized_address, ' ', '')) VIRTUAL;

ALTER TABLE address_alias
    ADD COLUMN IF NOT EXISTS alias_raw_compact_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(alias_raw, ' ', '')) VIRTUAL;

ALTER TABLE address_component
    ADD COLUMN IF NOT EXISTS text_compact_as_ci VARCHAR(500)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(text, ' ', '')) VIRTUAL,
    ADD COLUMN IF NOT EXISTS value_compact_as_ci VARCHAR(255)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(value, ' ', '')) VIRTUAL;

CREATE INDEX IF NOT EXISTS idx_address_normalized_address_compact_as_ci
    ON address (normalized_address_compact_as_ci);
CREATE INDEX IF NOT EXISTS idx_address_alias_raw_compact_as_ci
    ON address_alias (alias_raw_compact_as_ci);
CREATE INDEX IF NOT EXISTS idx_address_component_type_text_compact
    ON address_component (component_type, text_compact_as_ci);
CREATE INDEX IF NOT EXISTS idx_address_component_type_value_compact
    ON address_component (component_type, value_compact_as_ci);
