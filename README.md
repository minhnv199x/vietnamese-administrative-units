# Đơn vị hành chính Việt Nam (Java)

Dịch vụ Spring Boot quản lý danh mục đơn vị hành chính Việt Nam (cũ + mới), parse/convert địa chỉ và truy vấn GIS.

## Công nghệ

- Java 21, Spring Boot 3.4
- MariaDB (không dùng Flyway — nạp schema/data bằng SQL thủ công)
- Từ điển parser trên classpath: `parser_legacy.json`, `parser_from_2025.json`
- Cổng mặc định: `http://localhost:8080`

## Cài đặt cơ sở dữ liệu

Database: `vietnamese_administrative_units` (đã tạo sẵn).

Sao chép cấu hình local:

```bash
cp src/main/resources/application-local.yml.example src/main/resources/application-local.yml
# chỉnh password
```

Chạy SQL theo thứ tự (**dùng `mysql < file.sql`**, **không** pipe qua PowerShell `Get-Content` — sẽ làm hỏng tiếng Việt UTF-8):

```powershell
$mysql = "C:\Program Files\MariaDB 11.4\bin\mysql.exe"
$db = "vietnamese_administrative_units"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\01_create_tables_new.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\02_import_data_new.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\03_create_legacy_mapping.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\07_create_building_library.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\09_building_display_name.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\10_create_address_library.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\11_address_building_id.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\12_autocomplete_prefix_indexes.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\14_clear_project_parent.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\15_canonical_so_label.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\16_address_component.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\17_building_compact_autocomplete.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\18_address_compact_autocomplete.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\19_address_component_building.sql"
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\20_drop_address_component_vads_type.sql"
```

Sinh + import legacy/mapping:

