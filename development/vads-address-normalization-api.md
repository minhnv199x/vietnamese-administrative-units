# API chuẩn hóa địa chỉ theo VADS 1.0

Tài liệu thiết kế cho `POST /api/v1/addresses/normalize`. Căn cứ: [`doc/vads.md`](../doc/vads.md).

## 1. Mục tiêu

Chuẩn hóa địa chỉ do người dùng nhập trên form gồm:

- Ô nhập tự do **địa chỉ chi tiết** (quy ước không chứa phường/xã, tỉnh/thành nhưng thực tế thường nhập sai thứ tự, dùng tên hành chính cũ hoặc nhập thừa).
- Dropdown **phường/xã + tỉnh/thành**, trả về `wardCode`.
- **Địa chỉ đầy đủ** do client tự nối từ hai phần trên.

Đầu ra: địa chỉ chuẩn hóa theo thứ tự cố định VADS và từng thành phần đã chuẩn hóa.

## 2. Quyết định thiết kế

| Mã | Quyết định |
|---|---|
| D1 | `wardCode` là nguồn hành chính có thẩm quyền. Ward/province trong kết quả luôn lấy từ catalog (`wards`, `provinces`), không lấy từ chuỗi người dùng nhập. |
| D2 | Thông tin hành chính trong `detailAddress`/`fullAddress` chỉ dùng để phát hiện phần thừa, tên cũ và mâu thuẫn. Mâu thuẫn **không** làm đổi ward đã chọn, chỉ sinh cảnh báo `ADMIN_INPUT_CONFLICT`. |
| D3 | Pipeline độc lập trong package `vn.pmtn.vnadmin.normalization`; không gọi `/parse`, `/resolve` và không thay đổi contract các API cũ. |
| D4 | Luật ổn định (loại thành phần, thứ tự, từ khóa, viết tắt, alias tỉnh) nằm trong JSON classpath `src/main/resources/vads/`. Dữ liệu hành chính lấy từ DB hiện có. Phiên bản này không thêm bảng mới. |
| D5 | Không yêu cầu dấu phẩy. Dấu phẩy/chấm phẩy là ranh giới mạnh; khi không có, parser phân đoạn bằng từ khóa (anchor), pattern mã/số và ngữ cảnh. |
| D6 | Không suy diễn khi không đủ căn cứ: phần không xác định được giữ nguyên trong `unresolvedComponents` và vẫn có mặt trong `normalizedAddress` (VADS: không xóa dữ liệu chưa xác định). |
| D7 | Không dùng AI/LLM, không geocode, không lưu kết quả. |

## 3. Contract

### Request

```json
{
  "detailAddress": "p2515a gemek 2 kđt nam an khánh",
  "fullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877"
}
```

| Trường | Bắt buộc | Ghi chú |
|---|---|---|
| `detailAddress` | có, không rỗng, tối đa 500 ký tự | Chuỗi người dùng nhập. |
| `fullAddress` | có, không rỗng, tối đa 1000 ký tự | Dùng để kiểm tra chéo. |
| `wardCode` | có | Mã ward hiện hành; số được pad 5 chữ số (`9877` → `09877`). |

### Response (HTTP 200)

```json
{
  "standard": "VADS",
  "version": "1.0",
  "rawDetailAddress": "p2515a gemek 2 kđt nam an khánh",
  "rawFullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "normalizedDetailAddress": "Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh",
  "normalizedAddress": "Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội",
  "status": "NORMALIZED",
  "components": {
    "unit": { "type": "UNIT", "label": "Căn hộ", "value": "2515A", "text": "Căn hộ 2515A",
              "raw": "p2515a", "start": 0, "end": 6, "source": "ABBREVIATION" },
    "building": { "type": "BUILDING", "label": "Tòa", "value": "Gemek 2", "text": "Tòa Gemek 2",
                  "raw": "gemek 2", "start": 7, "end": 14, "source": "CONTEXT_INFERENCE" },
    "urbanArea": { "...": "..." },
    "ward": { "code": "09877", "name": "An Khánh", "fullName": "Xã An Khánh", "prefix": "Xã" },
    "province": { "code": "01", "name": "Hà Nội", "fullName": "Thành phố Hà Nội", "prefix": "Thành phố" },
    "postalCode": "...",
    "country": "Việt Nam"
  },
  "componentList": [ "... mọi thành phần theo thứ tự xuất, kể cả thành phần trùng loại ..." ],
  "administrative": {
    "source": "WARD_CODE",
    "conversionStatus": "NOT_REQUIRED",
    "legacyAddress": null,
    "mentions": []
  },
  "warnings": [ { "code": "BUILDING_UNVERIFIED", "level": "WARNING", "field": "detailAddress",
                  "text": "gemek 2", "message": "..." } ],
  "unresolvedComponents": [],
  "sourceMetadata": { "engine": "vads-rule-based", "rulesVersion": "...", "abbreviationsVersion": "...",
                      "administrativeReference": "catalog:wards,provinces,legacy_units,ward_mappings" }
}
```

