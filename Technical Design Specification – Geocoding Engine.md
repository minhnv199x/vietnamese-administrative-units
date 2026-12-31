# Technical Design Specification (TDS)
# Geocoding Engine

| Thuộc tính | Giá trị |
|---|---|
| Tài liệu | Technical Design Specification – Geocoding Engine |
| Phiên bản | 2.4 |
| Trạng thái | Proposed — cần đối chiếu API tìm kiếm thực tế theo mục 6.2 trước khi nghiệm thu |
| Module | Geocoding Engine |
| API chính | `POST /api/v1/geocoding/resolve` |
| Input | Snapshot kết quả `POST /api/v1/addresses/normalize` (`VADS-1.2.1`) |
| Search Data Sources | OpenStreetMap (OSM), Overture — qua một API tìm kiếm nội bộ |
| Search Infrastructure | `GET /api/map/geo/address-search` |
| GIS nội bộ | `gis_wards` / `gis_provinces` trong `vietnamese_administrative_units` |
| AI Integration | Phase 1 không gọi LLM; chừa sẵn chỗ cho Phase 2 |
| Dịch vụ đặt API | Cùng service VADS (`vietnamese_administrative_units`, cổng 8080) |
| Ràng buộc | Không sửa code, contract hay pipeline chuẩn hoá địa chỉ |

---

# 0. Quyết định đã chốt

Geocoding Engine đứng sau chuẩn hoá. Engine tìm theo đối tượng địa lý, đánh giá candidate, fallback theo cấp độ, gán nhãn precision thực tế, và không bịa toạ độ.

## 0.1. Nguyên tắc đã chốt

1. Request geocoding nhận snapshot kết quả `VADS-1.2.1`.
2. Chỉ gọi `GET /api/map/geo/address-search`. Không truyền `province` và `commune`. Giới hạn kết quả bằng `bbox`.
3. Query tìm kiếm không chứa tên xã/tỉnh.
4. Địa chỉ có toà/công trình thì primary target là toà. Query bỏ căn hộ, phòng, tầng. Ghim được toà là đạt mục tiêu, `precision = BUILDING`.
5. Dùng bbox và tâm bbox để giới hạn và ưu tiên kết quả gần xã. Điểm ghim WARD phải nằm trong polygon xã.
6. Candidate ngoài biên xã bị loại. Biên lấy từ GIS nội bộ / `gis_wards.geom`.
7. VADS `UNRESOLVED` vẫn geocode theo `partialNormalized`. Không còn thành phần thì fallback WARD.
8. Geocoding Engine chỉ dùng contract Address Search API, không gọi Photon/Overture trực tiếp.
9. Phase 1 chọn candidate bằng rule-based và scoring. LLM chừa sẵn cho Phase 2, không được tạo candidate hay toạ độ.
10. Precision: `ALLEY` cao hơn `STREET`.

## 0.2. Quyết định vận hành đã chốt

| ID | Quyết định |
|---|---|
| Q1 | API geocoding đặt trong `vietnamese_administrative_units`, cùng service VADS |
| Q2 | Chỉ dùng `GET /api/map/geo/address-search`. Không truyền `province` và `commune`. Giới hạn kết quả bằng `bbox` |
| Q3 | Chỉ ghim tâm bbox khi nằm trong xã. Nếu không, dùng điểm đại diện đã kiểm tra theo mục 10.3. |
| Q4 | Khi cần biên xã: dùng GIS nội bộ / `gis_wards.geom` |
| Q5 | Xã thiếu GIS thì fallback PROVINCE |
| Q6 | VADS `UNRESOLVED` vẫn geocode theo `partialNormalized`; không còn thành phần thì fallback WARD |
| Q7 | Geocoding Engine không ghi thư viện địa chỉ/toà. Việc đó thuộc Appointment Service, làm sau |
| Q8 | Không có luồng người xác nhận pin. Kết quả chỉ để ghim bản đồ khối quản trị |
| Q9 | Phase 1 chưa gọi LLM; thiết kế sẵn interface để Phase 2 gắn vào |
| Q10 | Cơ sở như `Bệnh viện Bạch Mai` dùng precision `ORGANIZATION`, hành vi ghim giống BUILDING |
| Q11 | Có số nhà nhưng nguồn không có số nhà thì được ghim STREET, `isFallback = true` |
| Q12 | Timeout tổng phía Appointment Service: 60 giây |
| R1 | Không chỉnh sửa, không tác động code phần chuẩn hoá địa chỉ |

---

# 1. Tổng quan

## 1.1. Bối cảnh

Hệ thống đã có Address Normalization Service:

`POST /api/v1/addresses/normalize`

API này chuẩn hoá địa chỉ theo VADS, tách thành phần, cấp `addressId` / `buildingId`, trả bbox xã. API này **không geocode**. Lat/long trên `selectedLocation.address` hoặc `selectedLocation.address.building` chỉ xuất hiện khi thư viện đã có toạ độ `VERIFIED`. Hiện phần lớn bản ghi toà/địa chỉ đang `locationStatus = EMPTY`.

Vì vậy cần Geocoding Engine:

- Nhận snapshot kết quả chuẩn hoá.
- Xác định đối tượng địa lý cần tìm.
- Sinh Search Plan theo ngữ cảnh.
- Gọi Address Search API nội bộ.
- Chọn candidate phù hợp.
- Fallback khi không tìm được cấp chính xác cao.
- Trả lat/long kèm nhãn precision.

## 1.2. Mục tiêu

Xây dựng:

`POST /api/v1/geocoding/resolve`

Mục tiêu nghiệp vụ: **mọi lịch hẹn có `wardCode` hợp lệ đều được gán một vị trí**, chấp nhận nhiều cấp chính xác.

Thứ tự ưu tiên độ chính xác (cao → thấp):

1. Tòa nhà / công trình / cơ sở có tên.
2. Địa chỉ số nhà.
3. Ngõ / ngách / hẻm / kiệt.
4. Đường phố.
5. Khu đô thị / khu dân cư / khu công nghiệp / thôn xóm.
6. Phường / xã.
7. Tỉnh / thành phố — chỉ khi không có GIS xã.

Thứ tự trên là **độ chính xác**, không phải thứ tự query cố định. Chiến lược tìm kiếm phụ thuộc loại địa chỉ.

## 1.3. Nguyên tắc nghiệp vụ

API này chỉ chạy khi Appointment Service đã quyết định cần tìm vị trí. Việc dùng lat/long sẵn có trên kết quả chuẩn hoá thuộc Appointment Service, không thuộc Geocoding Engine.

### Nguyên tắc 1: Địa chỉ gắn toà / công trình thì ghim theo toà

Ví dụ:

`Căn hộ 2515A, Toà Gemek 2, Xã An Khánh, Thành phố Hà Nội`

- Đối tượng cần tìm: `Gemek 2`.
- Không tìm toạ độ riêng căn hộ `2515A`.
- Mọi căn hộ cùng toà dùng chung vị trí toà.
- Tìm được toà trong đúng xã → `precision = BUILDING`, `isFallback = false`.

Áp dụng tương tự cho tháp, khối, chung cư, cơ sở/tổ chức có tên khi đó là định danh chính.

### Nguyên tắc 2: Lấy vị trí gần đúng nhất còn lại

Khi không tìm được toà, thử cụm cha đã xác nhận trước. Các bước sau tuân theo chuỗi ở mục 13.3.

- Có số nhà + đường và tìm được điểm địa chỉ → `EXACT_ADDRESS`.
- Không có số nhà nhưng có ngõ → `ALLEY`.
- Không có ngõ nhưng có đường → `STREET`.
- Có khu đô thị / thôn → cấp khu vực tương ứng.
- Không còn đối tượng cụ thể → `WARD`.

### Nguyên tắc 3: Tách Confidence và Precision

- `confidence`: mức tin candidate đúng với đối tượng đã chọn.
- `precision`: cấp địa lý của đối tượng đã chọn.

Candidate phường/xã có thể `confidence = 0.99` nhưng `precision = WARD`.

### Nguyên tắc 4: Không tự tạo toạ độ

Toạ độ phải đến từ:

- Candidate Address Search API, hoặc
- Điểm GIS đã kiểm tra của xã hoặc tỉnh khi fallback hành chính.

LLM không được trả lat/long.

### Nguyên tắc 5: `wardCode` là neo hành chính

Phường/xã và tỉnh/thành lấy từ `wardCode` trên kết quả chuẩn hoá. Candidate phải nằm trong biên xã đó, trừ fallback tỉnh khi xã không có GIS.

### Nguyên tắc 6: Không tìm nguyên chuỗi địa chỉ làm query mặc định

`normalizedFullAddress` dùng để đối chiếu và giải thích. Query tìm kiếm được sinh từ thành phần đã tách.

---

# 2. Phạm vi chức năng

## 2.1. Trong phạm vi

