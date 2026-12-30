-- Virtual display label for forms: prefix from building_type + core name.
-- Safe to re-run. VIRTUAL = computed on read, not stored.

ALTER TABLE building
    ADD COLUMN IF NOT EXISTS display_name VARCHAR(280)
        GENERATED ALWAYS AS (
            CASE building_type
                WHEN 'PROJECT' THEN CONCAT('KĐT ', name)
                WHEN 'COMPLEX' THEN CONCAT('Chung cư ', name)
                WHEN 'BUILDING' THEN CONCAT('Toà ', name)
                WHEN 'BLOCK' THEN CONCAT('Khối ', name)
                WHEN 'UNIT_BLOCK' THEN CONCAT('Đơn nguyên ', name)
                ELSE name
            END
        ) VIRTUAL;
