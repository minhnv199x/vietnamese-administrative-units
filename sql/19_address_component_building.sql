-- Run before starting the updated application. DDL commits separately in MariaDB.
-- Old writers leave vads_type NULL, so this migration can be rerun after they stop.
ALTER TABLE address_component
    ADD COLUMN IF NOT EXISTS vads_type VARCHAR(40) NULL,
    ADD COLUMN IF NOT EXISTS building_id INT NULL;

CREATE INDEX IF NOT EXISTS idx_address_component_building ON address_component (building_id);

START TRANSACTION;

CREATE TEMPORARY TABLE ac19_types (
    component_id INT PRIMARY KEY,
    original_type VARCHAR(40) NOT NULL,
    resolved_type VARCHAR(40) NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO ac19_types
SELECT c.id, c.component_type, CASE
        WHEN c.component_type = 'URBAN_AREA' THEN 'PROJECT'
        WHEN c.component_type = 'STAIRCASE' THEN 'UNIT_BLOCK'
        WHEN c.component_type = 'BLOCK' THEN 'BLOCK'
        WHEN c.label IN ('Sảnh','Cổng') THEN 'BUILDING_ACCESS'
        WHEN c.label = 'Chung cư' THEN 'COMPLEX'
        ELSE 'BUILDING' END
FROM address_component c
WHERE c.vads_type IS NULL AND c.component_type IN ('URBAN_AREA','BUILDING','TOWER','BLOCK','STAIRCASE');
-- Build candidate links only along the address's own building chain (at most five levels).
-- Exact names apart from case and spaces. No fuzzy, popularity or ward-only matches.
CREATE TEMPORARY TABLE ac19_links (
    component_id INT PRIMARY KEY,
    building_id INT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

INSERT INTO ac19_links (component_id, building_id)
SELECT c.id, MIN(p.id)
FROM ac19_types t
STRAIGHT_JOIN address_component c ON c.id = t.component_id
STRAIGHT_JOIN address a ON a.id = c.address_id AND a.ward_code = c.ward_code
STRAIGHT_JOIN building b1 ON b1.id = a.building_id AND b1.ward_code = c.ward_code
    AND b1.building_status IN ('PENDING', 'VERIFIED')
LEFT JOIN building b2 ON b2.id = b1.parent_building_id AND b2.ward_code = c.ward_code
    AND b2.building_status IN ('PENDING', 'VERIFIED')
LEFT JOIN building b3 ON b3.id = b2.parent_building_id AND b3.ward_code = c.ward_code
    AND b3.building_status IN ('PENDING', 'VERIFIED')
LEFT JOIN building b4 ON b4.id = b3.parent_building_id AND b4.ward_code = c.ward_code
    AND b4.building_status IN ('PENDING', 'VERIFIED')
STRAIGHT_JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) levels
STRAIGHT_JOIN building p FORCE INDEX (PRIMARY)
    ON p.id = CASE levels.n WHEN 1 THEN b1.id WHEN 2 THEN b2.id WHEN 3 THEN b3.id
              WHEN 4 THEN b4.id ELSE b4.parent_building_id END
WHERE c.vads_type IS NULL AND c.building_id IS NULL
  AND p.ward_code = c.ward_code AND p.building_status IN ('PENDING', 'VERIFIED')
  AND p.building_type = t.resolved_type
  AND c.value_compact_as_ci <> ''
  AND c.value_compact_as_ci = REPLACE(p.name, ' ', '') COLLATE utf8mb4_0900_as_ci
GROUP BY c.id HAVING COUNT(DISTINCT p.id) = 1;

-- Preserve the original parser classification independently of the public type.
UPDATE address_component SET vads_type = component_type WHERE vads_type IS NULL
  AND component_type NOT IN ('URBAN_AREA','BUILDING','TOWER','BLOCK','STAIRCASE');

UPDATE address_component c
JOIN ac19_types t ON t.component_id = c.id AND t.original_type = c.component_type
LEFT JOIN ac19_links l ON l.component_id = c.id
SET c.vads_type = t.original_type,
    c.building_id = COALESCE(c.building_id, l.building_id),
    c.component_type = t.resolved_type
WHERE c.vads_type IS NULL AND c.component_type IN ('URBAN_AREA','BUILDING','TOWER','BLOCK','STAIRCASE');

DROP TEMPORARY TABLE ac19_links, ac19_types;
COMMIT;