- Tiếp nhận snapshot kết quả chuẩn hoá.
- Phân loại target theo thành phần VADS.
- Sinh Search Plan và query variant.
- Gọi Address Search API nội bộ.
- Chuẩn hoá, lọc, chấm điểm, chọn candidate.
- Fallback theo cấp, gồm fallback GIS xã.
- Trả lat/long, precision, provenance.
- Lưu lịch sử tìm kiếm và quyết định.

## 2.2. Ngoài phạm vi

- Chuẩn hoá lại địa chỉ.
- Đổi nghiệp vụ VADS.
- Sửa code, DTO, pipeline hay dữ liệu của `/api/v1/addresses/normalize`.
- Xây search engine OSM/Overture mới.
- Gọi `GET /api/map/geo/address-suggest` hoặc bất kỳ API nào khác trong tài liệu map_service.
- Geocode từng căn hộ/phòng.
- Gọi Google Maps / nhà cung cấp thương mại.
- Tự tạo toạ độ khi không có nguồn.
- Ghi lat/long trở lại thư viện `address` / `building`.
- Luồng người nhận lịch xác nhận hoặc kéo pin.

## 2.3. Ranh giới với Appointment Service

Appointment Service gọi `/normalize`, rồi gọi `/geocoding/resolve` khi cần tìm vị trí, rồi gắn lat/long + precision vào lịch hẹn.

Geocoding Engine không cập nhật bảng lịch hẹn. Việc bỏ qua API này khi đã có vị trí sẵn thuộc Appointment Service.

---

# 3. Tổng quan kiến trúc

## 3.1. Kiến trúc tổng thể

```mermaid
flowchart TD
    A[Appointment Service] --> B[POST /addresses/normalize]
    B --> E[POST /geocoding/resolve]
    E --> F[Input Interpreter]
    F --> G[Search Strategy Planner]
    G --> H[Address Search API]
    H --> I[Candidate Normalizer]
    I --> J[Ward Containment Filter]
    J --> K[Matcher and Scoring]
    K --> L{Đủ điều kiện chấp nhận?}
    L -->|Yes| M[Precision Classifier]
    L -->|No| N{Còn tier tìm kiếm?}
    N -->|Yes| G
    N -->|No| O[Fallback GIS xã / tỉnh]
    O --> M
    M --> P[Geocoding Result]
```

## 3.2. Thành phần

| Thành phần | Trách nhiệm |
|---|---|
| Geocoding Orchestrator | Điều phối một request resolve |
| Input Interpreter | Đọc snapshot VADS, xác định target |
| Search Strategy Planner | Sinh query theo tier |
| Address Search Client | Gọi duy nhất Address Search API |
| Candidate Normalizer | Map response search về schema chung |
| Ward Containment Filter | Loại candidate ngoài biên `wardCode` |
| Candidate Matcher / Scoring | Chấm mức phù hợp |
| Acceptance Controller | Chấp nhận hoặc chuyển tier |
| Fallback Controller | Hạ cấp đến WARD/PROVINCE |
| Precision Classifier | Gán nhãn theo candidate thực tế |
| GIS Lookup | Đọc bbox, biên, điểm đại diện xã/tỉnh |
| Geocoding Repository | Lưu request, attempt, candidate, match |

## 3.3. Vị trí triển khai

API đặt trong `vietnamese_administrative_units` vì service này đã có:

- Contract VADS.
- Thư viện `address` / `building` để đọc `addressId` / `buildingId`.
- `gis_wards`, `ST_Contains`, bbox xã.

Appointment Service chỉ gọi HTTP. Không nhúng logic search vào Appointment Service.

Geocoding là module mới trong cùng service. Được **đọc** kết quả normalize, GIS và thư viện. Không được sửa class, SQL, luật hay response của phần chuẩn hoá.

## 3.4. Phân tách với Address Search API

Geocoding Engine không gọi Photon, Nominatim, Overpass hay đọc dataset Overture.

Address Search API chịu trách nhiệm:

- Tìm trên OSM và Overture.
- Nhận `q`, `limit`, `bbox`, `lat`, `lon`.
- Trả danh sách candidate thống nhất.

Geocoding Engine chịu trách nhiệm chọn candidate cuối cùng.

---

# 4. Luồng nghiệp vụ

## 4.1. Luồng lịch hẹn

```mermaid
flowchart TD
    A[Nhận lịch hẹn mới] --> B[Normalize địa chỉ]
    B --> E[Gọi geocoding/resolve]
    E --> F[Tìm và chọn vị trí]
    F --> G[Gán lat/long + precision]
```

## 4.2. Bước 1 — Chuẩn hoá

Appointment Service gọi `/api/v1/addresses/normalize` với `detailAddress`, `fullAddress`, `wardCode`.

Giữ nguyên snapshot, bao gồm `traceId` của normalize. Geocoding sinh `requestId` riêng. Không parse lại địa chỉ. Kiểm tra cấu trúc thực nhận vì cùng `normalizationVersion` có thể có các trường tuỳ chọn khác nhau.

## 4.3. Bước 2 — Geocoding Resolve

API nhận snapshot chuẩn hoá và:

1. Validate `wardCode`.
2. Xác định target.
3. Sinh Search Plan.
4. Tìm kiếm theo tier, giới hạn trong bbox xã.
5. Lọc candidate ngoài biên xã.
6. Chấm điểm và chọn.
7. Fallback nếu chưa đạt.
8. Trả kết quả.

## 4.4. Bước 3 — Gán vị trí lịch hẹn

Lưu tối thiểu:

- `latitude`, `longitude`
- `precision`
- `confidence`
- `locationSource`
- `geocodingRequestId`
- `isFallback`
- `matchedFeature.source` + `sourceId`

Dashboard quản trị dùng lat/long để ghim bản đồ. `precision` cho biết điểm đó là toà, số nhà, đường hay xã.

Không có bước người nhận lịch xác nhận pin. Không chặn nghiệp vụ lịch hẹn vì precision thấp.

---

# 5. Contract đầu vào từ VADS

## 5.1. Trường bắt buộc để geocode

Geocoding Engine cần các trường sau từ response normalize:

| Trường | Bắt buộc | Lý do |
|---|---|---|
| `wardCode` | Có | Neo hành chính |
| `status` | Có | `NORMALIZED` hoặc `UNRESOLVED` |
| `normalizationVersion` | Có | Truy vết |
| `traceId` | Nên có | Đối soát với lần normalize |
| `normalizedDetailAddress` | Khi `NORMALIZED` | Địa chỉ chi tiết đã chuẩn |
| `normalizedFullAddress` | Khi `NORMALIZED` | Địa chỉ đầy đủ |
| `partialNormalized` | Tuỳ chọn khi `UNRESOLVED` | Thành phần còn tin được |
| `components` | Khi có | Thành phần theo khoá VADS |
| `componentList` | Khi có | Thứ tự và loại thành phần |
| `selectedLocation.address` | Tuỳ chọn | `addressId` và `building.buildingId` nếu có |
| `selectedLocation.ward` | Nên có | `bbox`, tâm bbox để gọi search |
| `warnings` | Nên có | `BUILDING_UNVERIFIED`, `STREET_UNVERIFIED`, … |

Có thể bỏ:

- `rawDetailAddress` / `rawFullAddress` nếu đã có bản chuẩn; vẫn nên giữ để audit.
- Lat/long trên `selectedLocation.address` / `building` nếu client vẫn gửi kèm.
- `sourceMetadata` nếu không dùng.

`selectedLocation` có thể vắng, chỉ có `ward` hoặc chỉ có `address`. `address.building` và các ID liên kết đều tuỳ chọn. Giữ nguyên các trường đã nhận. Khi thiếu thành phần dùng được, chuyển sang GIS theo `wardCode`.

## 5.2. Ý nghĩa `selectedLocation` đúng với VADS hiện tại

```json
{ "selectedLocation": {
  "address": {
    "addressId": 258122,
    "locationStatus": "EMPTY",
    "building": {
      "buildingId": 52123,
      "name": "Gemek 2",
      "displayName": "Toà Gemek 2",
      "buildingType": "BUILDING",
      "buildingStatus": "PENDING",
      "locationStatus": "EMPTY",
      "parentBuildingId": 3835
    }
  },
  "ward": {
    "bbox": "105.663925,20.955372,105.742777,21.011152",
    "latitude": 20.983262,
    "longitude": 105.703351
  }
} }
```

| Trường | Dùng cho geocoding |
|---|---|
| `address.addressId` | Định danh thư viện, ghi nhận |
| `address.building.buildingId` | Định danh toà |
| `address.building.name` | Tên lõi để search, ví dụ `Gemek 2` |
| `address.building.displayName` | Biến thể query, ví dụ `Toà Gemek 2` |
| `address.building.buildingType` | `PROJECT` / `COMPLEX` / `BUILDING` / `BLOCK` / `UNIT_BLOCK` |
| `address.building.parentBuildingId` | Fallback lên KĐT/cụm cha nếu có |
| `ward.bbox` | Tham số `bbox` khi gọi search |
| `ward.latitude/longitude` | Tâm bbox để ưu tiên tìm kiếm. Kiểm tra lại trước khi ghim theo mục 10.3. |

