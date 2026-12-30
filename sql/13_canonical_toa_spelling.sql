-- Canonical tone placement for address component labels.
-- BUILDING display_name: Tòa → Toà
-- Stored normalized_address: Tòa / Nhà văn hóa / Ủy ban → Toà / Nhà văn hoá / Uỷ ban
-- Recompute normalized_hash after rewriting normalized_address.
-- Safe to re-run.

ALTER TABLE building DROP INDEX IF EXISTS idx_building_display_name_as_ci;
ALTER TABLE building DROP COLUMN IF EXISTS display_name_as_ci;
ALTER TABLE building DROP COLUMN IF EXISTS display_name;

ALTER TABLE building
    ADD COLUMN display_name VARCHAR(280)
        GENERATED ALWAYS AS (
            CASE building_type
                WHEN 'PROJECT' THEN CONCAT('KĐT ', name)
                WHEN 'COMPLEX' THEN CONCAT('Chung cư ', name)
                WHEN 'BUILDING' THEN CONCAT('Toà ', name)
                WHEN 'BLOCK' THEN CONCAT('Khối ', name)
                WHEN 'UNIT_BLOCK' THEN CONCAT('Đơn nguyên ', name)
                ELSE name
            END
        ) VIRTUAL,
    ADD COLUMN display_name_as_ci VARCHAR(280)
        COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (display_name) VIRTUAL;

CREATE INDEX idx_building_display_name_as_ci ON building (display_name_as_ci);

-- Same ward already has both Nhà văn hóa and Nhà văn hoá rows. Keep the canonical row.
UPDATE address_alias SET address_id = 128870 WHERE address_id = 183854;
UPDATE address_alias SET address_id = 183467 WHERE address_id = 183384;
UPDATE address_alias SET address_id = 181068 WHERE address_id = 83597;
UPDATE address_alias SET address_id = 6240 WHERE address_id = 6056;
UPDATE address_alias SET address_id = 190937 WHERE address_id = 190312;

UPDATE address k JOIN address l ON l.id = 183854 SET k.usage_count = k.usage_count + l.usage_count WHERE k.id = 128870;
UPDATE address k JOIN address l ON l.id = 183384 SET k.usage_count = k.usage_count + l.usage_count WHERE k.id = 183467;
UPDATE address k JOIN address l ON l.id = 83597 SET k.usage_count = k.usage_count + l.usage_count WHERE k.id = 181068;
UPDATE address k JOIN address l ON l.id = 6056 SET k.usage_count = k.usage_count + l.usage_count WHERE k.id = 6240;
UPDATE address k JOIN address l ON l.id = 190312 SET k.usage_count = k.usage_count + l.usage_count WHERE k.id = 190937;

DELETE FROM address WHERE id IN (183854, 183384, 83597, 6056, 190312);

UPDATE address
SET
    normalized_address = REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        normalized_address,
        'tòa', 'toà'),
        'TÒA', 'TOÀ'),
        'Tòa', 'Toà'),
        'Nhà Văn Hóa', 'Nhà Văn Hoá'),
        'NHÀ VĂN HÓA', 'NHÀ VĂN HOÁ'),
        'nhà văn hóa', 'nhà văn hoá'),
        'Nhà văn hóa', 'Nhà văn hoá'),
        'Ủy Ban', 'Uỷ Ban'),
        'ỦY BAN', 'UỶ BAN'),
        'ủy ban', 'uỷ ban'),
    normalized_hash = SHA2(CONCAT(
        IFNULL(ward_code, ''),
        CHAR(10),
        TRIM(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
            normalized_address,
            'tòa', 'toà'),
            'TÒA', 'TOÀ'),
            'Tòa', 'Toà'),
            'Nhà Văn Hóa', 'Nhà Văn Hoá'),
            'NHÀ VĂN HÓA', 'NHÀ VĂN HOÁ'),
            'nhà văn hóa', 'nhà văn hoá'),
            'Nhà văn hóa', 'Nhà văn hoá'),
            'Ủy Ban', 'Uỷ Ban'),
            'ỦY BAN', 'UỶ BAN'),
            'ủy ban', 'uỷ ban'))
    ), 256)
WHERE normalized_address IS NOT NULL
  AND normalized_address <> ''
  AND (
        normalized_address LIKE '%tòa%' COLLATE utf8mb4_0900_as_ci
     OR normalized_address LIKE '%nhà văn hóa%' COLLATE utf8mb4_0900_as_ci
     OR normalized_address LIKE '%ủy ban%' COLLATE utf8mb4_0900_as_ci
  );