- `start`/`end`: vị trí `[start, end)` trong chuỗi **gốc** `rawDetailAddress`.
- `source` của thành phần: `KEYWORD` (từ khóa đầy đủ), `ABBREVIATION`, `PATTERN` (nhận diện theo mẫu, ví dụ số nhà đầu chuỗi), `CONTEXT_INFERENCE` (suy theo vị trí, luôn kèm cảnh báo `*_UNVERIFIED`), `ADMIN_REFERENCE` (từ catalog).
- `components` theo khóa schema VADS: `unit, room, floor, staircase, block, tower, building, kiosk, organization, villa, townhouse, plot, houseNumber, houseNumberRaw, lane, alley, street, residentialGroup, hamlet, residentialArea, urbanArea, industrialZone, functionalZone, landmark, ward, province, postalCode, country`. `houseNumberRaw` là giá trị số nhà như người dùng gõ (không kèm từ khóa). `functionalZone` gồm khu thương mại, khu du lịch, khu nghỉ dưỡng. Loại xuất hiện nhiều lần: khóa giữ thành phần đầu, `componentList` giữ đủ, kèm cảnh báo `DUPLICATE_COMPONENT` (trừ ngõ, ngách và tổ chức, vốn được phép lặp: `Ngõ 5, Ngõ 7`, `Trường Đại học A, Cơ sở 2`).

### Trạng thái

| `status` | Điều kiện |
|---|---|
| `NORMALIZED` | Mọi phần của địa chỉ chi tiết đều được nhận diện (có thể có cảnh báo mức WARNING/INFO). |
| `PARTIALLY_NORMALIZED` | Có ít nhất một thành phần nhận diện được và ít nhất một phần trong `unresolvedComponents`. |
| `UNRESOLVED` | Không nhận diện được thành phần chi tiết nào. Ward/province vẫn được trả theo `wardCode`. |

### Lỗi

| HTTP | Khi nào |
|---|---|
| 400 | Thiếu/rỗng/quá dài trường bắt buộc, JSON sai, `wardCode` không tồn tại trong catalog. Body: `{ "status": 400, "error": "Bad Request", "message": "...", "fieldErrors": { ... } }`. |

### Mã cảnh báo

| Mã | Mức | Ý nghĩa |
|---|---|---|
| `REDUNDANT_ADMIN_REMOVED` | INFO | Địa chỉ chi tiết chứa phường/xã hoặc tỉnh/thành trùng với lựa chọn; đã loại bỏ. |
| `LEGACY_ADMIN_DETECTED` | WARNING | Phát hiện đơn vị hành chính cũ (quận/huyện, phường/xã/tỉnh trước 2025); đã loại và thay bằng đơn vị theo `wardCode`. Lưu vào `administrative.legacyAddress`. |
| `ADMIN_INPUT_CONFLICT` | WARNING | Đơn vị hành chính trong chuỗi khác ward/province đã chọn. Kết quả vẫn theo `wardCode`. |
| `ADMIN_MAPPING_UNRESOLVED` | WARNING | Có tiền tố hành chính đầy đủ (Phường/Xã/Quận/...) nhưng tên không có trong danh mục. |
| `FULL_ADDRESS_MISMATCH` | INFO | Phần chi tiết trong `fullAddress` khác `detailAddress`; `detailAddress` được dùng. |
| `ABBREVIATION_AMBIGUOUS` | WARNING | Viết tắt đa nghĩa không đủ ngữ cảnh (`H. 12`, `Ng. Nguyễn Trãi`, `P. X`). |
| `SLASH_STRUCTURE_UNRESOLVED` | WARNING | Chuỗi số có `/` được giữ nguyên, không tách cấu trúc con. |
| `HOUSE_NUMBER_AMBIGUOUS` | WARNING | Có số nhưng không xác định được là số nhà hay mã khác. |
| `STREET_UNVERIFIED` | WARNING | Tên đường suy theo vị trí (sau số nhà/ngõ), chưa đối chiếu danh mục đường. |
| `BUILDING_UNVERIFIED` | WARNING | Tên tòa suy theo vị trí (sau căn hộ/phòng/tầng), chưa đối chiếu danh mục. |
| `COMPONENT_TYPE_UNRESOLVED` | WARNING | Không xác định được loại thành phần. |
| `COMPONENT_BOUNDARY_AMBIGUOUS` | WARNING | Có nhiều cách tách hợp lệ (ví dụ `Gemek 2 Nguyễn Trãi` sau căn hộ, không dấu phẩy). |
| `DUPLICATE_COMPONENT` | WARNING | Một loại thành phần xuất hiện nhiều lần. |
| `DETAIL_ADDRESS_EMPTY` | WARNING | Sau khi loại phần hành chính, địa chỉ chi tiết không còn nội dung. |
| `LANDMARK_ONLY` | INFO | Địa chỉ chi tiết chỉ có mốc địa danh. |