`selectedLocation.address.building` chỉ mô tả một thực thể liên kết. Nếu đây là `PROJECT` hoặc `COMPLEX` nhưng danh sách có toà con, giữ toà con làm đích.

## 5.3. Thành phần VADS dùng để lập target

Đọc `componentList[].type` trước, vì giữ thứ tự và loại trùng.

| `type` VADS | Nhóm geocoding |
|---|---|
| `UNIT`, `ROOM`, `BED`, `KIOSK`, `FLOOR` | Không đưa vào truy vấn địa lý |
| `BUILDING`, `COMPLEX` | BUILDING, phân biệt toà và cụm bằng entityType |
| `BLOCK`, `UNIT_BLOCK` | Khối, đơn nguyên. Chỉ chọn độc lập nếu phân biệt được trên bản đồ |
| `BUILDING_ACCESS` | Sảnh, cổng chỉ bổ sung ngữ cảnh |
| `KILOMETER_MARKER` | Mốc trên tuyến đường, không dùng làm số nhà |
| `ORGANIZATION` | ORGANIZATION |
| `LANDMARK` | LANDMARK — chỉ hỗ trợ, không làm target duy nhất nếu còn thành phần khác |
| `HOUSE_NUMBER`, `VILLA`, `TOWNHOUSE`, `PLOT` | EXACT_ADDRESS |
| `LANE`, `ALLEY` | ALLEY |
| `STREET` | STREET |
| `PROJECT` | URBAN_AREA |
| `SUBDIVISION` | SUB_AREA |
| `INDUSTRIAL_ZONE`, `FUNCTIONAL_ZONE` | INDUSTRIAL_ZONE |
| `HAMLET`, `NEIGHBORHOOD`, `RESIDENTIAL_GROUP`, `RESIDENTIAL_AREA` | SUB_AREA |
| `WARD`, `PROVINCE` | Chỉ làm context, không lấy từ chữ nhập |

Đọc `value` làm tên lõi, giữ `text` làm tên hiển thị. Dùng `components` để bổ sung `normalizedValue` khi đối chiếu được duy nhất. Không ghép hai mảng theo chỉ số.

| Loại trên componentList | Khoá trong components |
|---|---|
| BUILDING, COMPLEX | building[] phân biệt bằng buildingType |
| PROJECT | urbanArea[] |
| BLOCK, UNIT_BLOCK | block[], staircase[] tương ứng |
| SUBDIVISION | subArea[] |
| RESIDENTIAL_GROUP, RESIDENTIAL_AREA | neighborhood[] |
| KILOMETER_MARKER | kilometerMarker[] |

Nếu gặp loại nội bộ TOWER, URBAN_AREA, STAIRCASE, ánh xạ lần lượt sang BUILDING, PROJECT, UNIT_BLOCK khi ngữ cảnh xác nhận. Sảnh có thể xuất hiện trong building[]. Không suy loại chỉ từ khoá map.

## 5.4. Khi `status = UNRESOLVED`

Vẫn nhận request nếu có `wardCode` hợp lệ.

Các trường chuẩn hoá và `components` ở gốc có thể bị lược bỏ, trong khi `componentList` vẫn có dữ liệu.

1. Chỉ lập đích từ `partialNormalized.components` đáng tin cậy. Không dùng `unresolvedComponents`.
2. Map này có thể thiếu ID. Chỉ bổ sung liên kết từ danh sách gốc khi loại, giá trị và nguồn khớp duy nhất.
3. Nếu phần tin cậy vắng hoặc rỗng, chọn WARD theo mục 10.3, sau đó PROVINCE nếu cần.

Không từ chối geocoding chỉ vì VADS `UNRESOLVED`. Việc thay ô nhập địa chỉ vẫn theo luật VADS; việc gán vị trí lịch hẹn là bài toán khác.

---

# 6. Address Search API nội bộ

## 6.1. API được phép dùng

Chỉ một endpoint:

```text
GET http://10.17.0.26/api/map/geo/address-search
    ?q={query}
    &limit={n}
    &bbox={minLon,minLat,maxLon,maxLat}
    &lat={wardLat}
    &lon={wardLon}
```

Swagger: `http://10.17.0.26/api/map/swagger-ui/index.html`

Ràng buộc gọi:

- Không gọi `/api/map/geo/address-suggest`.
- Không gọi các API khác trong tài liệu map_service (`view-sessions`, trang bản đồ, …).
- Không truyền `province`.
- Không truyền `commune`. Hai tham số này sẽ bị bỏ ở phía search.
- Giới hạn không gian bằng `bbox` lấy từ `selectedLocation.ward.bbox`.
- Kinh độ request tên `lon`. Kinh độ response tên `lng`.
- `lat`/`lon` lấy từ tâm bbox xã, chỉ để bias kết quả gần đó.
- `q` tối đa 200 ký tự; dưới 2 ký tự trả danh sách rỗng.
- `limit` từ 1 đến 50, mặc định 8. Phase 1 dùng `limit=10`.
- Không bắt buộc `lang`, `zoom`, `layer`, `include`, `exclude`, `osm_tag`, `dedupe` ở Phase 1.
- Không cần xác thực.

Base URL cấu hình được theo môi trường. Path giữ nguyên `/api/map/geo/address-search`.

## 6.2. Response

Thành công:

```json
{
  "status": 1,
  "code": "SUCCESS",
  "message": "Success",
  "data": [
    {
      "id": "W850152430",
      "label": "Gemek Tower 2, Đường Lê Trọng Tấn, Xã An Khánh, Hà Nội",
      "lat": 21.00298805,
      "lng": 105.73197802140325,
      "name": "Gemek Tower 2",
      "houseNumber": null,
      "street": "Đường Lê Trọng Tấn",
      "neighbourhood": "Khu đô thị mới Lê Trọng Tấn Geleximco - Khu A",
      "ward": "Xã An Khánh",
      "province": "Hà Nội",
      "precision": "area",
      "source": "osm"
    }
  ]
}
```

| Field | Ý nghĩa với Geocoding Engine |
|---|---|
| `id` | Định danh candidate, giữ nguyên để truy vết |
| `label` | Chuỗi hiển thị đầy đủ |
| `lat` / `lng` | Toạ độ dùng nguyên, không chỉnh |
| `name` | Tên đối tượng; có thể `null` với điểm địa chỉ |
| `houseNumber` / `street` | Dùng khi target là số nhà / đường |
| `neighbourhood` / `ward` / `province` | Tín hiệu phụ; `ward` trên candidate không thay `wardCode` |
| `precision` | Tín hiệu nguồn: đã thấy `house`, `area`. Không phải precision cuối |
| `source` | `osm` hoặc `overture` |

Lỗi đã biết: `400 GEO_INVALID_QUERY`, `429 GEO_RATE_LIMITED`, `503 GEO_UNAVAILABLE`.

Trước nghiệm thu, đối chiếu phản hồi thật cho công trình, số nhà, đường và kết quả rỗng. Xác nhận kiểu dữ liệu, khả năng thiếu tên, số nhà, đường, mã xã, loại đối tượng và toạ độ. Mẫu trên không bảo đảm nguồn trả `featureType`. Mục 9 mô tả cách suy loại. Không dùng tên query để điền dữ liệu thiếu của candidate.

## 6.3. Quan sát thật trên dữ liệu An Khánh

Gọi với bbox xã An Khánh `09877`:

| Query | Kết quả |
|---|---|
| `Căn hộ 2515A, Toà Gemek 2` | `data = []` |
| `Gemek 2` | Có `Gemek Tower 2` (OSM), tin rao `Bán chung cư Gemek 2`, spa gắn Gemek 1 |
| `Toà Gemek 2` | Có `Gemek Tower 2`, nhưng lẫn Gemek 1 / Gemek Tower và một điểm `Phường Tây Mỗ` |
| `Gemek Tower 2` | Chỉ còn `Gemek Tower 2` |

Hệ quả thiết kế:

- Không search nguyên chuỗi có căn hộ.
- Phải sinh biến thể tên toà.
- Có kết quả search chưa đủ để chọn; phải loại tin rao, POI nhầm toà, lệch số hiệu.
- `bbox` chưa đủ để bảo đảm đúng xã. Vẫn lọc polygon `gis_wards.geom`.

## 6.4. Trách nhiệm của Geocoding Engine khi gọi search

- Luôn gửi `bbox` khi có `selectedLocation.ward.bbox`.
- Gửi kèm `lat`/`lon` tâm bbox khi có.
- Không gửi nguyên `normalizedFullAddress` làm `q` mặc định.
- Giữ nguyên `id`, `source`, `precision` của candidate.
- Không yêu cầu Search API chọn kết quả cuối.
- Không truyền `province` / `commune`.

## 6.5. Khi không có bbox xã

Nếu `selectedLocation.ward = null`:

- Tra bbox theo `wardCode` trong `gis_wards`. Nếu thiếu bbox nhưng có polygon, tìm bằng `q` rồi kiểm tra polygon.
- Lọc lại bằng `gis_wards.geom` theo `wardCode` nếu có geometry.
- Nếu GIS cũng thiếu, fallback tỉnh khi có toạ độ tỉnh.

## 6.6. Những gì Geocoding Engine không làm

- Không gọi `address-suggest`.
- Không gọi public Nominatim / Overpass.
- Không full scan Overture.
- Không gộp OSM với Overture chỉ vì trùng tên.

Hai candidate khác `source`+`id` được giữ riêng cho đến bước matching.

---

# 7. Input Interpreter

## 7.1. Mục tiêu

Xác định **primary target** và **fallback chain** từ snapshot VADS.

## 7.2. Luật chọn primary target

Áp dụng theo thứ tự, gặp luật nào khớp trước thì dừng:

1. Chọn toà cụ thể hoặc khối, đơn nguyên đủ ngữ cảnh theo mục 7.5. Nếu chỉ có `COMPLEX`, chọn cụm. Nhóm precision là `BUILDING`.
2. Không có toà, có `ORGANIZATION` → `ORGANIZATION`.
3. Có số nhà từ `HOUSE_NUMBER`, `VILLA`, `TOWNHOUSE` hoặc `PLOT` và có tên đường → `EXACT_ADDRESS`.
4. Có `LANE` hoặc `ALLEY` → `ALLEY`.
5. Có `STREET` → `STREET`.
6. `PROJECT` → `URBAN_AREA`, `SUBDIVISION` → `SUB_AREA`, `INDUSTRIAL_ZONE` hoặc `FUNCTIONAL_ZONE` → `INDUSTRIAL_ZONE`.
7. Có thôn/xóm/tổ → `SUB_AREA`.
8. Còn lại → `WARD`.

`LANDMARK` không thắng các luật trên. `Gần cầu Đông Trù` chỉ còn landmark thì target = `WARD`, landmark giữ làm tín hiệu phụ.

## 7.3. Ví dụ BUILDING

Input:

`Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội`

```json
{
  "targetType": "BUILDING",
  "primaryTarget": {
    "type": "BUILDING",
    "name": "Gemek 2",
    "displayName": "Toà Gemek 2",
    "buildingId": 52123
  },
  "ignoredForSearch": ["Căn hộ 2515A"],
  "fallbackChain": ["URBAN_AREA", "WARD"],
  "context": {
    "urbanArea": "Khu đô thị Nam An Khánh",
    "wardCode": "09877",
    "wardName": "Xã An Khánh",
    "provinceName": "Thành phố Hà Nội"
  }
}
```

## 7.4. Ví dụ EXACT_ADDRESS trong ngõ

`Số 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi`

- Primary: `EXACT_ADDRESS` / `Số 12` + `Đường Nguyễn Trãi`
- Fallback: `ALLEY` (`Ngách 34, Ngõ 95`) → `STREET` → `WARD`

## 7.5. Tên dùng để search

1. Dựng quan hệ bằng `parentBuildingId` trỏ tới `buildingId` duy nhất. Bỏ liên kết vòng, mâu thuẫn hoặc không xác minh được. Không suy cha chỉ từ thứ tự. Nếu cha vắng trong snapshot, không tự tạo tên.
2. Giữ đích cụ thể nhất trong cùng nhánh. Dùng tên thư viện khi cùng ID hoặc khớp duy nhất về loại, tên và ngữ cảnh. Nếu nhiều nhánh ngang cấp chưa phân biệt được, dùng tổ tiên chung đã xác nhận hoặc cấp địa chỉ tiếp theo.
3. Khi thiếu ID vẫn tìm theo tên và ngữ cảnh. Mã ngắn như B, B1, V1 phải đi cùng tên cha hoặc địa chỉ phân biệt được. Không chấp nhận chỉ dựa vào mã và phường.
4. Giữ số và chữ trong tên như Gemek 2, B1, V1. Loại căn hộ, phòng, tầng, giường, ki-ốt khỏi query chính. Không nâng sảnh, cổng hoặc chỉ dẫn thành công trình.

---

# 8. Search Strategy Planner

## 8.1. Mục tiêu

Sinh danh sách query có khả năng tìm ra đúng đối tượng trên Address Search API.

Đây là thành phần quyết định tỷ lệ tìm thấy. Tìm `"Căn hộ 2515A, Toà Gemek2, Xã An Khánh, Thành phố Hà Nội"` thường thất bại; tìm `"Gemek 2"`, `"Toà Gemek 2"`, `"Gemek Tower 2"` thì có candidate.

## 8.2. Ràng buộc thực thi

| Tham số | Giá trị đề xuất Phase 1 |
|---|---|
| Số query tối đa | 10 |
| `limit` mỗi lần search | 10 |
| Số candidate giữ lại sau khử trùng | 50 |
| Query chứa tên xã/tỉnh | Không |
| Chạy song song trong cùng tier | Có, tối đa 3 request |
| Early stop | Chỉ dừng khi khớp thực thể của tier hiện tại và đã xét xong các tier ưu tiên hơn |

Có kết quả search không có nghĩa đã tìm đúng đối tượng.

## 8.3. Query variant được phép

- Tên lõi: `Gemek 2`
- Tên hiển thị: `Toà Gemek 2`
- Bỏ khoảng: `Gemek2`
- Số Ả Rập / La Mã: `Gemek II`
- Tower đứng trước số cuối: `Gemek Tower 2`
- Chung cư + tên lõi khi `buildingType = COMPLEX`
- Tên + đường nếu địa chỉ có đường
- Biến thể không dấu nếu lần có dấu không ra candidate

Không bịa tên thương mại ngoài các mẫu trên.

## 8.4. Search Plan theo target

### BUILDING

Với `P2202 TÒA V1 CHUNG CƯ HOME CITY 177 TRUNG KÍNH`, VADS trả UNIT 2202, BUILDING V1, COMPLEX Home City, HOUSE_NUMBER 177 và STREET Trung Kính. Khi đã xác nhận quan hệ cha con, lập kế hoạch sau.

| Tier | Query | Điều kiện chấp nhận |
|---|---|---|
| 1 | V1 Home City, V1 Home City Trung Kính | Đúng mã và cụm |
| 2 | Home City Trung Kính | Đúng cụm cha, ghi nhận fallback |
| 3 | 177 Trung Kính | Đủ số và đường |
| 4 | Trung Kính | Đúng đường, sau đó dùng GIS nếu cần |

Không gửi P2202. Bỏ query trùng sau chuẩn hoá khoảng trắng và chữ hoa thường, bỏ query dưới hai ký tự. Giữ nguyên mã định danh. Mọi tier chia sẻ giới hạn 10 query.

Ví dụ: căn hộ + Gemek 2 + KĐT Nam An Khánh, không có đường.

| Seq | Query | Strategy | Tier |
|---|---|---|---|
| 1 | Gemek 2 | CORE_ENTITY | 1 |
| 2 | Toà Gemek 2 | DISPLAY_NAME | 1 |
| 3 | Gemek Tower 2 | NAME_VARIANT | 1 |
| 4 | Gemek2 | NAME_VARIANT | 2 |
| 5 | Khu đô thị Nam An Khánh | FALLBACK_AREA | 3 |

Không search `Căn hộ 2515A, Toà Gemek 2`. Thực tế query này trên `address-search` trả rỗng.

Nếu có đường: thêm query `Gemek 2, Nguyễn Trãi` ở tier 1.

Ưu tiên biến thể `Gemek Tower 2` vì query này trả đúng một candidate OSM `Gemek Tower 2`.

### EXACT_ADDRESS

Ví dụ: `Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi`

| Seq | Query | Strategy |
|---|---|---|
| 1 | Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi | FULL_DETAIL |
| 2 | Ngách 34, Ngõ 95, Nguyễn Trãi | REMOVE_SMALLEST |
| 4 | Ngõ 95, Nguyễn Trãi | FALLBACK_ALLEY |
| 5 | Nguyễn Trãi | FALLBACK_STREET |

Số nhà dạng `192/12/223` giữ nguyên, không tự tách thành ngõ.

Nếu `structureStatus = UNRESOLVED` vì dấu `/`, vẫn search nguyên mã; nếu không thấy thì fallback ngõ/đường.

### ALLEY

| Seq | Query |
|---|---|
| 1 | Ngõ 123 Nguyễn Trãi |
| 2 | Ngõ 123, Nguyễn Trãi |
| 3 | Nguyễn Trãi |

Ngách không kèm ngõ: thêm biến thể đổi `Ngách` → `Ngõ` cùng số, cùng đường.

### STREET

| Seq | Query |
|---|---|
| 1 | Nguyễn Trãi |
| 2 | Đường Nguyễn Trãi |

### URBAN_AREA / INDUSTRIAL_ZONE

