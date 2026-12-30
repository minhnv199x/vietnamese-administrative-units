-- Link address rows to an optional building. Safe to re-run on MariaDB.

ALTER TABLE address
    ADD COLUMN IF NOT EXISTS building_id INT NULL AFTER ward_name;

ALTER TABLE address
    ADD INDEX IF NOT EXISTS idx_address_building_id (building_id);

SET @fk_exists := (
    SELECT COUNT(*)
    FROM information_schema.TABLE_CONSTRAINTS
    WHERE CONSTRAINT_SCHEMA = DATABASE()
      AND TABLE_NAME = 'address'
      AND CONSTRAINT_NAME = 'fk_address_building'
);
SET @sql := IF(
    @fk_exists = 0,
    'ALTER TABLE address ADD CONSTRAINT fk_address_building FOREIGN KEY (building_id) REFERENCES building (id)',
    'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