## 4. Pipeline

```mermaid
flowchart TD
    req[Request] --> validate[BeanValidation]
    validate --> admin["SelectedAdministrativeUnitResolver (wardCode -> ward, province)"]
    admin --> pre["VadsTextPreprocessor (NFC, khoảng trắng, giữ / - . và offset gốc)"]
    pre --> tok["VadsTokenizer (token + span)"]
    tok --> san["AdministrativeSuffixSanitizer (loại hành chính thừa/cũ/mâu thuẫn)"]
    san --> seg["VadsAddressSegmenter (anchor longest-match, dấu phẩy, pattern)"]
    seg --> rec["VadsComponentRecognizer (phân loại, viết tắt theo ngữ cảnh)"]
    rec --> val["VadsAddressValidator (trùng lặp, trạng thái)"]
    val --> fmt["VadsAddressFormatter (thứ tự cố định + ward/province từ DB)"]
    fmt --> resp[Response]
```

### Quy tắc phân đoạn khi không có dấu phẩy

1. Quét trái sang phải, tìm anchor theo longest-match trên dạng gấp (bỏ dấu, chữ thường): `căn hộ`, `phòng`, `tầng`, `tòa nhà`, `số nhà`, `ngách`, `ngõ`, `hẻm`, `kiệt`, `đường`, `phố`, `tổ dân phố`, `thôn`, `khu đô thị`, viết tắt `KĐT`, `KCN`, `TDP`, ...
2. Anchor chỉ hợp lệ khi có giá trị theo sau. Anchor loại mã (căn hộ, phòng, tầng, số nhà, nhà, lô, ...) đòi hỏi token kế tiếp có dạng mã (chứa chữ số hoặc tối đa 3 ký tự).
3. Token ngay sau anchor luôn là giá trị (`Đường số 5` không bị tách thành `Đường` + `Số nhà 5`).
4. Giá trị kiểu mã lấy đúng một token. Giá trị kiểu tên kéo dài đến anchor/dấu phẩy kế tiếp. Ngõ/ngách/hẻm/kiệt/tổ/xóm: nếu token đầu là số thì chỉ lấy số đó (`ngõ 95 nguyễn trãi` → `Ngõ 95` + phần còn lại).
5. Phần không có anchor (free span): token đầu khớp mẫu số nhà → `Số nhà`; phần còn lại phân loại theo ngữ cảnh: sau số nhà/ngõ → đường (`STREET_UNVERIFIED`); sau căn hộ/phòng/tầng/khối → tòa (`BUILDING_UNVERIFIED`); bắt đầu bằng từ khóa mốc (`gần`, `đối diện`, ...) → landmark; từ khóa tổ chức (`bệnh viện`, `trường`, `chợ`, ...) → tổ chức; còn lại → unresolved.
6. Nếu free span sau căn hộ/phòng chứa số ở giữa rồi tiếp tục chữ (`Gemek 2 Nguyễn Trãi`) thì có nhiều cách tách → giữ nguyên, cảnh báo `COMPONENT_BOUNDARY_AMBIGUOUS`.

### Quy tắc loại phần hành chính

- Tiền tố đầy đủ (`Phường`, `Xã`, `Đặc khu`, `Thị trấn`, `Quận`, `Huyện`, `Thị xã`, `Thành phố`, `Tỉnh`) + tên: loại ở bất kỳ vị trí nào; tên được đối chiếu catalog hiện hành và cũ.
- Tiền tố viết tắt (`P.`, `X.`, `Q.`, `H.`, `TX.`, `TT.`, `TP.`, `T.`): chỉ loại khi tên khớp catalog; `P` + số chỉ coi là phường khi địa chỉ không có ngữ cảnh công trình (tòa/tầng/căn hộ/khối).
- Tên trần (không tiền tố): chỉ loại khi chiếm trọn một đoạn giữa dấu phẩy (ward/province đã chọn, tên tỉnh mới/cũ, alias như `HN`, `HCM`, tên quận/huyện cũ thuộc địa bàn tỉnh đã chọn), hoặc là tên tỉnh ở cuối chuỗi và không đứng ngay sau từ khóa thành phần (`Đường Hà Nội` được giữ).
- Phân loại: trùng lựa chọn → `REDUNDANT_ADMIN_REMOVED`; đơn vị cũ → `LEGACY_ADMIN_DETECTED`; đơn vị hiện hành khác lựa chọn hoặc tỉnh cũ không thuộc tỉnh mới đã chọn → `ADMIN_INPUT_CONFLICT`.

## 5. Ngoài phạm vi

- AI/LLM, geocoding, xác minh tên đường/tòa nhà bằng danh mục, lưu audit.
- Bảng alias đường/tòa/khu đô thị theo địa bàn: sẽ cân nhắc khi có nguồn dữ liệu chính thức.
