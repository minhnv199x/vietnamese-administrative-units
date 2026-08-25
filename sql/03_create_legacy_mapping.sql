-- 03_create_legacy_mapping.sql
-- Run after 01 + 02 (new catalog tables).

DROP TABLE IF EXISTS ward_mapping;
DROP TABLE IF EXISTS legacy_wards;
DROP TABLE IF EXISTS legacy_districts;
DROP TABLE IF EXISTS legacy_provinces;

CREATE TABLE legacy_provinces (
    code            VARCHAR(20)  NOT NULL,
    name            VARCHAR(255) NOT NULL,
    short_name      VARCHAR(255) NULL,
    latitude        DOUBLE NULL,
    longitude       DOUBLE NULL,
    PRIMARY KEY (code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE legacy_districts (
    code            VARCHAR(20)  NOT NULL,
    province_code   VARCHAR(20)  NOT NULL,
    name            VARCHAR(255) NOT NULL,
    short_name      VARCHAR(255) NULL,
    district_type   VARCHAR(50)  NULL,
    latitude        DOUBLE NULL,
    longitude       DOUBLE NULL,
    PRIMARY KEY (province_code, code),
    CONSTRAINT fk_legacy_districts_province
        FOREIGN KEY (province_code) REFERENCES legacy_provinces(code),
    INDEX idx_legacy_districts_province (province_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE legacy_wards (
    code            VARCHAR(20)  NOT NULL,
    province_code   VARCHAR(20)  NOT NULL,
    district_code   VARCHAR(20)  NOT NULL,
    name            VARCHAR(255) NOT NULL,
    short_name      VARCHAR(255) NULL,
    ward_type       VARCHAR(50)  NULL,
    latitude        DOUBLE NULL,
    longitude       DOUBLE NULL,
    PRIMARY KEY (province_code, district_code, code),
    CONSTRAINT fk_legacy_wards_province
        FOREIGN KEY (province_code) REFERENCES legacy_provinces(code),
    CONSTRAINT fk_legacy_wards_district
        FOREIGN KEY (province_code, district_code)
            REFERENCES legacy_districts(province_code, code),
    INDEX idx_legacy_wards_province (province_code),
    INDEX idx_legacy_wards_district (province_code, district_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE ward_mapping (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    legacy_province_code    VARCHAR(20)  NOT NULL,
    legacy_district_code    VARCHAR(20)  NOT NULL,
    legacy_ward_code        VARCHAR(20)  NOT NULL,
    new_province_code       VARCHAR(20)  NOT NULL,
    new_ward_code           VARCHAR(20)  NOT NULL,
    is_divided_ward         TINYINT(1)   NOT NULL DEFAULT 0,
    is_default_new_ward     TINYINT(1)   NOT NULL DEFAULT 0,
    INDEX idx_ward_mapping_legacy (legacy_province_code, legacy_district_code, legacy_ward_code),
    INDEX idx_ward_mapping_new (new_province_code, new_ward_code),
    CONSTRAINT fk_ward_mapping_new_province
        FOREIGN KEY (new_province_code) REFERENCES provinces(code),
    CONSTRAINT fk_ward_mapping_new_ward
        FOREIGN KEY (new_ward_code) REFERENCES wards(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
