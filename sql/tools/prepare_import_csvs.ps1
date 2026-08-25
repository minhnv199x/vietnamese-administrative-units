# Generates cleaned CSVs and a SQL import file for legacy + ward_mapping.
# Usage: powershell -ExecutionPolicy Bypass -File sql/tools/prepare_import_csvs.ps1

$ErrorActionPreference = "Stop"
$root = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$dataDir = Join-Path $root "sql\data"
$outDir = Join-Path $dataDir "generated"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function Pad-Code([string]$value, [int]$width) {
    if ([string]::IsNullOrWhiteSpace($value)) { return $null }
    $n = $value.Trim()
    if ($n.EndsWith(".0")) { $n = $n.Substring(0, $n.Length - 2) }
    if ($n -match '^\d+$') {
        return $n.PadLeft($width, '0')
    }
    return $n
}

function Escape-Sql([string]$s) {
    if ($null -eq $s) { return "NULL" }
    return "'" + ($s.Replace("\", "\\").Replace("'", "''")) + "'"
}

$legacyPath = Join-Path $dataDir "legacy_63-province-10040-ward_with_location.csv"
$mapPath = Join-Path $dataDir "convert_legacy_2025_with_location_and_default_ward.csv"

Write-Host "Reading legacy CSV..."
$legacy = Import-Csv -Path $legacyPath -Encoding UTF8

$provinces = @{}
$districts = @{}
$wards = @{}

foreach ($r in $legacy) {
    $pc = Pad-Code $r.provinceCode 2
    $dc = Pad-Code $r.districtCode 3
    $wc = Pad-Code $r.wardCode 5
    if (-not $pc -or -not $dc -or -not $wc) { continue }

    if (-not $provinces.ContainsKey($pc)) {
        $provinces[$pc] = [pscustomobject]@{
            code = $pc; name = $r.province; short_name = $r.provinceShort
            latitude = $r.provinceLat; longitude = $r.provinceLon
        }
    }
    $dk = "$pc|$dc"
    if (-not $districts.ContainsKey($dk)) {
        $districts[$dk] = [pscustomobject]@{
            code = $dc; province_code = $pc; name = $r.district
            short_name = $r.districtShort; district_type = $r.districtType
            latitude = $r.districtLat; longitude = $r.districtLon
        }
    }
    $wk = "$pc|$dc|$wc"
    if (-not $wards.ContainsKey($wk)) {
        $wards[$wk] = [pscustomobject]@{
            code = $wc; province_code = $pc; district_code = $dc
            name = $r.ward; short_name = $r.wardShort; ward_type = $r.wardType
            latitude = $r.wardLat; longitude = $r.wardLon
        }
    }
}

Write-Host "Reading mapping CSV..."
$mapRows = Import-Csv -Path $mapPath -Encoding UTF8
$mappings = New-Object System.Collections.Generic.List[object]
$skippedFk = 0

foreach ($r in $mapRows) {
    $lpc = Pad-Code $r.provinceCode 2
    $ldc = Pad-Code $r.districtCode 3
    $lwc = Pad-Code $r.wardCode 5
    $npc = Pad-Code $r.newProvinceCode 2
    $nwc = Pad-Code $r.newWardCode 5
    if (-not $lpc -or -not $ldc -or -not $lwc -or -not $npc -or -not $nwc) { continue }

    $div = if ($r.isDividedWard -eq "True") { 1 } else { 0 }
    $def = if ($r.isDefaultNewWard -eq "True") { 1 } else { 0 }
    # When not divided, treat the only row as default
    if ($div -eq 0) { $def = 1 }

    $mappings.Add([pscustomobject]@{
        legacy_province_code = $lpc; legacy_district_code = $ldc; legacy_ward_code = $lwc
        new_province_code = $npc; new_ward_code = $nwc
        is_divided_ward = $div; is_default_new_ward = $def
    }) | Out-Null
}

$sqlPath = Join-Path $outDir "04_import_legacy_mapping_generated.sql"
$sw = New-Object System.IO.StreamWriter($sqlPath, $false, [System.Text.UTF8Encoding]::new($false))
try {
    $sw.WriteLine("SET NAMES utf8mb4;")
    $sw.WriteLine("SET FOREIGN_KEY_CHECKS=0;")
    $sw.WriteLine("TRUNCATE TABLE ward_mapping;")
    $sw.WriteLine("TRUNCATE TABLE legacy_wards;")
    $sw.WriteLine("TRUNCATE TABLE legacy_districts;")
    $sw.WriteLine("TRUNCATE TABLE legacy_provinces;")

    $sw.WriteLine("-- legacy_provinces")
    foreach ($p in $provinces.Values) {
        $sw.WriteLine(("INSERT INTO legacy_provinces(code,name,short_name,latitude,longitude) VALUES({0},{1},{2},{3},{4});" -f `
            (Escape-Sql $p.code), (Escape-Sql $p.name), (Escape-Sql $p.short_name), `
            ($(if ($p.latitude) { $p.latitude } else { "NULL" })), `
            ($(if ($p.longitude) { $p.longitude } else { "NULL" }))))
    }

    $sw.WriteLine("-- legacy_districts")
    foreach ($d in $districts.Values) {
        $sw.WriteLine(("INSERT INTO legacy_districts(code,province_code,name,short_name,district_type,latitude,longitude) VALUES({0},{1},{2},{3},{4},{5},{6});" -f `
            (Escape-Sql $d.code), (Escape-Sql $d.province_code), (Escape-Sql $d.name), `
            (Escape-Sql $d.short_name), (Escape-Sql $d.district_type), `
            ($(if ($d.latitude) { $d.latitude } else { "NULL" })), `
            ($(if ($d.longitude) { $d.longitude } else { "NULL" }))))
    }

    $sw.WriteLine("-- legacy_wards")
    foreach ($w in $wards.Values) {
        $sw.WriteLine(("INSERT INTO legacy_wards(code,province_code,district_code,name,short_name,ward_type,latitude,longitude) VALUES({0},{1},{2},{3},{4},{5},{6},{7});" -f `
            (Escape-Sql $w.code), (Escape-Sql $w.province_code), (Escape-Sql $w.district_code), `
            (Escape-Sql $w.name), (Escape-Sql $w.short_name), (Escape-Sql $w.ward_type), `
            ($(if ($w.latitude) { $w.latitude } else { "NULL" })), `
            ($(if ($w.longitude) { $w.longitude } else { "NULL" }))))
    }

    $sw.WriteLine("-- ward_mapping")
    foreach ($m in $mappings) {
        $sw.WriteLine(("INSERT INTO ward_mapping(legacy_province_code,legacy_district_code,legacy_ward_code,new_province_code,new_ward_code,is_divided_ward,is_default_new_ward) VALUES({0},{1},{2},{3},{4},{5},{6});" -f `
            (Escape-Sql $m.legacy_province_code), (Escape-Sql $m.legacy_district_code), (Escape-Sql $m.legacy_ward_code), `
            (Escape-Sql $m.new_province_code), (Escape-Sql $m.new_ward_code), $m.is_divided_ward, $m.is_default_new_ward))
    }

    $sw.WriteLine("SET FOREIGN_KEY_CHECKS=1;")
}
finally {
    $sw.Close()
}

Write-Host "Provinces: $($provinces.Count), Districts: $($districts.Count), Wards: $($wards.Count), Mappings: $($mappings.Count)"
Write-Host "Wrote $sqlPath"
Write-Host "Import with: mysql -u root -p vietnamese_administrative_units < sql/data/generated/04_import_legacy_mapping_generated.sql"
