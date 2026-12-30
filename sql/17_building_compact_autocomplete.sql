-- Compact building search keys so Gemek2 matches Gemek 2 / Toà Gemek 2.
-- Accent-sensitive, case-insensitive. Safe to re-run.

ALTER TABLE building
    ADD COLUMN IF NOT EXISTS name_compact_as_ci VARCHAR(255)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(name, ' ', '')) VIRTUAL,
    ADD COLUMN IF NOT EXISTS display_name_compact_as_ci VARCHAR(280)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(display_name, ' ', '')) VIRTUAL;

ALTER TABLE building_alias
    ADD COLUMN IF NOT EXISTS alias_raw_compact_as_ci VARCHAR(255)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (REPLACE(alias_raw, ' ', '')) VIRTUAL;

CREATE INDEX IF NOT EXISTS idx_building_name_compact_as_ci ON building (name_compact_as_ci);
CREATE INDEX IF NOT EXISTS idx_building_display_name_compact_as_ci ON building (display_name_compact_as_ci);
CREATE INDEX IF NOT EXISTS idx_building_alias_raw_compact_as_ci ON building_alias (alias_raw_compact_as_ci);
