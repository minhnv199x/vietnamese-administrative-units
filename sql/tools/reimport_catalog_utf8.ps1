# Re-import UTF-8 catalog data (provinces/wards/regions/units)
# Usage: powershell -ExecutionPolicy Bypass -File sql/tools/reimport_catalog_utf8.ps1

$ErrorActionPreference = "Stop"
$mysql = "C:\Program Files\MariaDB 11.4\bin\mysql.exe"
if (-not (Test-Path $mysql)) { $mysql = "mysql" }
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$db = "vietnamese_administrative_units"
$sql = Join-Path $root "sql\02_import_data_new.sql"

$cleanup = @"
SET FOREIGN_KEY_CHECKS=0;
TRUNCATE TABLE wards;
TRUNCATE TABLE provinces;
TRUNCATE TABLE administrative_units;
TRUNCATE TABLE administrative_regions;
SET FOREIGN_KEY_CHECKS=1;
"@
$cleanup | & $mysql -u root -p --default-character-set=utf8mb4 $db

Write-Host "Importing $sql ..."
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < `"$sql`""
Write-Host "Done. Verify: SELECT name FROM provinces WHERE code='01';"
