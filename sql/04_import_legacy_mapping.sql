-- 04_import_legacy_mapping.sql
-- Prerequisites:
--   1. Run sql/tools/prepare_import_csvs.ps1 to generate cleaned CSVs under sql/data/generated/
--   2. Set @DATA_DIR to the absolute path of sql/data/generated (forward slashes)
--   3. Enable LOCAL INFILE if needed: SET GLOBAL local_infile = 1;

-- Example (adjust path):
-- SET @DATA_DIR = 'D:/SourceCode/WORKSPACE/PROJECT/PMTN/vietnamese_administrative_units/sql/data/generated';

-- Prefer running the PowerShell importer (recommended on Windows):
--   powershell -File sql/tools/import_legacy_mapping.ps1
-- which uses mysql client INSERT batches instead of LOAD DATA.

SELECT 'Use sql/tools/import_legacy_mapping.ps1 to load legacy + ward_mapping data' AS instruction;
