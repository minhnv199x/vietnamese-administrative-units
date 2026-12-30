-- Address Library: identity + raw aliases for post-normalize lookup/create.
-- MariaDB / InnoDB. Tables may already exist in the live database.

CREATE TABLE IF NOT EXISTS address (
    id INT NOT NULL AUTO_INCREMENT,
    province_code VARCHAR(20) NULL,
    province_name VARCHAR(150) NULL,
    ward_code VARCHAR(20) NOT NULL,
    ward_name VARCHAR(150) NULL,
    building_id INT NULL,
    raw_address VARCHAR(500) NOT NULL,
    raw_address_as_ci VARCHAR(500) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (raw_address) VIRTUAL,
    normalized_address VARCHAR(500) NULL,
    normalized_address_as_ci VARCHAR(500) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (normalized_address) VIRTUAL,
    normalized_hash CHAR(64) NULL,
    latitude DECIMAL(10,7) NULL,
    longitude DECIMAL(10,7) NULL,
    location_source VARCHAR(30) NULL,
    location_status VARCHAR(20) NOT NULL DEFAULT 'EMPTY',
    location_confirm_count INT NOT NULL DEFAULT 0,
    normalization_version VARCHAR(30) NULL,
    usage_count BIGINT NOT NULL DEFAULT 0,
    created_source VARCHAR(30) NOT NULL DEFAULT 'API',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_address_ward_normalized_hash (ward_code, normalized_hash),
    KEY idx_address_building_id (building_id),
    KEY idx_address_raw_address_as_ci (raw_address_as_ci),
    KEY idx_address_normalized_address_as_ci (normalized_address_as_ci),
    CONSTRAINT fk_address_building FOREIGN KEY (building_id) REFERENCES building (id),
    CONSTRAINT chk_address_lat_lon CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude IS NOT NULL AND longitude IS NOT NULL)
    ),
    CONSTRAINT chk_address_location_status CHECK (
        location_status IN ('EMPTY', 'PENDING', 'VERIFIED', 'NEEDS_REVIEW')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS address_alias (
    id INT NOT NULL AUTO_INCREMENT,
    address_id INT NOT NULL,
    ward_code VARCHAR(20) NOT NULL,
    alias_raw VARCHAR(500) NOT NULL,
    alias_raw_as_ci VARCHAR(500) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (alias_raw) VIRTUAL,
    raw_hash CHAR(64) NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'API',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_address_alias_ward_raw_hash (ward_code, raw_hash),
    KEY idx_address_alias_raw_as_ci (alias_raw_as_ci),
    CONSTRAINT fk_address_alias_address FOREIGN KEY (address_id) REFERENCES address (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