| Seq | Query |
|---|---|
| 1 | Nam An Khánh |
| 2 | Khu đô thị Nam An Khánh |
| 3 | Vinhomes Smart City | 

Fallback cuối cùng không search tên xã; chuyển thẳng GIS WARD.

### SUB_AREA / WARD

| Seq | Query |
|---|---|
| 1 | Thôn Ngãi Cầu |
| 2 | fallback GIS WARD, không cần query `Xã An Khánh` |

Tìm tên xã trên OSM thường trả centroid hành chính kém ổn định hơn GIS nội bộ. Fallback WARD ưu tiên `gis_wards`.

## 8.5. Thực thi theo tier

1. Chạy các query cùng tier.
2. Gộp candidate, khử trùng theo `source + id`.
3. Lọc toạ độ hợp lệ, lọc ngoài biên xã.
4. Chấm điểm.
5. Dừng khi khớp đúng thực thể của tier hiện tại. Cụm cha không thể kết thúc tier tìm toà con.
6. Nếu chưa đạt, sang tier sau.
7. Hết plan thì fallback GIS.

Không dừng chỉ vì search trả về 1 candidate.

## 8.6. Metadata mỗi query

```json
{
  "tier": 1,
  "targetType": "BUILDING",
  "query": "Gemek 2",
  "queryType": "CORE_ENTITY",
  "bbox": "105.663925,20.955372,105.742777,21.011152"
}
```

---

# 9. Candidate Normalization

## 9.1. Schema nội bộ

```json
{
  "candidateId": "CAND-001",
  "source": "osm",
  "sourceId": "A:gemek:2",
  "name": "Gemek 2",
  "label": "Toà Gemek 2, An Khánh, Hà Nội",
  "houseNumber": null,
  "street": null,
  "neighbourhood": "Nam An Khánh",
  "ward": "Xã An Khánh",
  "province": "Hà Nội",
  "sourcePrecision": "area",
  "latitude": 21.0030112,
  "longitude": 105.7320374,
  "featureType": "BUILDING"
}
```

`featureType` do Geocoding Engine suy từ `name`, `houseNumber`, `street`, `sourcePrecision`, `label`. Không tin tuyệt đối `precision=house` của nguồn.

Nếu không đủ bằng chứng, đặt `featureType = UNKNOWN`. Không tự động chấp nhận ở cấp công trình hoặc số nhà khi thiếu bằng chứng bắt buộc. Ghi nhận loại nguồn và loại suy ra riêng khi có cả hai.

## 9.2. Toạ độ

Dùng nguyên `lat`/`lng` của candidate. Không nội suy, không để LLM chỉnh.

Phase 1 dùng nguyên `lat`/`lng` do `address-search` trả về.

Loại candidate khi:

- Thiếu lat/lng.
- Toạ độ `0,0`.
- Ngoài Việt Nam.

## 9.3. Khử trùng

Gộp khi cùng `source` + `id`.

Giữ riêng từng nguồn đến khi chấm điểm. Chỉ gộp trong phạm vi 40 m khi đã xác nhận cùng thực thể, cùng xã, không mâu thuẫn mã, cha hoặc địa chỉ. Giữ thông tin nguồn để đối soát.

---

# 10. Lọc biên xã

## 10.1. Vì sao bbox chưa đủ

`bbox` xã là hình chữ nhật bao ngoài. Thực tế query `Toà Gemek 2` với bbox An Khánh vẫn trả một candidate `Phường Tây Mỗ`.

## 10.2. Luật lọc

Với mỗi candidate:

1. Đọc polygon xã từ `gis_wards.geom` theo `wardCode`, hoặc gọi GIS nội bộ tương đương `ST_Contains`.
2. Nếu điểm nằm trong xã đã chọn → giữ.
3. Nếu điểm nằm ngoài → loại, ghi `OUTSIDE_WARD`.

Phase 1 dùng `ST_Contains` nghiêm ngặt. Điểm đúng trên biên không đủ điều kiện. Nếu thiếu polygon hoặc lỗi truy vấn, ghi `GIS_UNAVAILABLE`, không ghi `OUTSIDE_WARD` và không tự xác nhận candidate.

Được tái sử dụng GIS nội bộ sẵn có. Không sửa API GIS hiện tại nếu chưa cần; module geocoding có thể gọi repository/`JdbcTemplate` nội bộ theo `wardCode`.

## 10.3. Fallback WARD

1. Đọc polygon theo `wardCode`. Dùng bbox hợp lệ của cùng xã từ snapshot hoặc GIS. Tâm bbox dùng để ưu tiên tìm kiếm ngay cả khi nằm ngoài polygon.
2. Chỉ ghim tâm nếu `ST_Contains` xác nhận điểm sau làm tròn nằm trong polygon. Nếu không, dùng điểm đại diện tính trước từ bề mặt polygon, được kiểm tra trên cùng phiên bản địa giới. Với MultiPolygon, kiểm tra trên toàn bộ hình học.
3. Nếu thiếu điểm hợp lệ hoặc không thể kiểm tra, chuyển PROVINCE rồi UNRESOLVED theo mục 13.5. Không dùng tâm chưa kiểm tra.
4. Trả `source = GIS_WARDS`, `sourceId = wardCode`, `pointType = ADMIN_AREA_POINT`. Ghi cách lấy điểm vào `decision.reason`.

Trong lần rà soát, 138/3.321 tâm bbox nằm ngoài polygon xã. Kiểm thử cả hai trường hợp trong và ngoài. GIS nội bộ hiện dùng POINT(lat lon), bbox tìm kiếm theo minLon,minLat,maxLon,maxLat. Tham số tìm kiếm là lon, kết quả là lng. Chuyển đổi tại lớp tích hợp và kiểm tra bằng điểm mẫu trước khi triển khai.

---

# 11. Matching & Scoring

## 11.1. Mục tiêu

Chọn candidate đúng đối tượng. Không chọn vì search trả về đầu danh sách.

## 11.2. Hard filters

Loại candidate khi:

- Toạ độ không hợp lệ.
- Ngoài biên xã đã chọn.
- Target `BUILDING` nhưng candidate rõ ràng là đường hoặc đơn vị hành chính.
- Target `EXACT_ADDRESS` nhưng số nhà candidate khác số nhà đầu vào, sau khi chuẩn hoá `20A`/`20-A`.
- Tên candidate xung đột số hiệu: `Gemek 2` với `Gemek 1` / `Gemek 3` / `Gemek Tower 1`.
- Candidate là tin rao hoặc POI phụ khi vẫn còn candidate toà đúng số hiệu, ví dụ `Bán chung cư Gemek 2` hoặc `Nhung Spa - 2308B Gemek 1`.
- Mã toà hoặc cha đã xác định mâu thuẫn với đích của tier. Ví dụ V2 không khớp V1, B thuộc SKY Center không khớp B thuộc Imperial Plaza.
- Tên đường mâu thuẫn khi tìm số nhà. Không dùng khoảng cách, điểm tương đồng hoặc LLM để đảo quyết định loại.

Thiếu dữ liệu khác với mâu thuẫn. Nếu thiếu bằng chứng, xét lại ở tier phù hợp. Không áp dụng bộ lọc của toà con khi đánh giá một cụm cha ở tier riêng.

Không loại chỉ vì candidate thiếu tên phường.

## 11.3. Tiêu chí

| Tiêu chí | Ý nghĩa |
|---|---|
| Name Similarity | Tên / alias / biến thể |
| Type Compatibility | Đúng loại đối tượng |
| Address Match | Số nhà, đường, ngõ |
| Spatial Consistency | Trong xã, gần bias |
| Source Signal | `sourcePrecision`, độ đầy đủ field |

Phase 1 dùng so khớp đã bỏ dấu, bỏ tiền tố loại, so token. Embedding/LLM để sau.

## 11.4. Luật theo target

### BUILDING

Chấp nhận khi:

- Tên lõi khớp hoặc alias hợp lệ (`Gemek 2` ~ `Gemek Tower 2` ~ `Tòa Gemek 2`).
- Không lệch số hiệu.
- Nằm trong xã.
- featureType thuộc nhóm công trình / place / building / apartment.

`Căn hộ 2515A` trên candidate không bắt buộc. Nếu candidate là POI nằm trong toà, ví dụ shop cùng tên toà, chỉ chấp nhận khi không có candidate toà tốt hơn; precision vẫn `BUILDING` nếu điểm thuộc công trình đó, hoặc hạ tin cậy.

### EXACT_ADDRESS

Cần khớp cả số nhà và đường sau chuẩn hoá. Kiểm tra cả ngõ nếu có để phân biệt. Chỉ khớp đường thì xét STREET. Số căn hộ và mốc km không thay cho số nhà.

### ALLEY / STREET / AREA

Khớp tên + loại. Đường trùng tên ở xã khác đã bị loại bởi ward filter.

## 11.5. Trọng số khởi tạo cho BUILDING

