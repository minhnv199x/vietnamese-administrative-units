-- Building Library (Phase 1): identity + alias for post-normalize lookup/create.
-- MariaDB / InnoDB. Run after core catalog tables.
-- Note: do not CHECK against AUTO_INCREMENT id (MariaDB ERROR 1901).

CREATE TABLE IF NOT EXISTS building (
    id INT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255) NOT NULL,
    name_as_ci VARCHAR(255) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (name) VIRTUAL,
    building_type VARCHAR(30) NOT NULL DEFAULT 'BUILDING',
    display_name VARCHAR(280) GENERATED ALWAYS AS (
        CASE building_type
            WHEN 'PROJECT' THEN CONCAT('KĐT ', name)
            WHEN 'COMPLEX' THEN CONCAT('Chung cư ', name)
            WHEN 'BUILDING' THEN CONCAT('Toà ', name)
            WHEN 'BLOCK' THEN CONCAT('Khối ', name)
            WHEN 'UNIT_BLOCK' THEN CONCAT('Đơn nguyên ', name)
            ELSE name
        END
    ) VIRTUAL,
    display_name_as_ci VARCHAR(280) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (display_name) VIRTUAL,
    match_role VARCHAR(40) NOT NULL,
    match_key VARCHAR(255) NOT NULL,

    province_code VARCHAR(20) NULL,
    province_name VARCHAR(150) NULL,
    ward_code VARCHAR(20) NULL,
    ward_name VARCHAR(150) NULL,

    parent_building_id INT NULL,
    latitude DECIMAL(10,7) NULL,
    longitude DECIMAL(10,7) NULL,
    location_source VARCHAR(30) NULL,
    location_status VARCHAR(20) NOT NULL DEFAULT 'EMPTY',
    building_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    location_confirm_count INT NOT NULL DEFAULT 0,
    usage_count BIGINT NOT NULL DEFAULT 0,

    merged_into_building_id INT NULL,
    created_source VARCHAR(30) NOT NULL DEFAULT 'API',
    verification_method VARCHAR(20) NULL,
    verified_at DATETIME(6) NULL,
    verified_by VARCHAR(100) NULL,
    note TEXT NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_building_parent FOREIGN KEY (parent_building_id) REFERENCES building (id),
    CONSTRAINT fk_building_merged FOREIGN KEY (merged_into_building_id) REFERENCES building (id),
    CONSTRAINT chk_building_lat_lon CHECK (
        (latitude IS NULL AND longitude IS NULL)
        OR (latitude IS NOT NULL AND longitude IS NOT NULL)
    ),
    CONSTRAINT chk_building_location_status CHECK (
        location_status IN ('EMPTY', 'PENDING', 'VERIFIED', 'NEEDS_REVIEW')
    ),
    CONSTRAINT chk_building_status CHECK (
        building_status IN ('PENDING', 'VERIFIED', 'INACTIVE', 'MERGED')
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_building_ward_match ON building (ward_code, match_role, match_key);
CREATE INDEX idx_building_status ON building (building_status, location_status);
CREATE INDEX idx_building_parent ON building (parent_building_id);
CREATE INDEX idx_building_name_as_ci ON building (name_as_ci);
CREATE INDEX idx_building_display_name_as_ci ON building (display_name_as_ci);

CREATE TABLE IF NOT EXISTS building_alias (
    id INT NOT NULL AUTO_INCREMENT,
    building_id INT NOT NULL,
    alias_raw VARCHAR(255) NOT NULL,
    alias_raw_as_ci VARCHAR(255) COLLATE utf8mb4_0900_as_ci
        GENERATED ALWAYS AS (alias_raw) VIRTUAL,
    alias_normalized VARCHAR(255) NOT NULL,
    match_role VARCHAR(40) NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'API',
    usage_count BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),
    CONSTRAINT fk_building_alias_building FOREIGN KEY (building_id) REFERENCES building (id),
    CONSTRAINT uq_building_alias_raw UNIQUE (building_id, alias_raw)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_building_alias_lookup ON building_alias (alias_normalized, match_role);
CREATE INDEX idx_building_alias_building ON building_alias (building_id);
CREATE INDEX idx_building_alias_raw_as_ci ON building_alias (alias_raw_as_ci);