```powershell
powershell -ExecutionPolicy Bypass -File sql/tools/prepare_import_csvs.ps1
cmd /c "`"$mysql`" -u root -p --default-character-set=utf8mb4 $db < sql\data\generated\04_import_legacy_mapping_generated.sql"
```

Tạo bảng GIS rồi import (~150MB) từ zip repo kế bên:

```powershell
# chạy sql/05_create_gis.sql trước
Expand-Archive ..\vietnamese-provinces-database\mysql\gis\mysql_ImportData_gis_*.sql.zip sql\gis_download -Force
& "C:\Program Files\MariaDB 11.4\bin\mysql.exe" -u root -p --max_allowed_packet=1G vietnamese_administrative_units < (Get-ChildItem sql\gis_download\*.sql | Select-Object -First 1).FullName
```

> **Lưu ý GIS:** geometry trong dataset dùng thứ tự trục **lat, lon** trong WKT; API nhận `lat`/`lon` chuẩn và map tương ứng.

## Chạy ứng dụng

```bash
mvn spring-boot:run
```

---

## Mục lục API

| Method | Path | Mô tả ngắn |
|--------|------|------------|
| GET | `/api/v1/health` | Kiểm tra sống |
| GET | `/api/v1/current/provinces` | Danh sách tỉnh/TP **mới** |
| GET | `/api/v1/current/wards` | Danh sách xã/phường **mới** (phân trang, tìm kiếm) |
| GET | `/api/v1/current/provinces/{code}/wards` | Xã/phường **mới** theo tỉnh |
| GET | `/api/v1/legacy/provinces` | Danh sách tỉnh/TP **cũ** |
| GET | `/api/v1/legacy/provinces/{code}/districts` | Huyện/quận **cũ** theo tỉnh |
| GET | `/api/v1/legacy/provinces/{p}/districts/{d}/wards` | Xã/phường **cũ** |
| POST | `/api/v1/parse` | Parse free-text (không convert) |
| POST | `/api/v1/convert` | Convert địa chỉ cũ → mới |
| POST | `/api/v1/convert/province` | Convert **tỉnh/TP cũ → tỉnh mới** (exact name) |
| POST | `/api/v1/convert/batch` | Convert hàng loạt CSV |
| POST | `/api/v1/resolve` | Free-text mới/cũ → địa chỉ mới (đầy đủ) |
| POST | `/api/v1/resolve/compact` | Như resolve, payload gọn cho client |
| POST | `/api/v1/addresses/normalize` | Chuẩn hóa địa chỉ người dùng nhập theo VADS 1.0 |
| GET | `/api/v1/addresses/autocomplete` | Gợi ý địa chỉ / toà nhà khi đang nhập |
| GET | `/api/v1/gis/wards/{code}/geojson` | Biên xã/phường (GeoJSON) |
| GET | `/api/v1/gis/provinces/{code}/geojson` | Biên tỉnh (GeoJSON) |
| GET | `/api/v1/gis/contains` | Điểm thuộc xã/phường nào |

---

## 1. Health

### `GET /api/v1/health`

**Đầu vào:** không có.

**Đầu ra:**

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `status` | string | `"UP"` nếu service chạy |

---

## 2. Catalog — đơn vị hành chính mới

### `GET /api/v1/current/provinces`

**Đầu vào:** không có.

**Đầu ra:** mảng tỉnh/TP mới. Mỗi phần tử:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã tỉnh/TP |
| `name` | string | Tên ngắn (vd. `Hà Nội`) |
| `nameEn` | string\|null | Tên tiếng Anh |
| `fullName` | string | Tên đầy đủ (vd. `Thành phố Hà Nội`) |
| `fullNameEn` | string\|null | Tên đầy đủ tiếng Anh |
| `codeName` | string\|null | Mã tên dạng slug |
| `postalCodePrefix` | string\|null | Tiền tố mã bưu chính |
| `administrativeUnitId` | number\|null | FK tới `administrative_units` (loại đơn vị) |

### `GET /api/v1/current/wards`

Danh sách toàn bộ xã/phường mới (join tỉnh), có phân trang và tìm kiếm tùy chọn.

**Đầu vào (query):**

| Tham số | Kiểu | Mặc định | Ý nghĩa |
|---------|------|----------|---------|
| `q` | string | (trống) | Tìm theo tên/fullName của ward **hoặc** province (`LIKE %q%`) |
| `page` | number | `0` | Trang (0-based) |
| `size` | number | `50` | Số phần tử/trang (tối đa `200`) |

**Đầu ra:**

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `page` | number | Trang hiện tại |
| `size` | number | Kích thước trang đã áp dụng |
| `totalElements` | number | Tổng số bản ghi khớp |
| `totalPages` | number | Tổng số trang |
| `data` | array | Danh sách ward trong trang |

Mỗi phần tử trong `data`:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `wardCode` | string | `wards.code` |
| `wardName` | string | `wards.full_name` |
| `provinceCode` | string | Mã tỉnh cha |
| `provinceName` | string | `provinces.full_name` |
| `address` | string | `wardName + ", " + provinceName` |

Ví dụ: `GET /api/v1/current/wards?q=Ba Đình&page=0&size=20`

### `GET /api/v1/current/provinces/{provinceCode}/wards`

**Đầu vào (path):**

| Tham số | Kiểu | Ý nghĩa |
|---------|------|---------|
| `provinceCode` | string | Mã tỉnh/TP mới |

**Đầu ra:** mảng xã/phường/đặc khu thuộc tỉnh. Mỗi phần tử:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã xã/phường |
| `name` | string | Tên ngắn |
| `nameEn` | string\|null | Tên tiếng Anh |
| `fullName` | string | Tên đầy đủ (vd. `Xã An Khánh`) |
| `fullNameEn` | string\|null | Tên đầy đủ tiếng Anh |
| `codeName` | string\|null | Mã tên dạng slug |
| `postalCode` | string\|null | Mã bưu chính |
| `provinceCode` | string | Mã tỉnh cha |
| `administrativeUnitId` | number\|null | FK loại đơn vị (`Phường` / `Xã` / …) |

---

## 3. Catalog — đơn vị hành chính cũ (trước sắp xếp 2025)

### `GET /api/v1/legacy/provinces`

**Đầu vào:** không có.

**Đầu ra:** mảng tỉnh/TP cũ:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã tỉnh cũ |
| `name` | string | Tên đầy đủ |
| `shortName` | string\|null | Tên ngắn |
| `latitude` / `longitude` | number\|null | Tọa độ tham chiếu |

### `GET /api/v1/legacy/provinces/{provinceCode}/districts`

**Đầu vào (path):** `provinceCode` — mã tỉnh cũ.

**Đầu ra:** mảng huyện/quận/thị xã:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã huyện/quận |
| `provinceCode` | string | Mã tỉnh cha |
| `name` | string | Tên đầy đủ |
| `shortName` | string\|null | Tên ngắn |
| `districtType` | string\|null | Loại (`Quận`, `Huyện`, …) |
| `latitude` / `longitude` | number\|null | Tọa độ tham chiếu |

### `GET /api/v1/legacy/provinces/{provinceCode}/districts/{districtCode}/wards`

**Đầu vào (path):**

| Tham số | Ý nghĩa |
|---------|---------|
| `provinceCode` | Mã tỉnh cũ |
| `districtCode` | Mã huyện/quận cũ |

**Đầu ra:** mảng xã/phường cũ:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã xã/phường cũ |
| `provinceCode` | string | Mã tỉnh |
| `districtCode` | string | Mã huyện |
| `name` | string | Tên đầy đủ |
| `shortName` | string\|null | Tên ngắn |
| `wardType` | string\|null | Loại (`Phường`, `Xã`, …) |
| `latitude` / `longitude` | number\|null | Tọa độ tham chiếu |

---

## 4. Parse địa chỉ

### `POST /api/v1/parse`

Phân tích free-text thành cấu trúc hành chính. **Không** convert cũ → mới.

#### Đầu vào (JSON)

| Trường | Kiểu | Bắt buộc | Mặc định | Ý nghĩa |
|--------|------|----------|----------|---------|
| `address` | string | có | — | Chuỗi địa chỉ cần parse |
| `mode` | string | không | `FROM_2025` | `FROM_2025` = cấu trúc mới (tỉnh + xã); `LEGACY` = cấu trúc cũ (tỉnh + huyện + xã) |
| `keepStreet` | boolean | không | `true` | Có tách phần đường/số nhà |
| `level` | number | không | `0` | Độ sâu parse; `0` = tự chọn (`2` với FROM_2025, `3` với LEGACY) |

```json
{
  "address": "Can ho 2515A, HH1, KDT 2BD Le Trong Tan, An Khanh, Ha Noi",
  "mode": "FROM_2025",
  "keepStreet": true
}
```

#### Đầu ra (`AdminUnit`)

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `province` / `shortProvince` | string\|null | Tên đầy đủ / ngắn tỉnh-TP |
| `district` / `shortDistrict` | string\|null | Huyện/quận (thường có khi `LEGACY`) |
| `ward` / `shortWard` | string\|null | Xã/phường |
| `street` | string\|null | Đường, số nhà, KĐT… |
| `provinceCode` / `districtCode` / `wardCode` | string\|null | Mã đơn vị tương ứng mode |
| `provinceKey` / `districtKey` / `wardKey` | string\|null | Key nội bộ parser (không dấu) |
| `wardType` / `districtType` | string\|null | Loại đơn vị |
| `latitude` / `longitude` | number\|null | Tọa độ từ từ điển (nếu có) |
| `showDistrict` | boolean | Có ghép huyện khi tạo chuỗi `address` |
| `address` | string | Chuỗi ghép: street + ward + (district) + province |

---

## 5. Convert cũ → mới

### `POST /api/v1/convert`

Ánh xạ đơn vị hành chính **cũ** sang **mới** qua bảng `ward_mapping`.

#### Đầu vào (JSON)

| Trường | Kiểu | Bắt buộc | Mặc định | Ý nghĩa |
|--------|------|----------|----------|---------|
| `address` | string | không\* | — | Free-text địa chỉ **cũ**; dùng khi `parseFirst=true` |
| `legacyProvinceCode` | string | không\* | — | Mã tỉnh cũ |
| `legacyDistrictCode` | string | không\* | — | Mã huyện/quận cũ |
| `legacyWardCode` | string | không\* | — | Mã xã/phường cũ |
| `parseFirst` | boolean | không | `true` | `true`: parse `address` theo LEGACY rồi lấy mã; `false`: dùng 3 mã legacy trực tiếp |
| `lat` / `lon` | number | không | null | Hỗ trợ chọn ứng viên khi 1→N (`resolution=GEO`) |

\* Cần đủ 3 mã legacy **hoặc** `address` khi `parseFirst=true`.

```json
{
  "legacyProvinceCode": "79",
  "legacyDistrictCode": "766",
  "legacyWardCode": "27007"
}
```

```json
{
  "address": "59 nguyen sy sach, p15, tan binh, hcm",
  "parseFirst": true,
  "lat": 10.823,
  "lon": 106.636
}
```

#### Đầu ra

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `legacyProvinceCode` | string | Mã tỉnh cũ đã dùng |
| `legacyDistrictCode` | string | Mã huyện cũ đã dùng |
| `legacyWardCode` | string | Mã xã/phường cũ đã dùng |
| `street` | string\|null | Đường/số nhà (nếu parse từ address) |
| `candidates` | array | Tất cả ứng viên tỉnh/xã mới |
| `resolved` | object\|null | Ứng viên được chọn |
| `resolution` | string | Cách chọn kết quả (xem bảng dưới) |

**`resolution`**

| Giá trị | Ý nghĩa |
|---------|---------|
| `EXACT` | Đúng 1 mapping |
| `DEFAULT_FLAGGED` | Nhiều mapping; chọn bản ghi `isDefault=true` |
| `GEO` | Nhiều mapping; chọn bằng điểm `lat`/`lon` trong biên GIS |

**`candidates[]` / `resolved`**

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `newProvinceCode` | string | Mã tỉnh/TP mới |
| `newProvinceName` | string | Tên đầy đủ tỉnh/TP mới |
| `newWardCode` | string | Mã xã/phường mới |
| `newWardName` | string | Tên đầy đủ xã/phường mới |
| `isDefault` | boolean | Ứng viên mặc định khi 1 cũ → nhiều mới |

**Lỗi:** `400` thiếu mã / address; `404` không có mapping.

### `POST /api/v1/convert/province`

Chỉ chuyển **tỉnh/TP cũ → tỉnh/TP mới**.

- Match `address` bằng **exact** keyword tỉnh/TP trong `DICT_PROVINCE` (sau normalize bỏ dấu/khoảng trắng).
- **Không** dùng tên huyện / quận / xã / phường, **không** substring / fuzzy.
- Mapping tỉnh mới suy ra từ `ward_mapping` (`DISTINCT new_province_code`, ưu tiên mã xuất hiện nhiều nhất).
- Không khớp đúng tên tỉnh/TP → `400`.

#### Đầu vào (JSON)

| Trường | Kiểu | Bắt buộc | Ý nghĩa |
|--------|------|----------|---------|
| `address` | string | không\* | Tên tỉnh/TP cũ đúng (vd. `"Tỉnh Vĩnh Phúc"`, `"Vĩnh Phúc"`) |
| `legacyProvinceCode` | string | không\* | Mã tỉnh cũ (vd. `"26"`) |

\* Cần `address` **hoặc** `legacyProvinceCode`.

```json
{ "address": "Tỉnh Vĩnh Phúc" }
```

#### Đầu ra

Object tỉnh/TP **mới** tương ứng:

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `code` | string | Mã tỉnh/TP mới |
| `name` | string | Tên ngắn |
| `full_name` | string | Tên đầy đủ |
| `prefix` | string\|null | `Tỉnh` / `Thành phố` |

```json
{
  "code": "25",
  "name": "Phú Thọ",
  "full_name": "Tỉnh Phú Thọ",
  "prefix": "Tỉnh"
}
```

**Lỗi:** `400` thiếu input / tên tỉnh không exact; `404` không có mapping.

### `POST /api/v1/convert/batch`

Convert hàng loạt từ file CSV (`multipart/form-data`, field tên `file`).

#### Đầu vào

- Form field: `file` (CSV, UTF-8)
- Header hỗ trợ:
  - Cách 1: cột `address` (+ optional `lat`, `lon`)
  - Cách 2: `legacyProvinceCode` / `legacyDistrictCode` / `legacyWardCode` (hoặc `provinceCode` / `districtCode` / `wardCode`)

#### Đầu ra

Mảng các object giống `/convert`. Dòng lỗi có `resolution` dạng `ERROR:...` (không làm fail cả batch).

---

## 6. Resolve (mới hoặc cũ → luôn ra địa chỉ mới)

### `POST /api/v1/resolve`

Free-text có thể là địa chỉ **mới** hoặc **cũ**; luôn trả về đơn vị hành chính mới kèm metadata.

#### Thứ tự xử lý

1. Parse legacy đủ tỉnh + huyện + xã/phường → `source=CONVERTED`
2. Có huyện (kiểu viết cũ) → convert (tránh nhầm tên trùng phường mới)
3. Parse FROM_2025 đủ tỉnh + xã/phường → `source=NEW`
4. Có `lat`/`lon` → GIS (`resolution=GEO`, `source=NEW`)
5. Fallback convert legacy; không được → `400`

#### Đầu vào (JSON)

| Trường | Kiểu | Bắt buộc | Mặc định | Ý nghĩa |
|--------|------|----------|----------|---------|
| `address` | string | **có** | — | Free-text địa chỉ (mới hoặc cũ) |
| `lat` | number | không | null | Vĩ độ — hỗ trợ GIS / chọn ứng viên |
| `lon` | number | không | null | Kinh độ |
| `keepStreet` | boolean | không | `true` | Có tách đường/số nhà |

```json
{ "address": "Can ho 2515A, HH1, KDT 2BD Le Trong Tan, An Khanh, Ha Noi" }
```

```json
{ "address": "59 nguyen sy sach, p15, tan binh, hcm", "lat": 10.823, "lon": 106.636 }
```

#### Đầu ra

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `source` | string | `NEW` = đã là mới (hoặc GIS); `CONVERTED` = map từ legacy |
| `resolution` | string | `ALREADY_NEW` / `GEO` / `EXACT` / `DEFAULT_FLAGGED` |
| `unit` | object | Đơn vị hành chính **mới** đã chuẩn hoá (cùng shape `AdminUnit` như `/parse`) |
| `street` | string\|null | Đường/số nhà (trùng `unit.street`) |
| `resolved` | object\|null | Ứng viên được chọn |
| `candidates` | array | Danh sách ứng viên (shape như `/convert`) |
| `legacyProvinceCode` | string\|null | Mã tỉnh cũ — chỉ khi `CONVERTED` |
| `legacyDistrictCode` | string\|null | Mã huyện cũ — chỉ khi `CONVERTED` |
| `legacyWardCode` | string\|null | Mã xã/phường cũ — chỉ khi `CONVERTED` |

**`resolution` bổ sung**

| Giá trị | Khi nào |
|---------|---------|
| `ALREADY_NEW` | Parse FROM_2025 đủ tỉnh + xã/phường |
| `GEO` | Chọn bằng điểm trong biên GIS |
| `EXACT` / `DEFAULT_FLAGGED` | Như `/convert` |

**Lỗi:** `400` thiếu `address`, hoặc không đủ đơn vị mới và cũng không convert được từ legacy.

---

### `POST /api/v1/resolve/compact`

Cùng **đầu vào** và **luồng xử lý** với `/resolve`, nhưng chỉ trả payload gọn cho client.

#### Đầu ra

| Trường | Kiểu | Ý nghĩa |
|--------|------|---------|
| `display` | string | Địa chỉ đầy đủ như `unit.address` của `/resolve` |
| `street` | string\|null | Đường / số nhà |
| `address` | string | `{ward.full_name}, {province.full_name}` (có khoảng trắng sau dấu phẩy) |
| `ward` | object | Thông tin xã/phường từ catalog |
| `province` | object | Thông tin tỉnh/TP từ catalog |

**`ward` / `province`**

| Trường | Kiểu | Nguồn / ý nghĩa |
|--------|------|-----------------|
| `code` | string | `wards.code` / `provinces.code` |
| `name` | string | `wards.name` / `provinces.name` |
| `full_name` | string | `wards.full_name` / `provinces.full_name` |
| `prefix` | string\|null | `administrative_units.short_name` (qua `administrative_unit_id`) |

Ví dụ:

```json
{
  "display": "Can Ho 2515A, HH1, KDT 2BD Le Trong Tan, Xã An Khánh, Thành phố Hà Nội",
  "street": "Can Ho 2515A, HH1, KDT 2BD Le Trong Tan",
  "address": "Xã An Khánh, Thành phố Hà Nội",
  "ward": {
    "code": "09877",
    "name": "An Khánh",
    "full_name": "Xã An Khánh",
    "prefix": "Xã"
  },
  "province": {
    "code": "01",
    "name": "Hà Nội",
    "full_name": "Thành phố Hà Nội",
    "prefix": "Thành phố"
  }
}
```

---

## 6b. Chuẩn hóa địa chỉ chi tiết theo VADS 1.0

### `POST /api/v1/addresses/normalize`

Chuẩn hóa phần địa chỉ chi tiết người dùng tự gõ (số nhà, ngõ, đường, toà, khu đô thị...) khi phường/xã đã được
chọn qua dropdown. Tiêu chuẩn: [`doc/vads.md`](doc/vads.md); thiết kế chi tiết:
[`development/vads-address-normalization-api.md`](development/vads-address-normalization-api.md).

Nguyên tắc:

- `wardCode` là nguồn sự thật: phường/xã và tỉnh/TP luôn lấy từ catalog theo mã này. Đơn vị hành chính gõ trong
  chuỗi (trùng, cũ hoặc mâu thuẫn) bị loại khỏi địa chỉ chi tiết và báo trong `warnings`.
- Không cần dấu phẩy: thành phần được tách theo từ khóa (`số`, `ngách`, `ngõ`, `KĐT`...) và dạng mã (`P2515A`, `B3`).
- Thành phần được xuất theo thứ tự cố định VADS (căn hộ → toà → số nhà → ngõ → đường → khu → phường → tỉnh).
- Không suy diễn khi thiếu căn cứ: viết tắt đa nghĩa (`H. 12`, `Ng. X`) và phần không xác định được loại được giữ
  nguyên trong `unresolvedComponents`, vẫn có mặt trong địa chỉ đầu ra.
- Luật và từ điển viết tắt nằm trong `src/main/resources/vads/*.json`, cấu hình qua `vnadmin.vads.*`.
- Nếu `detailAddress` hoặc `fullAddress` dùng `-` / `_` / `.` như dấu tách trường hơn 3 lần, các dấu đó được đổi thành dấu phẩy trước khi chuẩn hóa. Gạch nối mã (`B6-04`, `121-123`) và dấu viết tắt (`P.`, `TP.`) được giữ.
- Tên toà / chung cư / khu đô thị dài hơn 40 ký tự vẫn nằm trong kết quả chuẩn hóa, nhưng không tạo hoặc gắn building. Địa chỉ vẫn được tạo.

#### Đầu vào (JSON)

| Trường | Kiểu | Bắt buộc | Ý nghĩa |
|--------|------|----------|---------|
| `detailAddress` | string | có, ≤ 500 ký tự | Địa chỉ chi tiết người dùng nhập |
| `fullAddress` | string | có, ≤ 1000 ký tự | Địa chỉ chi tiết đã nối phường/xã, tỉnh/TP; dùng để đối chiếu |
| `wardCode` | string | có | Mã xã/phường **mới** (tự pad 5 chữ số) |

```json
{
  "detailAddress": "p2515a gemek 2 kđt nam an khánh",
  "fullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877"
}
```

#### Đầu ra

| Trường | Ý nghĩa |
|--------|---------|
| `normalizedDetailAddress` | Địa chỉ chi tiết đã chuẩn hóa |
| `normalizedFullAddress` | Địa chỉ chi tiết + phường/xã + tỉnh/TP theo `wardCode` |
| `selectedLocation` | Luôn có `address` (`addressId`, trạng thái, lat/long nếu VERIFIED). Toà gắn với địa chỉ nằm trong `address.building` (`buildingId`, trạng thái, lat/long nếu location VERIFIED); không có toà thì `address.building` = `null`. Mọi request đều cấp `address_id`; có thành phần toà thì tạo/gắn thêm building. `ward` ngang hàng `address`: `bbox` dạng `minLon,minLat,maxLon,maxLat` lấy từ `gis_wards`, cùng `latitude`/`longitude` là tâm bbox. Không có GIS thì `ward` = `null` |
| `status` | `NORMALIZED` / `PARTIALLY_NORMALIZED` / `UNRESOLVED` |
| `components` | Thành phần theo khóa VADS (`unit`, `building`, `houseNumber`, `street`, `urbanArea`, ..., `ward`, `province`, `postalCode`, `country`) |
| `componentList` | Mọi thành phần theo thứ tự xuất (kể cả trùng loại) |
| `administrative` | `conversionStatus`, `legacyAddress`, `mentions` (đơn vị hành chính phát hiện trong chuỗi) |
| `warnings` | `{code, level, field, text, message}` — ví dụ `LEGACY_ADMIN_DETECTED`, `STREET_UNVERIFIED`, `ABBREVIATION_AMBIGUOUS` |
| `unresolvedComponents` | Phần giữ nguyên, kèm lý do và loại ứng viên |
| `sourceMetadata` | Phiên bản engine/luật/từ điển |

Ví dụ rút gọn:

```json
{
  "standard": "VADS",
  "version": "1.0",
  "normalizedDetailAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
  "normalizedAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội",
  "status": "NORMALIZED",
  "components": {
    "unit": { "type": "UNIT", "label": "Căn hộ", "value": "2515A", "text": "Căn hộ 2515A",
              "raw": "p2515a", "start": 0, "end": 6, "source": "ABBREVIATION" },
    "ward": { "code": "09877", "name": "An Khánh", "fullName": "Xã An Khánh", "prefix": "Xã" }
  },
  "warnings": [ { "code": "BUILDING_UNVERIFIED", "level": "WARNING", "field": "detailAddress",
                  "text": "gemek 2", "message": "Tên toà nhà suy theo vị trí, chưa đối chiếu danh mục." } ],
  "unresolvedComponents": []
}
```

Ví dụ khác:

| `detailAddress` | `normalizedDetailAddress` | Ghi chú |
|-----------------|---------------------------|---------|
| `số 12 ngách 34 ngõ 95 nguyễn trãi` | `Số 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi` | Không cần dấu phẩy |
| `12 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM` | `Số 12, Đường Lê Lợi` | `legacyAddress = "Phường Bến Nghé, Quận 1"` |
| `Tầng 5 P.302 Toà A` | `Phòng 302, Tầng 5, Toà A` | `P.` trong toà nhà là phòng, không phải phường |
| `123 Đường Hà Nội` | `Số 123, Đường Hà Nội` | Tên đường trùng tên tỉnh được giữ |
| `H. 12, Nguyễn Trãi` | `H. 12, Nguyễn Trãi` | `UNRESOLVED`, `ABBREVIATION_AMBIGUOUS` |

**Lỗi:** `400` với body `{status, error, message, fieldErrors}` khi thiếu/rỗng/quá dài trường bắt buộc, JSON sai
hoặc `wardCode` không có trong catalog.

---

## 6c. Gợi ý địa chỉ khi đang nhập

### `GET /api/v1/addresses/autocomplete`

Gợi ý từ thư viện `address` / `address_alias` / `building` / `address_component`. Không bắt buộc chọn; chọn một dòng thì client điền
`detailAddress` vào ô nhập, sau đó vẫn gọi `/normalize` nếu cần `addressId`.
Mỗi lần `/normalize` thành `NORMALIZED` ghi thành phần vào `address_component`.

Tìm tiền tố trên text gốc, không bỏ dấu: gõ `Toa Gem` sẽ không khớp `Toà Gemek 2`.
Tìm tòa, đường và địa chỉ bỏ qua dấu cách: `Gemek2` khớp `Gemek 2`, `NguyễnTrãi` khớp `Nguyễn Trãi`.
`Tòa` và `Toà` đều tìm được bản ghi đã lưu với `Toà`; chữ trả về luôn là `Toà`.
`Số nhà` và `Số` đều tìm được bản ghi đã lưu với `Số`; chữ trả về luôn là `Số`.

Chữ trả về để fill form luôn là dạng chuẩn hóa. Địa chỉ chưa chuẩn hóa không được gợi ý.
Alias raw chỉ dùng để tìm ra bản ghi, không đưa raw lên form.

Cơ chế:

1. Tìm địa chỉ đầy đủ khớp tiền tố cả câu; các dòng này đứng trước.
2. Nhận loại đoạn đang gõ, thường là phần sau dấu phẩy cuối. Câu thiếu dấu phẩy vẫn được tách theo nhãn đã biết, ví dụ `số 12 Nguyễn trãi` → `Số 12` + `Nguyễn trãi`.
3. Có loại thì gợi ý đúng loại đó: đường, ngõ, ngách, tòa, KĐT, thôn, ...
4. Không nhãn thì thêm cả đường lẫn tòa khớp tiền tố.
5. Chọn một dòng thành phần thì giữ tiền tố đã gõ, ví dụ `Số 125, Nguyễn Văn Linh`. Không tự thêm `Căn hộ` / `Phòng` / `Số` vào phần người dùng chưa gõ nhãn.
6. Gợi ý toà nhà / chung cư nối thêm tên cha nếu có, ví dụ `Toà G3, KĐT Vinhome Green Bay`. KĐT không nối cha.

**Đầu vào (query):**

| Tham số | Bắt buộc | Ý nghĩa |
|---------|----------|---------|
| `q` | không | Chuỗi đang nhập. Dưới 2 ký tự thì trả danh sách rỗng |
| `limit` | không | Số gợi ý, mặc định 10, tối đa 20 |

Ví dụ: `GET /api/v1/addresses/autocomplete?q=số 125, Nguyễn Văn Linh`

```json
{
  "query": "số 125, Nguyễn Văn Linh",
  "suggestions": [
    {
      "label": "Nguyễn Văn Linh",
      "detailAddress": "Số 125, Nguyễn Văn Linh",
      "fullAddress": "Số 125, Nguyễn Văn Linh, Phường Phúc Lợi, Thành phố Hà Nội",
      "wardCode": "00136",
      "source": "STREET"
    }
  ]
}
```

| Trường | Ý nghĩa |
|--------|---------|
| `label` | Chữ hiện trong dropdown |
| `detailAddress` | Chuỗi điền vào ô nhập khi chọn |
| `fullAddress` | `detailAddress` + phường + tỉnh nếu có |
| `wardCode` | Mã phường của bản ghi gợi ý, dùng khi gọi `/normalize` |
| `source` | `ADDRESS` hoặc loại thành phần (`STREET`, `ALLEY`, `BUILDING`, ...) |

---

## 7. GIS

### `GET /api/v1/gis/wards/{code}/geojson`

**Đầu vào (path):** `code` — mã xã/phường mới.

**Đầu ra:**

| Trường | Ý nghĩa |
|--------|---------|
| `ward_code` | Mã xã/phường |
| `area_km2` | Diện tích (km²) nếu có |
| `geojson` | Chuỗi GeoJSON biên |

**Lỗi:** `404` nếu không có GIS.

### `GET /api/v1/gis/provinces/{code}/geojson`

**Đầu vào (path):** `code` — mã tỉnh mới.

**Đầu ra:** tương tự (`province_code`, `area_km2`, `geojson`).

### `GET /api/v1/gis/contains?lat={lat}&lon={lon}`

Tìm xã/phường chứa điểm.

#### Đầu vào (query)

| Tham số | Kiểu | Bắt buộc | Ý nghĩa |
|---------|------|----------|---------|
| `lat` | number | có | Vĩ độ |
| `lon` | number | có | Kinh độ |

#### Đầu ra

| Trường | Ý nghĩa |
|--------|---------|
| `ward_code` | Mã xã/phường chứa điểm |
| `ward_name` | Tên đầy đủ xã/phường |
| `province_code` | Mã tỉnh |
| `province_name` | Tên đầy đủ tỉnh |
| `area_km2` | Diện tích (nếu có) |

**Lỗi:** `404` nếu không có xã/phường chứa điểm.

---

## Gợi ý chọn API

| Nhu cầu | API nên dùng |
|---------|----------------|
| Dropdown tỉnh/xã mới | `/current/...` |
| Dropdown tỉnh/huyện/xã cũ | `/legacy/...` |
| Chỉ tách cấu trúc từ chuỗi | `/parse` |
| Đã có mã cũ, cần mã mới | `/convert` |
| Chỉ cần tỉnh/TP cũ → tỉnh mới (exact) | `/convert/province` |
| Free-text không biết mới hay cũ | `/resolve` hoặc `/resolve/compact` |
| Client chỉ cần hiển thị địa chỉ mới | `/resolve/compact` |
| Đã chọn phường/xã qua dropdown, cần chuẩn hóa địa chỉ chi tiết | `/addresses/normalize` |
| Đang gõ địa chỉ, cần gợi ý từ thư viện đã lưu | `/addresses/autocomplete` |
| Tọa độ → đơn vị hành chính | `/gis/contains` |

---

## Nguồn dữ liệu / license

- Catalog & GIS: [vietnamese-provinces-database](https://github.com/ThangLeQuoc/vietnamese-provinces-database) (MIT)
- Parse/convert logic & dictionary: [vietnamadminunits](https://github.com/tranngocminhhieu/vietnamadminunits) (MIT)