| Tiêu chí | Trọng số |
|---|---:|
| Name Similarity | 0.40 |
| Type Compatibility | 0.20 |
| Spatial Consistency | 0.20 |
| Address Match | 0.10 |
| Source Signal | 0.10 |

Ngưỡng khởi tạo:

| Score | Quyết định |
|---|---|
| ≥ 0.86 và không mơ hồ | AUTO_ACCEPT |
| 0.70 – < 0.86 | Giữ làm ứng viên; Phase 1 không gọi LLM, Phase 2 mới có thể hỏi LLM |
| < 0.70 | Loại ở tier hiện tại |

`scoreGap` tối thiểu đề xuất là `0.08`. Chỉ bỏ qua chênh lệch khi đã xác nhận cùng thực thể theo mục 9.3. Các ngưỡng này chỉ áp dụng cho BUILDING.

Các số này là giá trị chạy thử, phải hiệu chỉnh bằng tập địa chỉ thật.

## 11.6. Chọn khi không có AUTO_ACCEPT ở tier cao

Không lấy candidate điểm cao nhất một cách mù quáng.

Chọn candidate **precision cao nhất** còn đạt ngưỡng chấp nhận của chính cấp đó. Một STREET chắc chắn tốt hơn một BUILDING sai tên.

---

# 12. LLM Evaluator

## 12.1. Phase 1

Không gọi LLM. Acceptance Controller chỉ dùng rule-based + scoring.

## 12.2. Chỗ chờ cho Phase 2

Thiết kế sẵn interface, chưa implement lời gọi model:

```text
LlmCandidateEvaluator.evaluate(target, candidates) -> Decision
```

`Decision`:

- `SELECT` + `candidateId` thuộc danh sách đã lọc
- `INCONCLUSIVE`
- `NO_MATCH`

Phase 1 gắn implementation `NoOpLlmCandidateEvaluator`: luôn trả `INCONCLUSIVE`, Orchestrator bỏ qua và tiếp tục fallback.

Phase 2 thay bằng evaluator thật. Ràng buộc giữ nguyên:

- Chỉ chọn `candidateId` đã có.
- Không tạo candidate, không tạo/sửa toạ độ.
- Không bỏ hard filter.
- Timeout thì quay về rule-based.
- Không gửi dữ liệu lịch hẹn / khách hàng.

Gọi LLM khi Phase 2 bật và:

- Hai candidate khác cụm, điểm sát nhau.
- Tên thương mại khác tên chuẩn.
- Alias khó, ví dụ `Gemek 2` với `Gemek Tower 2` nếu scoring chưa đủ chắc.

Không gọi LLM khi không có candidate.

---

# 13. Fallback Strategy

## 13.1. Mục tiêu

Hết candidate cấp cao thì hạ cấp, không trả rỗng khi còn GIS xã.

## 13.2. Precision

| Precision | Ý nghĩa |
|---|---|
| BUILDING | Toà / công trình |
| ORGANIZATION | Cơ sở / tổ chức có tên |
| EXACT_ADDRESS | Khớp số nhà và tên đường |
| ALLEY | Ngõ / ngách / hẻm / kiệt |
| STREET | Đường |
| URBAN_AREA | Khu đô thị / khu dân cư |
| INDUSTRIAL_ZONE | Khu công nghiệp |
| SUB_AREA | Thôn / xóm / tổ |
| WARD | Phường / xã |
| PROVINCE | Tỉnh / thành |
| UNKNOWN | Không gán được |

`COUNTRY` không dùng.

## 13.3. Fallback chain

**BUILDING**

```text
BUILDING → COMPLEX → EXACT_ADDRESS → ALLEY → STREET → URBAN_AREA / SUB_AREA → WARD → PROVINCE
```

Bỏ bậc trùng hoặc thiếu dữ liệu. Ưu tiên cụm cha đã xác minh trước số nhà. Nếu cha chỉ là dự án rộng, ưu tiên điểm đúng số và đường trước dự án. Không dùng số căn hộ để tạo EXACT_ADDRESS.

**ORGANIZATION**

```text
ORGANIZATION → STREET nếu có → WARD → PROVINCE
```

**EXACT_ADDRESS**

```text
EXACT_ADDRESS → ALLEY → STREET → SUB_AREA / URBAN_AREA → WARD → PROVINCE
```

**ALLEY**

```text
ALLEY → STREET → WARD → PROVINCE
```

**STREET / AREA / WARD**

Hạ dần đến WARD, rồi PROVINCE.

## 13.4. Fallback không chấp nhận candidate sai

`Gemek 2` ở tỉnh khác bị loại. Sau đó fallback KĐT hoặc xã An Khánh.

## 13.5. Bảo đảm có toạ độ

Thiếu hoặc sai `wardCode`, snapshot không đọc được hoặc thiếu trường bắt buộc thì trả HTTP 400. Xác minh mã theo danh mục hành chính, độc lập với dữ liệu hình học.

Với đầu vào hợp lệ, nếu không có kết quả cụ thể, thử điểm WARD đã kiểm tra rồi điểm GIS của tỉnh tương ứng. Có điểm hợp lệ thì trả HTTP 200 RESOLVED. Hết nguồn hợp lệ thì trả HTTP 200 UNRESOLVED, `location = null` và `precision = UNKNOWN`.

Không gán tâm Việt Nam hay toạ độ mặc định.

## 13.6. Ghi nhận fallback

```json
{
  "targetPrecision": "BUILDING",
  "precision": "WARD",
  "isFallback": true,
  "fallbackReason": "BUILDING_NOT_FOUND",
  "fallbackLevel": 2
}
```

`fallbackLevel` là số bước trong chuỗi thực tế sau khi bỏ bậc không áp dụng. Tính cả bước từ toà con lên cụm cha dù precision cùng là BUILDING. `target.type` là nhóm mục tiêu, `target.entityType` là loại cụ thể ban đầu. `matchedFeature.entityType` mô tả thực thể được chọn, còn `featureType` là loại đối tượng bản đồ. Không đổi target trong lúc fallback.

Ví dụ phần response khi chỉ tìm được cụm Home City cho toà V1

```json
{
  "target": {"type":"BUILDING","entityType":"BUILDING","name":"V1"},
  "matchedFeature": {"entityType":"COMPLEX","featureType":"BUILDING","name":"Home City"},
  "resolution": {
    "targetPrecision":"BUILDING","precision":"BUILDING",
    "isFallback":true,"fallbackLevel":1,"fallbackReason":"PARENT_BUILDING_MATCHED"
  }
}
```

---

# 14. Precision Classifier

Precision lấy từ candidate được chọn, không lấy từ query.

| Đối tượng được chọn | Precision |
|---|---|
| Toà / tháp / khối / chung cư | BUILDING |
| Cơ sở / tổ chức | ORGANIZATION |
| Điểm khớp số nhà và đường | EXACT_ADDRESS |
| Ngõ / ngách / hẻm | ALLEY |
| Đường | STREET |
| Khu đô thị | URBAN_AREA |
| Khu công nghiệp | INDUSTRIAL_ZONE |
| Thôn / xóm | SUB_AREA |
| GIS xã | WARD |
| GIS tỉnh | PROVINCE |

`pointType`:

| pointType | Khi nào |
|---|---|
| FEATURE_POINT | Điểm do Search API trả |
| ADDRESS_POINT | Candidate là điểm địa chỉ |
| ADMIN_AREA_POINT | Fallback GIS xã/tỉnh |

Tọa độ toà không phải cửa căn hộ.

---

# 15. API Specification

## 15.1. Endpoint

`POST /api/v1/geocoding/resolve`

Client không truyền query search, không chọn candidate, không truyền `targetPrecision`.

## 15.2. Request

Gửi snapshot normalize. Ví dụ rút gọn, đúng field VADS:

```json
{
  "traceId": "a1b2c3d4-....",
  "normalizationVersion": "VADS-1.2.1",
  "wardCode": "09877",
  "status": "NORMALIZED",
  "normalizedDetailAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
  "normalizedFullAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội",
  "componentList": [
    { "type": "UNIT", "label": "Căn hộ", "value": "2515A", "text": "Căn hộ 2515A" },
    { "type": "BUILDING", "label": "Toà", "value": "Gemek 2", "text": "Toà Gemek 2", "buildingId": 52123, "parentBuildingId": 3835 },
    { "type": "PROJECT", "label": "Khu đô thị", "value": "Nam An Khánh", "text": "Khu đô thị Nam An Khánh", "buildingId": 3835 }
  ],
  "selectedLocation": {
    "address": {
      "addressId": 258122,
      "locationStatus": "EMPTY",
      "building": {
        "buildingId": 52123,
        "name": "Gemek 2",
        "displayName": "Toà Gemek 2",
        "buildingType": "BUILDING",
        "locationStatus": "EMPTY",
        "parentBuildingId": 3835
      }
    },
    "ward": {
      "bbox": "105.663925,20.955372,105.742777,21.011152",
      "latitude": 20.983262,
      "longitude": 105.703351
    }
  },
  "warnings": [
    { "code": "BUILDING_UNVERIFIED", "blocksNormalized": false }
  ]
}
```

