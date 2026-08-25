-- 05_create_gis.sql — MariaDB-compatible spatial tables
DROP TABLE IF EXISTS gis_wards;
DROP TABLE IF EXISTS gis_provinces;

CREATE TABLE gis_provinces (
  id INT PRIMARY KEY AUTO_INCREMENT,
  province_code VARCHAR(20) NOT NULL,
  gis_server_id VARCHAR(50),
  area_km2 DOUBLE,
  bbox GEOMETRY NOT NULL,
  geom GEOMETRY NOT NULL,
  CONSTRAINT gis_provinces_province_code_fkey FOREIGN KEY (province_code) REFERENCES provinces(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_gis_provinces_province_code ON gis_provinces(province_code);
CREATE SPATIAL INDEX idx_gis_provinces_bbox ON gis_provinces(bbox);
CREATE SPATIAL INDEX idx_gis_provinces_geom ON gis_provinces(geom);

CREATE TABLE gis_wards (
  id INT PRIMARY KEY AUTO_INCREMENT,
  ward_code VARCHAR(20) NOT NULL,
  gis_server_id VARCHAR(50),
  area_km2 DECIMAL(12,5),
  bbox GEOMETRY NOT NULL,
  geom GEOMETRY NOT NULL,
  CONSTRAINT gis_wards_ward_code_fkey FOREIGN KEY (ward_code) REFERENCES wards(code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_gis_wards_ward_code ON gis_wards(ward_code);
CREATE SPATIAL INDEX idx_gis_wards_bbox ON gis_wards(bbox);
CREATE SPATIAL INDEX idx_gis_wards_geom ON gis_wards(geom);
