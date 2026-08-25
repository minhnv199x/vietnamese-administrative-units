-- 06_import_gis.sql (instructions)
-- GIS geometry data (~150MB) is not committed.
--
-- Option A — use sibling repo zip (recommended if available):
--   vietnamese-provinces-database/mysql/gis/mysql_ImportData_gis_*.sql.zip
--
--   Expand to sql/gis_download/ then:
--     mysql -u root -p --max_allowed_packet=1G vietnamese_administrative_units < sql/gis_download/mysql_ImportData_gis_....sql
--
-- Option B — download from provinces-db GIS docs (mysql section).
--
-- Prerequisite: sql/05_create_gis.sql already applied (MariaDB-compatible GEOMETRY columns).
-- If the import SQL expects MySQL SRID column types, prefer our 05 schema (GEOMETRY)
-- which already accepted the official import dataset successfully on MariaDB 11.4.

SELECT 'Import GIS SQL into gis_provinces / gis_wards after extracting the zip' AS instruction;