Khi `status = UNRESOLVED`, chuyển nguyên `partialNormalized` nếu có. Các ID trong mẫu chỉ để minh hoạ.

Hỗ trợ `requestId` và `Idempotency-Key`. Chỉ dùng lại khoá cho cùng payload.

## 15.3. Response — tìm được toà

```json
{
  "requestId": "GEO-20261230-00001",
  "status": "RESOLVED",
  "location": {
    "latitude": 21.00298805,
    "longitude": 105.73197802140325
  },
  "target": {
    "type": "BUILDING",
    "entityType": "BUILDING",
    "name": "Gemek 2"
  },
  "resolution": {
    "targetPrecision": "BUILDING",
    "precision": "BUILDING",
    "confidence": 0.93,
    "isFallback": false,
    "fallbackLevel": 0
  },
  "matchedFeature": {
    "name": "Gemek Tower 2",
    "entityType": "BUILDING",
    "featureType": "BUILDING",
    "source": "osm",
    "sourceId": "W850152430",
    "pointType": "FEATURE_POINT"
  },
  "decision": {
    "method": "RULE_BASED",
    "reason": "Khớp Gemek Tower 2 trong bbox/biên Xã An Khánh."
  }
}
```

Toạ độ trong ví dụ chỉ minh hoạ cấu trúc.

## 15.4. Response — fallback STREET

`precision = STREET`, `isFallback = true`. Dashboard vẫn ghim điểm này.

## 15.5. Response — fallback WARD

```json
{
  "requestId": "GEO-20261230-00003",
  "status": "RESOLVED",
  "location": {
    "latitude": 20.983262,
    "longitude": 105.703351
  },
  "target": {
    "type": "BUILDING",
    "entityType": "BUILDING",
    "name": "Gemek 2"
  },
  "resolution": {
    "targetPrecision": "BUILDING",
    "precision": "WARD",
    "confidence": 0.99,
    "isFallback": true,
    "fallbackLevel": 2,
    "fallbackReason": "BUILDING_NOT_FOUND"
  },
  "matchedFeature": {
    "name": "Xã An Khánh",
    "entityType": "WARD",
    "featureType": "WARD",
    "source": "GIS_WARDS",
    "sourceId": "09877",
    "pointType": "ADMIN_AREA_POINT"
  },
  "decision": {
    "method": "ADMINISTRATIVE_FALLBACK",
    "reason": "Không tìm được toà phù hợp trong xã, dùng điểm đại diện Xã An Khánh."
  }
}
```

## 15.6. Response — UNRESOLVED

Chỉ khi không còn neo hành chính có toạ độ.

```json
{
  "requestId": "GEO-20261230-00004",
  "status": "UNRESOLVED",
  "location": null,
  "resolution": {
    "precision": "UNKNOWN",
    "confidence": 0
  }
}
```

Áp dụng HTTP 200 và HTTP 400 theo mục 13.5.

## 15.7. Status

| Status | Ý nghĩa |
|---|---|
| RESOLVED | Có lat/long |
| UNRESOLVED | Không có lat/long hợp lệ |

Không dùng `PARTIALLY_RESOLVED`. Precision đã nói mức gần đúng.

Không có status chờ người duyệt. Precision thấp vẫn `RESOLVED` nếu đã có điểm để ghim bản đồ.

---

# 16. Processing Flow

```mermaid
flowchart TD
    A[Nhận snapshot VADS] --> B[Validate wardCode]
    B --> C[Interpret target]
    C --> F[Build Search Plan]
    F --> G[Search tier]
    G --> H[Normalize + ward filter]
    H --> I[Score]
    I --> J{Accept?}
    J -->|Yes| K[Classify precision]
    J -->|No| L{Còn query?}
    L -->|Yes| G
    L -->|No| M[GIS WARD hoặc PROVINCE]
    M --> K
    K --> N[Lưu và trả response]
```

---

# 17. Data Model

Phase 1 cần lưu đủ để giải thích một lần ghim. Có thể dùng MariaDB cùng service VADS.

## 17.1. `geocoding_request`

| Field | Mô tả |
|---|---|
| request_id | ID |
| normalization_trace_id | traceId của normalize |
| ward_code | Mã xã |
| address_id / building_id | Định danh thư viện |
| normalized_address | Địa chỉ dùng để resolve |
| target_type / target_name | Nhóm và tên đích |
| target_entity_type / matched_entity_type | Loại thực thể cần tìm và thực thể thực sự được chọn |
| status | RESOLVED / UNRESOLVED |
| precision / confidence | Kết quả |
| is_fallback / fallback_reason | Fallback |
| latitude / longitude | Toạ độ |
| created_at / completed_at | Thời gian |

## 17.2. `geocoding_search_attempt`

Mỗi query: `request_id`, `seq`, `tier`, `query`, `candidate_count`, `elapsed_ms`, `status`.

## 17.3. `geocoding_candidate`

Candidate đã chuẩn hoá + `score` + `reject_reason`.

## 17.4. `geocoding_match`

Candidate được chọn, method, reason.

## 17.5. Không ghi thư viện VADS

Geocoding Engine không ghi lat/long vào `address` hay `building`.

Appointment Service nhận kết quả resolve rồi tự lưu vị trí lịch hẹn. Việc có ghi lại thư viện hay không để sau, ngoài phạm vi API này.

Cũng không sửa response normalize để nhét kết quả geocoding vào `selectedLocation`.

---

# 18. Error Handling

| Mã | Xử lý |
|---|---|
| INVALID_INPUT | HTTP 400 |
| SEARCH_API_TIMEOUT / UNAVAILABLE | Bỏ tier search, fallback GIS nếu còn |
| NO_CANDIDATES | Sang tier sau |
| OUTSIDE_WARD | Loại candidate |
| LLM_TIMEOUT | Phase 2: bỏ LLM, dùng rule |
| GIS_UNAVAILABLE | Ghi lỗi GIS riêng, thử cấp hành chính tiếp theo |
| UNRESOLVED | HTTP 200 khi đầu vào hợp lệ và hết nguồn điểm hợp lệ |

Lỗi search không được làm mất fallback xã.

---

# 19. Performance & Reliability

| Thành phần | Timeout đề xuất |
|---|---|
| Address Search API / lần | 3–5 giây |
| GIS contains | 200 ms |
| Toàn request Phase 1 và Phase 2 | 60 giây |
| LLM Phase 2 | 5–8 giây, tối đa 1 lần/request |

Timeout tổng phía Appointment Service và Geocoding Engine là 60 giây. Phase 1 không gọi LLM. Trong 60 giây phải đủ cho tối đa 10 lần search, có song song trong tier, rồi fallback WARD nếu cần. Ở Phase 2, thời gian gọi LLM nằm trong giới hạn 60 giây của toàn request.

Theo dõi `traceId`. Đề xuất kết thúc xử lý nội bộ trong 55 giây, dành ít nhất 2 giây cuối của khoảng này cho GIS và đóng gói kết quả. Huỷ truy vấn quá hạn, bỏ qua LLM nếu không đủ thời gian, giới hạn số truy vấn đồng thời. Khi gặp HTTP 429, không thử lại ngay. Phân biệt lỗi nguồn với danh sách rỗng.

---

# 20. Logging & Monitoring

Log: requestId, wardCode, target, search plan, số candidate, candidate bị loại vì ngoài xã, điểm số, precision, fallback, latency.

Không log địa chỉ thô, số phòng, tên khách hàng, số điện thoại hoặc nội dung lịch hẹn. Giới hạn quyền đọc và thời hạn lưu snapshot. Kiểm tra ID, mã xã và bbox trước khi dùng dữ liệu từ client.

Metric quan trọng:

- `resolution_rate`
- `precision_distribution`
- `building_hit_rate`
- `ward_fallback_rate`
- `outside_ward_reject_rate`
- `search_api_latency`
- `unresolved_rate`

`ward_fallback_rate` cao nghĩa là search/plan chưa đủ tốt, không phải hệ thống đã hoàn thành mục tiêu chính xác.

---

# 21. Security

- Không gửi dữ liệu lịch hẹn sang LLM.
- `address-search` hiện không cần khoá; vẫn chỉ gọi từ backend, không để trình duyệt gọi thay Geocoding Engine.
- Giữ provenance candidate.
- Tuân thủ giấy phép OSM / Overture.

---

# 22. Testing Strategy

## 22.1. Case bắt buộc

| Nhóm | Input | Kỳ vọng |
|---|---|---|
| Building | Căn hộ 2515A, Toà Gemek 2, An Khánh | Không search nguyên chuỗi có căn hộ; chọn `Gemek Tower 2`; precision BUILDING |
| Building | Query `Toà Gemek 2` lẫn Gemek 1 và Tây Mỗ | Loại Gemek 1; loại điểm ngoài polygon An Khánh |
| Building | Hai căn hộ cùng Gemek 2 | Cùng lat/long |
| Building | Gemek 2 nhưng candidate Gemek 3 | Không nhận |
| Exact | Số 12 Nguyễn Trãi | EXACT_ADDRESS khi khớp đủ số và đường |
| Exact | Không có số nhà trên nguồn | Fallback ALLEY/STREET |
| Alley | Ngõ 95 Nguyễn Trãi | ALLEY hoặc STREET |
| Slash | Số 192/12/223 | Giữ nguyên mã khi search |
| Unresolved VADS | H. 12, Nguyễn Trãi + wardCode, có điểm xã hợp lệ | Vẫn trả vị trí, tối thiểu WARD |
| Outside ward | Candidate đúng tên nhưng ngoài xã | Loại |
| Search down | Search API timeout | Fallback WARD |
| No GIS ward | wardCode hợp lệ nhưng thiếu GIS | PROVINCE hoặc UNRESOLVED theo dữ liệu còn lại |
| V1 Home City | selectedLocation chỉ có Home City | Tìm V1 cùng cha, bỏ P2202. Nếu chỉ có cha, trả PARENT_BUILDING_MATCHED |
| Trùng mã | B hoặc B1 có cha khác nhau trong cùng xã | Không ghép theo mã hoặc theo khoảng cách 40 m |
| Thiếu ID | COMPLEX thiếu ID, cha ngoài snapshot, sảnh | Tìm theo ngữ cảnh. Không tự gán cha hoặc chọn sảnh |
| Thiếu thành phần | UNRESOLVED không có partial, chỉ có ward | Dùng GIS, không lấy đích từ danh sách chưa xác minh |
| Sai đường | Cùng số nhà, khác đường | Không trả EXACT_ADDRESS |
| Hình học | Tâm ngoài polygon, điểm trên biên, MultiPolygon | Chỉ ghim điểm đã kiểm tra nằm trong xã |
| Lỗi GIS | Mã hợp lệ, không có điểm xã hoặc tỉnh và không có kết quả khác | HTTP 200 UNRESOLVED |
| Sai đầu vào | Mã xã không hợp lệ | HTTP 400 |
| Thời gian | Tìm kiếm chậm, LLM quá hạn ở Phase 2 | Còn thời gian fallback, tổng không quá 60 giây |

## 22.2. Bộ đánh giá

Cần tập địa chỉ thật đã biết vị trí:

- Chung cư Hà Nội / HCM
- Nhà trong ngõ
- Nhà mặt đường
- KĐT
- Thôn quê
- Địa chỉ chỉ có xã
- Địa chỉ VADS UNRESOLVED

Metric ưu tiên: độ đúng của AUTO_ACCEPT và độ đúng nhãn precision. Không tối ưu `resolution_rate` bằng cách nhận candidate sai.

---

# 23. Implementation Roadmap

## Phase 1 — Resolve chạy được

- API `/api/v1/geocoding/resolve`
- Đọc snapshot VADS thật
- Target classifier
- Search Plan rule-based
- Address Search Client chỉ gọi `/api/map/geo/address-search`
- Lọc polygon `gis_wards.geom`
- Scoring luật
- Fallback WARD theo điểm đã kiểm tra tại mục 10.3
- Interface `LlmCandidateEvaluator` dạng NoOp
- Response precision + provenance
- Log cơ bản

Chưa gọi LLM. Không sửa code chuẩn hoá. Không ghi thư viện. Không có UI xác nhận pin.

## Phase 2 — Chất lượng tìm, chọn và LLM

- Query variant / alias đầy đủ hơn
- Gắn LLM evaluator thật vào interface đã chừa
- Bộ eval thật, chỉnh ngưỡng
- Tinh chỉnh loại tin rao / POI phụ

## Phase 3 — Vận hành

- Dashboard phân bố precision
- Theo dõi tỷ lệ fallback WARD

---

# 24. Acceptance Criteria

| ID | Tiêu chí | Điều kiện đạt |
|---|---|---|
| AC01 | Đọc snapshot VADS | Nhận đúng field `VADS-1.2.1` |
| AC02 | Dùng bbox xã | Dùng bbox hợp lệ khi có. Điểm ghim WARD phải nằm trong polygon |
| AC03 | Target toà | Có toà thì primary target là toà, query bỏ căn hộ |
| AC04 | Không search nguyên full address làm mặc định | Search Plan theo thành phần |
| AC05 | Một API search | Chỉ gọi `GET /api/map/geo/address-search`, không truyền `province`/`commune` |
| AC05b | Không đụng VADS | Không sửa code/contract chuẩn hoá |
| AC06 | Lọc xã | Candidate ngoài `wardCode` bị loại |
| AC07 | Fallback | Hạ cấp theo mục 13.3. Có điểm xã hợp lệ thì trả RESOLVED khi không tìm được cấp chi tiết hơn |
| AC08 | Precision | Nhãn theo đối tượng được chọn |
| AC09 | Provenance | Có source + sourceId hoặc GIS_WARDS |
| AC10 | Không bịa toạ độ | UNRESOLVED khi không còn nguồn |
| AC11 | Search lỗi | Vẫn fallback GIS nếu còn |
| AC12 | UNRESOLVED của VADS | Vẫn geocode được theo wardCode |
| AC13 | Căn hộ cùng toà | Cùng building thì cùng vị trí BUILDING |
| AC14 | Phân cấp | Khớp cha thay con phải trả hai entityType, isFallback=true và lý do |
| AC15 | Chống chọn nhầm | Không chấp nhận sai mã, sai cha hoặc sai đường dù điểm cao |
| AC16 | Tích hợp | Đối chiếu snapshot normalize và phản hồi Address Search thực tế theo mục 6.2 |
| AC17 | Timeout | Cả hai phase dùng chung giới hạn 60 giây mỗi request, bao gồm LLM |

---

# 25. Core Technical Decisions

1. Geocoding đứng sau VADS, không chuẩn hoá lại.
2. API chỉ chạy khi Appointment Service cần tìm vị trí.
3. Tâm bbox dùng để ưu tiên tìm kiếm. Kiểm tra polygon trước khi ghim.
4. API đặt cùng service VADS.
5. Chỉ gọi `GET /api/map/geo/address-search`.
6. Không truyền `province`/`commune`; phạm vi đi bằng `bbox` + polygon `gis_wards`.
7. Có toà thì ghim toà.
8. Rule-based ở Phase 1; LLM chừa sẵn cho Phase 2.
9. Acceptance Controller quyết định cuối.
10. Nếu không có điểm xã hợp lệ, thử điểm tỉnh trước khi trả UNRESOLVED.
11. Precision độc lập với confidence.
12. Không bịa toạ độ.
13. Không sửa code chuẩn hoá địa chỉ.
14. Không ghi thư viện; Appointment Service lưu vị trí lịch hẹn.
15. Không có luồng người xác nhận pin.

---

# 26. Kết luận

`/api/v1/geocoding/resolve` biến snapshot địa chỉ đã chuẩn hoá thành một điểm dùng được cho lịch hẹn.

Việc khó nằm ở chỗ lập query đúng đối tượng, chọn đúng candidate trong xã, và hạ cấp minh bạch khi dữ liệu OSM/Overture không đủ.

Hệ thống ưu tiên vị trí cụ thể nhất tìm được, luôn cố gắng trả về một điểm, và nói rõ điểm đó là toà, số nhà, ngõ, đường hay chỉ là xã.

---

# 27. Quyết định đã chốt

| ID | Nội dung | Kết luận |
|---|---|---|
| Q1 | Vị trí API | Cùng `vietnamese_administrative_units` |
| Q2 | Search API | Chỉ `GET /api/map/geo/address-search`; không truyền `province`/`commune`; lọc bằng `bbox` |
| Q3 | Fallback WARD | Tâm bbox nằm trong xã hoặc điểm đại diện đã kiểm tra theo mục 10.3 |
| Q4 | Biên xã | Dùng GIS nội bộ / `gis_wards.geom` khi cần lọc polygon |
| Q5 | Fallback PROVINCE | Có, khi xã thiếu GIS |
| Q6 | VADS `UNRESOLVED` | Vẫn geocode theo `partialNormalized`; hết thành phần thì fallback WARD |
| Q7 | Ghi thư viện | Không làm trong Geocoding Engine |
| Q8 | Xác nhận pin | Không có |
| Q9 | LLM | Chưa làm Phase 1; chừa interface cho Phase 2 |
| Q10 | ORGANIZATION | Precision riêng; hành vi ghim giống BUILDING |
| Q11 | Thiếu số nhà trên nguồn | Được ghim STREET, `isFallback = true` |
| Q12 | Timeout tổng | 60 giây |
| R1 | Code VADS | Không sửa phần chuẩn hoá |

Trước khi nghiệm thu Phase 1, kiểm tra contract thực tế theo mục 6.2 và 15, cùng bộ ca kiểm thử tại mục 22.
