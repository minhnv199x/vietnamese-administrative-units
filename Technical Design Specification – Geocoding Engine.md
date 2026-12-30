# TECHNICAL DESIGN SPECIFICATION (TDS)

# ADDRESS GEOCODING ENGINE

| Thuộc tính | Giá trị |
|---|---|
| Document ID | TDS-ADDRESS-GEOCODING-001 |
| Version | 1.0 |
| Status | Proposed |
| Module | Address Service |
| Component | Geocoding Engine |
| Data Providers | OSM, Overture Maps |
| Integration | Address Normalization Service |
| Primary Language | Vietnamese |
| Architecture | Provider-independent, rule-based first |

---

# 1. TỔNG QUAN

## 1.1. Mục tiêu

Xây dựng Geocoding Engine có khả năng tự động xác định vị trí địa lý (Latitude, Longitude) tương ứng với địa chỉ đầu vào đã được chuẩn hóa.

Hệ thống phải thực hiện được:

1. Tiếp nhận kết quả chuẩn hóa địa chỉ từ Address Normalization Service.
2. Phân tích cấu trúc và xác định đối tượng địa lý cần định vị.
3. Tự động xây dựng kế hoạch tìm kiếm phù hợp.
4. Tìm kiếm dữ liệu từ nhiều nguồn địa lý như OSM và Overture.
5. Phân tích, đối chiếu và xếp hạng các kết quả tìm kiếm.
6. Tự động lựa chọn kết quả phù hợp nhất theo các quy tắc chấp nhận.
7. Thực hiện fallback khi không tìm được vị trí ở cấp độ chính xác mong muốn.
8. Trả về tọa độ kèm mức độ chính xác, độ tin cậy, nguồn dữ liệu và thông tin giải thích.

## 1.2. Phạm vi

### Trong phạm vi

- Address Interpretation.
- Search Strategy Planning.
- Search Query Generation.
- OSM Provider Integration.
- Overture Provider Integration.
- Candidate Normalization.
- Candidate Deduplication.
- Candidate Matching & Ranking.
- Acceptance & Fallback.
- Geocoding Result Management.
- Search Cache.
- Geocoding History.
- Manual Review Support (thiết kế dữ liệu và API).

### Ngoài phạm vi phiên bản đầu

- Tự động xây dựng hoặc cập nhật dữ liệu bản đồ OSM.
- Tự xây dựng một hệ thống bản đồ nền.
- Điều hướng đường đi (Routing).
- Định vị GPS thiết bị.
- Xác định tọa độ chính xác của từng căn hộ/phòng nếu nguồn dữ liệu không cung cấp.
- Huấn luyện mô hình AI riêng.
- Tự động sửa dữ liệu địa chỉ gốc.

## 1.3. Nguyên tắc thiết kế

**P1. Tách biệt Normalization và Geocoding**

Normalization chịu trách nhiệm hiểu và chuẩn hóa địa chỉ. Geocoding chịu trách nhiệm tìm đối tượng địa lý và xác định vị trí.

**P2. Không tìm kiếm bằng nguyên chuỗi địa chỉ một cách máy móc**

Search Planner phải dựa trên loại địa chỉ, các thành phần đã nhận diện và đối tượng cần định vị.

**P3. Provider-independent**

Không để logic nghiệp vụ phụ thuộc vào cấu trúc response riêng của OSM hoặc Overture.

**P4. Không mặc định kết quả đầu tiên là kết quả đúng**

Tất cả candidate phải qua matching và acceptance.

**P5. Phân biệt Precision và Confidence**

Độ chính xác cấp vị trí và độ tin cậy khi lựa chọn vị trí là hai thuộc tính độc lập.

**P6. Có khả năng giải thích**

Mỗi kết quả được chọn phải lưu được lý do lựa chọn và quá trình tìm kiếm.

**P7. Không tự suy diễn tọa độ**

Nếu không đủ dữ liệu và bằng chứng, hệ thống phải trả về UNRESOLVED.

**P8. Tái sử dụng dữ liệu đã xác nhận**

Các công trình, khu đô thị và địa điểm đã được xác nhận phải có khả năng tái sử dụng cho những địa chỉ khác.

---

# 2. KIẾN TRÚC TỔNG THỂ

## 2.1. Architecture Overview

```text
              INPUT
                |
                v
    Address Normalization Response
                |
                v
       Geocoding Orchestrator
                |
                v
       Address Interpretation
                |
                v
        Search Strategy Planner
                |
                v
          Search Plan
                |
                v
        Candidate Retrieval
                |
         +------+------+
         |             |
         v             v
     OSM Adapter   Overture Adapter
         |             |
         +------+------+
                |
                v
      Candidate Normalization
                |
                v
      Candidate Deduplication
                |
                v
        Candidate Matching
                |
        +-------+--------+
        |       |        |
        v       v        v
       Name   Spatial   Semantic
      Match   Match     Match
        |       |        |
        +-------+--------+
                |
                v
        Candidate Ranking
                |
                v
       Acceptance Controller
                |
        +-------+--------+
        |       |        |
        v       v        v
      ACCEPT FALLBACK  REJECT
        |       |        |
        |       v        |
        |   Search Plan  |
        |   tiếp theo    |
        |                |
        +-------+--------+
                |
                v
         Geocoding Result
                |
                v
         Persistence / Cache
```

## 2.2. Các thành phần

| Component | Trách nhiệm |
|---|---|
| Geocoding Orchestrator | Điều phối toàn bộ quy trình |
| Address Interpreter | Phân tích địa chỉ, xác định target |
| Search Strategy Planner | Sinh kế hoạch và truy vấn tìm kiếm |
| Candidate Retriever | Điều phối tìm kiếm các provider |
| OSM Adapter | Tích hợp dữ liệu OpenStreetMap |
| Overture Adapter | Tích hợp dữ liệu Overture |
| Candidate Normalizer | Chuẩn hóa cấu trúc candidate |
| Candidate Deduplicator | Phát hiện candidate trùng lặp |
| Candidate Matcher | Đối chiếu địa chỉ và candidate |
| Scoring Engine | Tính điểm phù hợp |
| Acceptance Controller | Quyết định chấp nhận hoặc fallback |
| Precision Classifier | Phân loại cấp độ chính xác |
| Location Repository | Lưu trữ vị trí đã xác nhận |
| Search Cache | Tái sử dụng kết quả tìm kiếm |
| Geocoding History | Lưu lịch sử xử lý |

## 2.3. Thứ tự ưu tiên nguồn vị trí

Trước khi thực hiện tìm kiếm bên ngoài, hệ thống phải kiểm tra vị trí đã có trong dữ liệu đầu vào.

Thứ tự đề xuất:

1. Verified Location từ Normalization Response.
2. Verified Location đã lưu trong Location Repository.
3. Location Cache đã được xác nhận.
4. External Provider: OSM và Overture.
5. Fallback theo cấp độ địa chỉ.

Đây là một yêu cầu quan trọng.

Ví dụ Normalization Response có:

```json
{
  "buildingId": 1103,
  "buildingStatus": "VERIFIED",
  "locationStatus": "VERIFIED",
  "locationSource": "GGMAP",
  "latitude": 21.0030112,
  "longitude": 105.7320374
}
```

Nếu thông tin này hợp lệ và đáp ứng chính sách nguồn dữ liệu, Geocoding Engine có thể sử dụng ngay vị trí đã được xác minh, thay vì tìm kiếm lại Gemek 2 trên OSM/Overture.

Cần lưu nguồn gốc vị trí thực tế, không được ghi nhận một tọa độ GGMAP thành tọa độ OSM.

---

# 3. ADDRESS INTERPRETATION

## 3.1. Input Contract

Geocoding Engine tiếp nhận response từ Normalization Service.

Ví dụ:

```json
{
  "rawDetailAddress": "2515A, Toà Gemek2",
  "rawFullAddress": "2515A, Toà Gemek2, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877",
  "status": "NORMALIZED",
  "normalizedDetailAddress": "Căn hộ 2515A, Toà Gemek2",
  "normalizedFullAddress": "Căn hộ 2515A, Toà Gemek2, Xã An Khánh, Thành phố Hà Nội",
  "components": {},
  "selectedLocation": {},
  "administrative": {},
  "normalizationVersion": "VADS-1.2.1"
}
```

Lưu ý: Ví dụ trên lược bỏ các thành phần không cần thiết trong phần minh họa. Khi triển khai, phải sử dụng dữ liệu thực tế trong response.

## 3.2. Target Classification

Hệ thống phải xác định đối tượng chính cần tìm kiếm.

Các loại target:

| Target Type | Mô tả |
|---|---|
| BUILDING | Tòa nhà, chung cư, công trình |
| URBAN_AREA | Khu đô thị, khu dân cư |
| INDUSTRIAL_ZONE | Khu công nghiệp |
| EXACT_ADDRESS | Địa chỉ/số nhà cụ thể |
| ALLEY | Ngõ, ngách, hẻm |
| STREET | Đường phố |
| SUB_AREA | Thôn, xóm, khu vực nhỏ |
| WARD | Phường, xã |

Có thể tuỳ chỉnh theo các đối tượng khi thực hiện NORMALIZED

### Quy tắc phân loại

1. Nếu có BUILDING đã nhận diện và có thông tin đối tượng hợp lệ, ưu tiên BUILDING.
2. Nếu không có BUILDING nhưng có URBAN_AREA hoặc INDUSTRIAL_ZONE, xác định đối tượng tương ứng.
3. Nếu có HOUSE_NUMBER và STREET, xác định EXACT_ADDRESS.
4. Nếu có ALLEY, xác định ALLEY.
5. Nếu có STREET, xác định STREET.
6. Nếu không có các đối tượng trên, xác định SUB_AREA.
7. Cuối cùng mới sử dụng WARD.

Thứ tự trên là quy tắc ưu tiên xác định target ban đầu, không phải quy tắc cứng cho mọi trường hợp.

Nếu địa chỉ có nhiều đối tượng có thể định vị, hệ thống cần chọn đối tượng đại diện theo ngữ nghĩa và mục đích địa chỉ.

Mục tiêu cao nhất là gắn được vị trí gần nhất cho địa chỉ đầu vào.

## 3.3. Interpretation Output

```json
{
  "addressType": "BUILDING_ADDRESS",
  "target": {
    "type": "BUILDING",
    "name": "Gemek2",
    "normalizedName": "Gemek 2",
    "aliases": [
      "Gemek 2",
      "Chung cư Gemek 2",
      "Tòa nhà Gemek 2"
    ]
  },
  "context": {
    "unit": "2515A",
    "ward": "Xã An Khánh",
    "wardCode": "09877",
    "province": "Thành phố Hà Nội"
  },
  "precisionPolicy": {
    "targetPrecision": "BUILDING",
    "allowFallback": true,
    "fallbackOrder": [
      "URBAN_AREA",
      "STREET",
      "SUB_AREA",
      "WARD",
      "PROVINCE"
    ]
  }
}
```

Không được đưa UNIT vào target tìm kiếm khi mục tiêu là BUILDING, trừ trường hợp provider hỗ trợ tìm kiếm địa chỉ cấp căn hộ.

## 3.4. Precision Classification

Các giá trị chuẩn:

| Precision | Ý nghĩa |
|---|---|
| EXACT_ADDRESS | Số nhà/địa chỉ cụ thể |
| BUILDING | Tòa nhà/công trình |
| ALLEY | Ngõ/ngách/hẻm |
| STREET | Đường phố |
| URBAN_AREA | Khu đô thị/khu dân cư |
| SUB_AREA | Thôn/xóm/khu vực |
| WARD | Phường/xã |
| UNKNOWN | Không xác định |

Không sử dụng thứ tự enum để so sánh độ chính xác một cách máy móc.

Precision của kết quả phải phản ánh đối tượng địa lý thực tế được chọn, không phải độ chi tiết của chuỗi địa chỉ đầu vào.

---

# 4. SEARCH STRATEGY PLANNER

## 4.1. Mục tiêu

Search Strategy Planner chịu trách nhiệm sinh ra danh sách truy vấn có thứ tự ưu tiên.

Không thực hiện tìm kiếm trực tiếp tại module này.

## 4.2. Search Plan Schema

```json
{
  "planId": "SP-001",
  "targetType": "BUILDING",
  "targetName": "Gemek 2",
  "queries": [
    {
      "queryId": "Q1",
      "text": "Gemek 2",
      "strategy": "PRIMARY_NAME",
      "targetType": "BUILDING",
      "priority": 1,
      "providers": [
        "OSM",
        "OVERTURE"
      ],
      "required": true
    },
    {
      "queryId": "Q2",
      "text": "Chung cư Gemek 2",
      "strategy": "TYPE_ENRICHMENT",
      "targetType": "BUILDING",
      "priority": 2,
      "providers": [
        "OSM",
        "OVERTURE"
      ],
      "required": false
    },
    {
      "queryId": "Q3",
      "text": "Gemek 2, An Khánh, Hà Nội",
      "strategy": "ADMIN_CONTEXT",
      "targetType": "BUILDING",
      "priority": 3,
      "providers": [
        "OSM",
        "OVERTURE"
      ],
      "required": false
    }
  ]
}
```

## 4.3. Search Strategy Templates

### BUILDING

1. Primary name.
2. Name + building type.
3. Name + ward/province.
4. Known aliases.
5. Alternative spelling.

### URBAN_AREA

1. Urban area name.
2. Name + urban area type.
3. Name + ward/province.
4. Known aliases.

### INDUSTRIAL_ZONE

1. Industrial zone name.
2. Name + industrial park.
3. Name + administrative context.
4. Known aliases.

### EXACT_ADDRESS

1. House number + street + administrative context.
2. House number + street.
3. House number + alley + street.
4. Street + administrative context.
5. Street.

### ALLEY

1. Alley + street + administrative context.
2. Alley + street.
3. Street + administrative context.
4. Street.

### STREET

1. Street + ward/province.
2. Street.
3. Alternative street name.

### SUB_AREA

1. Sub-area name + ward.
2. Sub-area name + province.
3. Sub-area name.

### WARD

1. Ward name + province.
2. Ward code lookup in internal administrative master data.

## 4.4. Query Generation Rules

- Loại bỏ UNIT khỏi truy vấn BUILDING nếu không có khả năng tìm đến cấp căn hộ.
- Không lặp lại các query có cùng nội dung sau chuẩn hóa.
- Không tự ý bỏ số thứ tự của tên công trình nếu có thể làm thay đổi thực thể.
- Ưu tiên tên chuẩn và alias đã được xác nhận.
- Chỉ mở rộng query khi truy vấn trước chưa có kết quả đủ điều kiện.
- Mỗi query phải ghi nhận strategy để phục vụ phân tích hiệu quả.

## 4.5. Search Execution Policy

Search Planner tạo toàn bộ kế hoạch, nhưng Orchestrator thực thi theo từng nhóm ưu tiên.

Ví dụ:

```text
Q1: Gemek 2
    |
    v
Retrieve Candidates
    |
    v
Matching
    |
    +---- Accepted --> STOP
    |
    +---- Not Accepted
              |
              v
Q2: Chung cư Gemek 2
              |
              v
          Matching
              |
              +---- Accepted --> STOP
              |
              +---- Not Accepted
                        |
                        v
                  Q3: Admin Context
```

Các query cùng một nhóm có thể chạy song song. Không chạy đồng thời tất cả fallback khi đã có kết quả đủ điều kiện.

---

# 5. CANDIDATE RETRIEVAL

## 5.1. Provider Abstraction

Xây dựng interface chung:

```java
public interface GeocodingProvider {

    String getProviderName();

    List<GeocodingCandidate> search(
        GeocodingSearchRequest request
    );

    boolean supports(
        GeocodingTargetType targetType
    );
}
```

Các implementation:

```text
GeocodingProvider
    |
    +-- OsmGeocodingProvider
    |
    +-- OvertureGeocodingProvider
```

Provider phải chịu trách nhiệm:

- Chuyển đổi Search Request thành truy vấn riêng.
- Gọi API hoặc truy vấn dataset.
- Chuẩn hóa response về candidate.
- Xử lý lỗi provider.
- Áp dụng timeout và retry.
- Ghi nhận metadata nguồn dữ liệu.

Không đặt logic lựa chọn candidate trong provider.

### 5.2. OSM Adapter

OSM Adapter chịu trách nhiệm khai thác dữ liệu OpenStreetMap thông qua Photon được triển khai và vận hành trên hạ tầng nội bộ.

**Nguồn khai thác:**

**1. Photon – Primary Geocoding Engine**

Photon được self-host và sử dụng làm công cụ tìm kiếm chính trên dữ liệu OpenStreetMap.

Các chức năng khai thác:

- Tìm kiếm địa điểm, công trình, tòa nhà và địa chỉ theo từ khóa.
- Hỗ trợ tìm kiếm gần đúng, xử lý sai khác chính tả và autocomplete.
- Hỗ trợ tìm kiếm có giới hạn theo khu vực địa lý.
- Hỗ trợ reverse geocoding.
- Trả về danh sách candidate kèm thông tin phân loại, địa chỉ và tọa độ.

**2. OSM Raw Data – Supplementary Data Source**

Khi cần khai thác thông tin chi tiết hơn ngoài dữ liệu Photon trả về, hệ thống có thể truy vấn dữ liệu OSM đã được lưu trữ và lập chỉ mục nội bộ.

Các dữ liệu bổ sung có thể bao gồm:

- OSM Nodes, Ways, Relations.
- Các tags mô tả đối tượng.
- Geometry: Point, LineString, Polygon, MultiPolygon.
- Quan hệ giữa các đối tượng địa lý.
- Thông tin địa chỉ và phân cấp hành chính.

Việc truy vấn dữ liệu bổ sung phải thông qua adapter hoặc repository riêng, không phụ thuộc trực tiếp vào cấu trúc lưu trữ nội bộ của Photon.

**Các thuộc tính cần khai thác khi có:**

- `osm_type`, `osm_id`: định danh đối tượng OSM.
- `name`, `name:vi`, `alt_name`, `official_name`: tên và tên thay thế.
- `type`, `osm_key`, `osm_value`, `category`: phân loại đối tượng.
- `street`, `housenumber`, `postcode`: thông tin địa chỉ.
- `city`, `district`, `state`, `country`: thông tin hành chính.
- `geometry`, `coordinates`: hình học và tọa độ.
- `extent`: phạm vi không gian của đối tượng, nếu có.
- Các OSM tags bổ sung liên quan đến loại đối tượng.

**Nguyên tắc triển khai:**

- Photon là nguồn tìm kiếm candidate chính.
- Dữ liệu OSM nội bộ được sử dụng để bổ sung thông tin và xác minh candidate khi cần.
- Không phụ thuộc vào public Nominatim hoặc public Overpass API.
- Không truy cập trực tiếp database/index nội bộ của Photon từ Geocoding Engine.
- Lưu trữ nguồn dữ liệu, phiên bản dữ liệu và định danh đối tượng để đảm bảo khả năng truy vết.

## 5.3. Overture Adapter

Overture Adapter chịu trách nhiệm khai thác dữ liệu địa lý từ Overture Maps Foundation thông qua bộ dữ liệu Overture được tải về, lưu trữ và lập chỉ mục trên hạ tầng nội bộ.

Khác với Photon, Overture không phải là một geocoding API có sẵn. Geocoding Engine cần sử dụng lớp truy vấn dữ liệu nội bộ để tìm kiếm, lọc và trích xuất các đối tượng địa lý phù hợp.

### Các nguồn dữ liệu khai thác

**1. Places**

Khai thác dữ liệu địa điểm và cơ sở kinh doanh:

- Tên địa điểm, tên thay thế và thông tin định danh.
- Phân loại địa điểm (category).
- Địa chỉ và thông tin hành chính.
- Tọa độ và geometry.
- Các thuộc tính bổ sung mô tả địa điểm.

Phù hợp để tìm kiếm công trình, khu đô thị, địa điểm công cộng, cơ sở kinh doanh và các địa điểm có tên riêng.

**2. Buildings**

Khai thác dữ liệu công trình và tòa nhà:

- Định danh đối tượng (`id`).
- Geometry của công trình.
- Các thuộc tính phân loại công trình.
- Tên hoặc thông tin mô tả nếu có.
- Các thuộc tính liên quan đến chiều cao, số tầng hoặc đặc điểm công trình nếu dataset cung cấp.

Đây là nguồn dữ liệu quan trọng để xác định vị trí tòa nhà, chung cư và công trình khi địa chỉ đầu vào có thông tin tên tòa nhà.

**3. Addresses**

Khai thác dữ liệu địa chỉ:

- Số nhà và thông tin địa chỉ.
- Tên đường.
- Các thành phần địa chỉ liên quan.
- Tọa độ hoặc geometry của địa chỉ.
- Định danh đối tượng và thông tin nguồn.

Đây là nguồn ưu tiên khi cần tìm kiếm vị trí địa chỉ cụ thể, đặc biệt đối với trường hợp có số nhà và tên đường.

**4. Divisions**

Khai thác dữ liệu phân cấp hành chính và các đơn vị địa lý:

- Tên đơn vị hành chính.
- Các tên thay thế.
- Loại đơn vị địa lý.
- Geometry và phạm vi không gian.
- Quan hệ phân cấp giữa các đơn vị.

Sử dụng để đối chiếu địa chỉ hành chính, xác định phạm vi tìm kiếm và kiểm tra tính nhất quán về địa lý.

**5. Transportation**

Khai thác dữ liệu mạng lưới giao thông:

- Tên đường và tên thay thế.
- Phân loại tuyến đường.
- Geometry của tuyến đường.
- Các thuộc tính mô tả tuyến đường.

Sử dụng bổ trợ khi cần xác định vị trí đường phố, ngõ hoặc khu vực giao thông.

### Các thuộc tính cần khai thác khi có

- `id`: định danh duy nhất của đối tượng trong dataset.
- `theme`, `type`: nhóm dữ liệu và loại đối tượng.
- `names`: tên chính thức, tên thay thế và các biến thể tên.
- `categories`: thông tin phân loại địa điểm nếu có.
- `geometry`: hình học đối tượng.
- `bbox`: phạm vi không gian của đối tượng nếu có.
- `addresses`: thông tin địa chỉ liên quan nếu có.
- `sources`: thông tin nguồn gốc dữ liệu nếu có.
- Các thuộc tính chuyên biệt khác tùy theo theme và schema của dataset.

Lưu ý: Không phải tất cả theme đều có đầy đủ các thuộc tính trên. Adapter phải xử lý theo schema thực tế của từng phiên bản dataset, không giả định mọi đối tượng đều có cùng cấu trúc.

### Cơ chế khai thác dữ liệu

Dữ liệu Overture được tải về và quản lý theo phiên bản trên hạ tầng nội bộ.

Geocoding Engine truy vấn dữ liệu thông qua lớp repository/query riêng, không truy cập trực tiếp hoặc phụ thuộc vào định dạng lưu trữ vật lý của dataset.

Các yêu cầu triển khai:

- Hỗ trợ truy vấn theo tên, loại đối tượng và phạm vi địa lý.
- Hỗ trợ truy vấn không gian để lọc candidate theo khu vực.
- Có cơ chế lập chỉ mục phù hợp để tránh quét toàn bộ dataset cho mỗi request.
- Chuẩn hóa kết quả về Candidate Schema chung của Geocoding Engine.
- Lưu giữ `id`, `theme`, `type` và phiên bản dataset để đảm bảo khả năng truy vết.
- Hỗ trợ cập nhật dataset theo phiên bản mà không làm mất lịch sử kết quả geocoding.

### Nguyên tắc triển khai

- Overture là nguồn dữ liệu độc lập, bổ sung cho dữ liệu OpenStreetMap.
- Không coi Overture là một geocoding API có sẵn.
- Không thực hiện full scan dataset trong luồng xử lý request.
- Không giả định Overture luôn có dữ liệu đầy đủ cho mọi địa chỉ tại Việt Nam.
- Không gộp trực tiếp các đối tượng Overture với OSM chỉ dựa trên tên giống nhau.
- Candidate từ Overture phải được chuẩn hóa và đánh giá qua Candidate Matcher và Scoring Engine giống các nguồn dữ liệu khác.
- Theo dõi phiên bản dataset để đảm bảo tính nhất quán và khả năng tái lập kết quả.

## 5.4. Candidate Schema

Tất cả provider phải trả về cấu trúc chung:

```json
{
  "candidateId": "OSM_WAY_123456",
  "provider": "OSM",
  "providerObjectId": "way/123456",
  "sourceVersion": "2026-12",
  "name": "Chung cư Gemek 2",
  "names": [
    "Gemek 2",
    "Chung cư Gemek 2"
  ],
  "featureType": "BUILDING",
  "geometryType": "POLYGON",
  "geometry": null,
  "coordinates": {
    "latitude": 21.0030112,
    "longitude": 105.7320374
  },
  "administrative": {
    "ward": "An Khánh",
    "province": "Hà Nội"
  },
  "address": {},
  "attributes": {},
  "sourceMetadata": {}
}
```

`geometry` là dữ liệu không gian thực tế, không phải trường bắt buộc phải trả qua API công khai.

Candidate phải giữ được thông tin gốc để phục vụ kiểm tra và truy xuất.

## 5.5. Geometry Processing

| Geometry | Representative Location |
|---|---|
| POINT | Tọa độ gốc |
| POLYGON | Point on Surface |
| MULTIPOLYGON | Chọn polygon phù hợp, sau đó Point on Surface |
| LINESTRING | Điểm đại diện theo ngữ cảnh hoặc điểm gần nhất với địa chỉ tham chiếu |

Không sử dụng centroid mặc định nếu có nguy cơ tọa độ nằm ngoài polygon.

Phải phân biệt:

- FEATURE_CENTROID.
- POINT_ON_SURFACE.
- ENTRANCE_LOCATION.
- ADDRESS_POINT.

Không được tự gán ENTRANCE_LOCATION nếu provider không cung cấp dữ liệu lối vào.

---

# 6. CANDIDATE NORMALIZATION & DEDUPLICATION

## 6.1. Normalization

Chuẩn hóa các trường:

- Tên đối tượng.
- Alias.
- Loại đối tượng.
- Administrative context.
- Geometry.
- Coordinates.
- Provider identifiers.

Việc chuẩn hóa tên candidate phải dùng cùng nguyên tắc với chuẩn hóa tên trong Search Planner.

Không ghi đè dữ liệu gốc từ provider.

## 6.2. Deduplication

Mục tiêu là phát hiện nhiều candidate có thể đại diện cho cùng một thực thể.

Các tiêu chí:

1. Cùng provider object ID.
2. Cùng Overture GERS ID.
3. Tên tương đồng cao.
4. Khoảng cách địa lý phù hợp.
5. Geometry giao nhau hoặc nằm trong nhau.
6. Loại đối tượng tương thích.

Không gộp hai candidate chỉ vì tên giống nhau.

Đặc biệt:

- Place Point và Building Polygon có thể là hai representation của cùng công trình.
- Hai tòa nhà cùng tên nhưng ở vị trí khác nhau phải giữ riêng.
- Building và Urban Area phải giữ riêng, dù có quan hệ chứa nhau.

Kết quả deduplication cần duy trì các representation và nguồn dữ liệu ban đầu.

---

# 7. CANDIDATE MATCHING & RANKING

## 7.1. Matching Pipeline

```text
Candidate List
      |
      v
Hard Filter
      |
      v
Name Matching
      |
      v
Type Compatibility
      |
      v
Administrative Matching
      |
      v
Spatial Consistency
      |
      v
Semantic Matching (Optional)
      |
      v
Scoring Engine
      |
      v
Ranked Candidates
```

## 7.2. Hard Filter

Loại candidate khi có bằng chứng mâu thuẫn rõ ràng:

- Sai loại đối tượng.
- Sai tỉnh/thành phố đã xác định chắc chắn.
- Tên đối tượng không liên quan.
- Tọa độ không hợp lệ.
- Candidate nằm ngoài phạm vi địa lý hợp lý.
- Candidate không có khả năng đại diện cho target.

Không loại chỉ vì thiếu thông tin hành chính.

Dữ liệu hành chính có thể chưa được cập nhật hoặc thiếu metadata.

## 7.3. Name Matching

Thứ tự áp dụng:

1. Exact normalized match.
2. Alias exact match.
3. Token similarity.
4. Character similarity.
5. Phonetic/fuzzy similarity.
6. Embedding similarity (optional).

Các kỹ thuật có thể sử dụng:

- Jaro-Winkler.
- Levenshtein.
- Token Set Ratio.
- N-gram similarity.

Không sử dụng một thuật toán duy nhất cho tất cả trường hợp.

Ví dụ:

```text
Input: Gemek2

Candidate A: Gemek 2
Candidate B: Chung cư Gemek 2
Candidate C: Gemek Tower
Candidate D: Gemek Mall
```

Candidate A và B có thể đạt mức tương đồng tên rất cao. Candidate C cần kiểm tra thêm. Candidate D không nên được lựa chọn chỉ vì có từ Gemek.

## 7.4. Type Compatibility

Đánh giá mức phù hợp giữa target và feature type.

Ví dụ:

| Target | Candidate | Đánh giá |
|---|---|---|
| BUILDING | Building | Phù hợp |
| BUILDING | Place / Apartment | Có thể phù hợp |
| BUILDING | Street | Không phù hợp |
| URBAN_AREA | Residential Area | Phù hợp |
| STREET | Road | Phù hợp |
| STREET | Building | Không phù hợp |

Phải xây dựng mapping giữa loại target nội bộ và schema/tag của từng provider.

## 7.5. Administrative Matching

Đối chiếu:

- Ward.
- Province.
- Ward code.
- Administrative parent-child relationship.

Ưu tiên sử dụng mã đơn vị hành chính nội bộ khi có thể đối chiếu đáng tin cậy.

Không chỉ so sánh tên xã/phường bằng chuỗi text.

Nếu nguồn dữ liệu sử dụng tên hành chính cũ, phải có cơ chế ánh xạ đơn vị hành chính lịch sử.

## 7.6. Spatial Consistency

Đánh giá tính hợp lý của tọa độ:

- Candidate có nằm trong tỉnh/thành phố dự kiến không?
- Candidate có nằm trong vùng hành chính phù hợp không?
- Candidate có gần vị trí tham chiếu đã xác minh không?
- Candidate có phù hợp với quan hệ parent-child của địa điểm không?

Nếu đã có một vị trí tòa nhà VERIFIED trong Normalization Response thì có thể sử dụng làm spatial reference để đối chiếu các candidate bên ngoài.

Không được dùng khoảng cách gần làm bằng chứng duy nhất để kết luận hai đối tượng giống nhau.

## 7.7. Scoring Model

Điểm tổng hợp đề xuất:

```text
Score =
    NameScore    * WeightName
  + TypeScore    * WeightType
  + AdminScore   * WeightAdmin
  + SpatialScore * WeightSpatial
  + SourceScore  * WeightSource
```

Trọng số khởi tạo cho BUILDING:

| Factor | Weight |
|---|---:|
| Name Similarity | 0.35 |
| Type Compatibility | 0.20 |
| Administrative Match | 0.20 |
| Spatial Consistency | 0.15 |
| Source Reliability | 0.10 |
| Total | 1.00 |

Trọng số phải thay đổi theo target type.

Ví dụ EXACT_ADDRESS cần bổ sung Number Match và Address Match. STREET cần ưu tiên tên đường và loại geometry.

Nếu một factor không có dữ liệu, không được tự động coi là điểm 0 hoặc 1. Scoring Engine phải xử lý missing features bằng cách điều chỉnh trọng số hoặc đánh dấu thiếu bằng chứng.

Hard Filter luôn có quyền phủ quyết, không phụ thuộc tổng điểm.

## 7.8. Ranking Output

```json
{
  "candidateId": "OSM_WAY_123456",
  "scores": {
    "name": 0.98,
    "type": 1.0,
    "administrative": 1.0,
    "spatial": 0.95,
    "source": 0.85
  },
  "totalScore": 0.96,
  "rank": 1,
  "matchingStatus": "MATCH"
}
```

Các điểm thành phần chỉ là điểm scoring nội bộ, không mặc định là xác suất đúng.

---

# 8. ACCEPTANCE & FALLBACK CONTROLLER

## 8.1. Acceptance Status

| Status | Ý nghĩa |
|---|---|
| AUTO_ACCEPT | Đủ điều kiện tự động chấp nhận |
| REVIEW_REQUIRED | Có khả năng phù hợp nhưng cần kiểm tra |
| REJECTED | Không đủ điều kiện chấp nhận |

## 8.2. Ngưỡng khởi tạo

| Score | Decision |
|---|---|
| >= 0.90 | AUTO_ACCEPT nếu thỏa các điều kiện bổ sung |
| 0.70 - < 0.90 | REVIEW_REQUIRED |
| < 0.70 | REJECTED |

Ngưỡng này chỉ được áp dụng sau khi scoring features đã được chuẩn hóa.

Điều kiện bổ sung:

- Không có hard conflict.
- Target type phù hợp.
- Candidate có tọa độ hợp lệ.
- Không có candidate cạnh tranh gần điểm tương đương nhưng khác thực thể.
- Provider metadata đủ để truy xuất kết quả.

Nếu có hai candidate điểm cao nhưng chênh lệch nhỏ, cần chuyển REVIEW_REQUIRED.

Ví dụ:

```text
Candidate A: 0.94
Candidate B: 0.93

Score gap: 0.01

Decision: REVIEW_REQUIRED
```

Đề xuất ban đầu: sử dụng `minimumScoreGap = 0.08` cho nhóm candidate cùng target type, sau đó hiệu chỉnh bằng dữ liệu đánh giá.

## 8.3. Precision và Confidence

Kết quả bắt buộc có:

- `targetPrecision`: Độ chính xác mục tiêu.
- `resolvedPrecision`: Độ chính xác thực tế.
- `confidence`: Mức độ tin cậy của quyết định matching.
- `isFallback`: Có phải kết quả fallback không.

Ví dụ:

```json
{
  "targetPrecision": "BUILDING",
  "resolvedPrecision": "WARD",
  "confidence": 0.99,
  "isFallback": true
}
```

Confidence 0.99 ở đây chỉ có nghĩa hệ thống tự tin về việc đã xác định đúng xã An Khánh, không có nghĩa đã xác định chính xác vị trí căn hộ 2515A.

Confidence production phải được calibration từ dữ liệu đã xác nhận, không được lấy trực tiếp từ LLM hoặc Embedding similarity.

## 8.4. Fallback Policy

Fallback phải phụ thuộc target type.

Ví dụ BUILDING:

```text
BUILDING
   |
   +-- Not Found / Rejected
          |
          v
      URBAN_AREA
          |
          +-- Not Found / Rejected
                 |
                 v
              STREET
                 |
                 +-- Not Found / Rejected
                        |
                        v
                     SUB_AREA
                        |
                        +-- Not Found / Rejected
                               |
                               v
                             WARD
                               |
                               +-- Not Found
                                      |
                                      v
                                   PROVINCE
                                      |
                                      v
                                  UNRESOLVED
```

Đây là fallback template, không phải chuỗi cố định cho mọi địa chỉ.

Đối với EXACT_ADDRESS, có thể fallback từ số nhà sang ALLEY rồi STREET.

Đối với BUILDING, nếu tìm được đúng tòa nhà thì dừng, không cần tìm tiếp các cấp thấp hơn.

## 8.5. Fallback Metadata

```json
{
  "isFallback": true,
  "fallbackReason": "TARGET_NOT_FOUND",
  "fallbackFrom": "BUILDING",
  "fallbackTo": "WARD"
}
```

Phải lưu toàn bộ lịch sử các cấp đã thử.

---

# 9. AI MATCHING SERVICE (OPTIONAL)

## 9.1. Mục tiêu

AI hỗ trợ các trường hợp khó mà Rule-based Matching không thể giải quyết chắc chắn.

Không phải bước bắt buộc trong mọi request.

## 9.2. Embedding

Ứng dụng:

- Tìm các tên gọi tương đương.
- Tìm alias ngữ nghĩa.
- Tìm candidate có cách viết khác biệt.
- Mở rộng khả năng matching tên Việt/Anh.

Không sử dụng Embedding Score làm điều kiện chấp nhận độc lập.

## 9.3. LLM Reranking

Chỉ gọi khi:

- Có nhiều candidate có điểm tương đương.
- Tên khác nhau đáng kể.
- Cần đánh giá quan hệ ngữ nghĩa giữa target và candidate.
- Metadata không đầy đủ nhưng vẫn có khả năng xác định.

Input:

```json
{
  "target": {
    "type": "BUILDING",
    "name": "Gemek 2",
    "ward": "An Khánh",
    "province": "Hà Nội"
  },
  "candidates": [
    {
      "id": "A",
      "name": "Chung cư Gemek 2",
      "type": "BUILDING",
      "ward": "An Khánh"
    },
    {
      "id": "B",
      "name": "Gemek Tower",
      "type": "BUILDING",
      "ward": "An Khánh"
    }
  ]
}
```

Output:

```json
{
  "decision": "MATCH",
  "selectedCandidateId": "A",
  "reason": "Tên và loại đối tượng phù hợp với tòa nhà mục tiêu.",
  "uncertainties": []
}
```

Quy tắc:

- LLM chỉ được lựa chọn candidate có trong danh sách.
- Không được tạo candidate mới.
- Không được tự tạo tọa độ.
- Không được bỏ qua hard conflict.
- Output phải validate theo schema.
- LLM không trực tiếp quyết định AUTO_ACCEPT.

---

# 10. GEOCODING RESULT CONTRACT

## 10.1. Output Schema

```json
{
  "status": "RESOLVED",
  "targetPrecision": "BUILDING",
  "resolvedPrecision": "BUILDING",
  "confidence": 0.97,
  "isFallback": false,

  "coordinates": {
    "latitude": 21.0030112,
    "longitude": 105.7320374
  },

  "location": {
    "locationType": "BUILDING_LOCATION",
    "geometryType": "POLYGON",
    "coordinateMethod": "POINT_ON_SURFACE"
  },

  "matchedFeature": {
    "featureType": "BUILDING",
    "name": "Chung cư Gemek 2",
    "provider": "OSM",
    "providerObjectId": "way/123456"
  },

  "matching": {
    "strategy": "NAME_TYPE_ADMIN",
    "score": 0.97,
    "reason": "Tên công trình, loại đối tượng và địa bàn phù hợp."
  },

  "search": {
    "selectedQuery": "Gemek 2",
    "totalAttempts": 1,
    "totalCandidates": 3
  },

  "fallback": {
    "isFallback": false,
    "reason": null
  },

  "metadata": {
    "normalizationVersion": "VADS-1.2.1",
    "searchPlanVersion": "1.0",
    "matchingVersion": "1.0",
    "traceId": "989e679f-7bb1-48db-8ac8-cb04d0c17a15"
  }
}
```

## 10.2. Status

| Status | Ý nghĩa |
|---|---|
| RESOLVED | Đạt được precision mục tiêu |
| PARTIALLY_RESOLVED | Có vị trí nhưng phải fallback |
| UNRESOLVED | Không xác định được vị trí |
| REVIEW_REQUIRED | Cần con người xác nhận |

`REVIEW_REQUIRED` không được xem là kết quả đã tự động xác nhận.

## 10.3. Location Type

| Location Type | Ý nghĩa |
|---|---|
| ADDRESS_POINT | Điểm địa chỉ |
| BUILDING_LOCATION | Vị trí đại diện công trình |
| BUILDING_ENTRANCE | Lối vào công trình |
| STREET_LOCATION | Vị trí đại diện đường |
| AREA_CENTROID | Tâm khu vực |
| AREA_REPRESENTATIVE_POINT | Điểm đại diện nằm trong khu vực |
| WARD_LOCATION | Vị trí đại diện xã/phường |
| PROVINCE_LOCATION | Vị trí đại diện tỉnh/thành phố |

Không sử dụng tên location type để thay thế precision. Hai thuộc tính này phục vụ hai mục đích khác nhau.

---

# 11. API DESIGN

## 11.1. Geocoding API

**Endpoint**

`POST /api/v1/geocoding/resolve`

**Request**

Nhận toàn bộ Normalization Response.

Có thể hỗ trợ thêm một số tùy chọn:

```json
{
  "normalizationResult": {},
  "options": {
    "providers": [
      "OSM",
      "OVERTURE"
    ],
    "allowFallback": true,
    "allowAI": false,
    "returnCandidates": false
  }
}
```

Không bắt buộc client phải truyền lại thông tin đã có trong Normalization Response.

**Response**

Trả về Geocoding Result Contract tại mục 10.

## 11.2. Search Preview API

**Endpoint**

`POST /api/v1/geocoding/preview`

Mục đích:

- Phân tích địa chỉ.
- Sinh Search Plan.
- Không thực hiện truy vấn provider.

Dùng để kiểm tra và debug chiến lược tìm kiếm.

## 11.3. Candidate Search API

**Endpoint**

`POST /api/v1/geocoding/search`

Mục đích:

- Thực hiện tìm kiếm theo query.
- Cho phép chỉ định target type.
- Trả về candidate chuẩn hóa.

Chủ yếu phục vụ kiểm thử và quản trị.

## 11.4. Candidate Review API

**Endpoint**

`POST /api/v1/geocoding/reviews/{reviewId}/decision`

Cho phép người kiểm tra:

- Chấp nhận candidate.
- Chọn candidate khác.
- Điều chỉnh tọa độ.
- Xác nhận precision.
- Đánh dấu không có kết quả phù hợp.

Mọi quyết định phải lưu audit log.

## 11.5. API Idempotency

Geocoding Resolve cần hỗ trợ `Idempotency-Key` hoặc cơ chế tương đương.

Nếu cùng một yêu cầu được gửi lại, hệ thống không nên tạo nhiều lần xử lý trùng lặp hoặc nhiều bản ghi kết quả không cần thiết.

---

# 12. DATA MODEL

Các bảng đề xuất:

## 12.1. geocoding_requests

Lưu yêu cầu và kết quả tổng thể.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| trace_id | VARCHAR | Trace ID |
| request_hash | VARCHAR | Hash input |
| input_address | JSON | Normalization Response |
| target_type | VARCHAR | Target type |
| target_precision | VARCHAR | Precision mục tiêu |
| resolved_precision | VARCHAR | Precision thực tế |
| status | VARCHAR | Processing status |
| confidence | DECIMAL | Confidence |
| result | JSON | Geocoding result |
| created_at | DATETIME | Created time |
| completed_at | DATETIME | Completed time |

## 12.2. geocoding_search_attempts

Lưu từng lần tìm kiếm.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| request_id | BIGINT | Request reference |
| query_id | VARCHAR | Search query ID |
| query_text | VARCHAR | Query text |
| strategy | VARCHAR | Search strategy |
| target_type | VARCHAR | Target type |
| provider | VARCHAR | Provider |
| attempt_number | INT | Attempt number |
| status | VARCHAR | Search status |
| candidate_count | INT | Candidate count |
| execution_time_ms | INT | Execution time |
| created_at | DATETIME | Created time |

## 12.3. geocoding_candidates

Lưu các candidate thu thập được.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| request_id | BIGINT | Request reference |
| candidate_key | VARCHAR | Provider + object ID |
| provider | VARCHAR | OSM/Overture |
| provider_object_id | VARCHAR | Original object ID |
| feature_type | VARCHAR | Feature type |
| geometry_type | VARCHAR | Geometry type |
| name | VARCHAR | Feature name |
| names | JSON | Name variants |
| coordinates | JSON | Representative point |
| geometry | JSON | Geometry if retained |
| attributes | JSON | Original attributes |
| source_version | VARCHAR | Dataset version |
| created_at | DATETIME | Created time |

## 12.4. geocoding_matches

Lưu kết quả matching.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| request_id | BIGINT | Request reference |
| candidate_id | BIGINT | Candidate reference |
| name_score | DECIMAL | Name score |
| type_score | DECIMAL | Type score |
| admin_score | DECIMAL | Admin score |
| spatial_score | DECIMAL | Spatial score |
| source_score | DECIMAL | Source score |
| total_score | DECIMAL | Total score |
| rank | INT | Candidate rank |
| decision | VARCHAR | Decision |
| reason | TEXT | Explanation |

## 12.5. geocoding_locations

Lưu vị trí đã được xác nhận và có thể tái sử dụng.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| entity_type | VARCHAR | Entity type |
| entity_key | VARCHAR | Stable entity key |
| name | VARCHAR | Canonical name |
| precision | VARCHAR | Precision |
| latitude | DECIMAL | Latitude |
| longitude | DECIMAL | Longitude |
| geometry | JSON | Geometry if available |
| location_source | VARCHAR | Source |
| verification_status | VARCHAR | Verification status |
| source_object_id | VARCHAR | Provider ID |
| verified_at | DATETIME | Verification time |
| last_checked_at | DATETIME | Last checked |

## 12.6. location_aliases

Lưu các tên gọi thay thế đã xác nhận.

| Field | Type | Description |
|---|---|---|
| id | BIGINT | Primary key |
| location_id | BIGINT | Location reference |
| alias | VARCHAR | Alternative name |
| normalized_alias | VARCHAR | Normalized alias |
| source | VARCHAR | Alias source |
| verification_status | VARCHAR | Verification status |

## 12.7. geocoding_reviews

Lưu các yêu cầu cần kiểm tra thủ công và kết quả review.

Tất cả bảng cần có audit fields và index phù hợp.

Đối với dữ liệu geometry, ưu tiên PostGIS nếu hệ thống cần truy vấn không gian thường xuyên; không nhất thiết lưu toàn bộ geometry trong JSON.

---

# 13. CACHE STRATEGY

## 13.1. Các loại cache

**Search Cache**

Lưu kết quả truy vấn theo:

- Query normalized.
- Target type.
- Provider.
- Administrative context.
- Provider dataset version.

**Location Cache**

Lưu thực thể địa lý đã xác nhận.

Ví dụ:

```text
BUILDING: GEMEK 2
      |
      v
Verified Location
      |
      +-- Apartment 2515A
      |
      +-- Apartment 1205
      |
      +-- Apartment 1802
```

Các địa chỉ căn hộ khác nhau có thể dùng chung vị trí đại diện của tòa nhà.

**Negative Cache**

Lưu kết quả không tìm thấy trong thời gian giới hạn để tránh gọi lại provider liên tục.

Negative Cache phải có TTL ngắn hơn Verified Location Cache.

## 13.2. Cache Invalidation

Cần kiểm tra lại khi:

- Provider dataset thay đổi.
- Provider object bị xóa hoặc thay đổi.
- Location được đánh dấu không còn hợp lệ.
- Người dùng xác nhận vị trí mới.
- Thuật toán matching có thay đổi đáng kể.

Không được tự động thay thế một vị trí VERIFIED chỉ vì một lần tìm kiếm mới trả về candidate có score cao hơn.

---

# 14. ERROR HANDLING & RESILIENCE

Các nhóm lỗi:

| Error Code | Ý nghĩa |
|---|---|
| INVALID_INPUT | Input không hợp lệ |
| NORMALIZATION_NOT_READY | Chưa có kết quả chuẩn hóa |
| TARGET_NOT_IDENTIFIED | Không xác định được đối tượng mục tiêu |
| PROVIDER_TIMEOUT | Provider timeout |
| PROVIDER_UNAVAILABLE | Provider không khả dụng |
| PROVIDER_RATE_LIMITED | Bị giới hạn truy vấn |
| NO_CANDIDATES | Không có candidate |
| MATCHING_FAILED | Không thể đánh giá candidate |
| AMBIGUOUS_CANDIDATES | Có nhiều candidate không phân biệt được |
| LOW_CONFIDENCE | Không đủ độ tin cậy |
| UNRESOLVED | Không tìm được vị trí |

Quy tắc:

- Timeout một provider không được làm hỏng toàn bộ request nếu provider khác vẫn hoạt động.
- Retry chỉ áp dụng cho lỗi tạm thời.
- Có exponential backoff và jitter.
- Phải giới hạn số lần retry.
- Tôn trọng rate limit của từng provider.
- Có circuit breaker.
- Không retry các lỗi dữ liệu đầu vào.
- Lưu lại provider error trong search history.

---

# 15. PERFORMANCE & SCALABILITY

## 15.1. Nguyên tắc

- Không quét dataset Overture toàn phần trên từng request.
- Cache kết quả đã xác nhận.
- Chạy song song các provider trong cùng một search tier.
- Fallback theo từng tier, không chạy toàn bộ kế hoạch cùng lúc.
- Giới hạn số candidate xử lý trong matching.
- Chỉ gọi LLM khi thực sự cần.
- Có thể xử lý bất đồng bộ khi khối lượng request lớn.

## 15.2. Timeout Policy

Cấu hình ban đầu đề xuất:

| Component | Timeout |
|---|---:|
| Internal Cache Lookup | 100 ms |
| OSM Search | 3–5 giây |
| Overture Search Index | 3–5 giây |
| Candidate Matching | 1 giây |
| AI Reranking | 5–10 giây |

Đây là mục tiêu cấu hình ban đầu, cần benchmark theo môi trường triển khai thực tế.

Không để một provider chậm làm toàn bộ pipeline chờ vô hạn.

---

# 16. LOGGING & MONITORING

Mỗi request cần có Trace ID xuyên suốt.

Các thông tin cần log:

- Target Type.
- Target Name.
- Search Plan.
- Query thực thi.
- Provider.
- Candidate count.
- Candidate được chọn.
- Matching scores.
- Acceptance decision.
- Fallback reason.
- Total execution time.
- Provider latency.
- Cache hit/miss.

Không log dữ liệu cá nhân hoặc địa chỉ đầy đủ ở mức INFO nếu không cần thiết. Cần có chính sách phân quyền và thời gian lưu log phù hợp.

Các dashboard cần theo dõi:

| Metric | Mục đích |
|---|---|
| Geocoding Success Rate | Tỷ lệ định vị |
| Auto Accept Rate | Tỷ lệ tự động chấp nhận |
| Unresolved Rate | Tỷ lệ không xác định |
| Fallback Rate | Tỷ lệ fallback |
| Precision Distribution | Phân bố độ chính xác |
| Matching Accuracy | Độ chính xác matching |
| Provider Latency | Thời gian phản hồi |
| Provider Error Rate | Tỷ lệ lỗi |
| Cache Hit Rate | Hiệu quả cache |
| Review Rate | Tỷ lệ cần kiểm tra |

---

# 17. SECURITY & DATA GOVERNANCE

- Không truyền thông tin cá nhân không cần thiết lên provider.
- Chỉ gửi thành phần địa chỉ cần thiết cho truy vấn.
- Không gửi UNIT nếu không cần tìm đến cấp căn hộ.
- Không đưa dữ liệu nội bộ hoặc thông tin nhạy cảm vào prompt AI.
- Kiểm soát quyền truy cập Candidate Review API.
- Lưu audit log cho mọi thao tác xác nhận và điều chỉnh vị trí.
- Giữ attribution và license của nguồn dữ liệu.
- Tuân thủ chính sách sử dụng Nominatim/Overpass nếu sử dụng dịch vụ công cộng.
- Không mặc định sử dụng public endpoint cho khối lượng production lớn; cần cân nhắc self-host hoặc provider phù hợp.
- Lưu phiên bản dataset và thời điểm truy xuất để có khả năng truy vết.

---

# 18. TESTING STRATEGY

## 18.1. Unit Testing

Kiểm thử riêng:

- Address Interpreter.
- Target Classification.
- Search Planner.
- Query Generation.
- Name Matching.
- Type Matching.
- Administrative Matching.
- Scoring Engine.
- Acceptance Controller.
- Fallback Controller.
- Geometry Processing.

## 18.2. Integration Testing

Kiểm thử:

- OSM Adapter.
- Overture Adapter.
- Candidate Normalization.
- Candidate Deduplication.
- Cache.
- Repository.
- Geocoding API.

Sử dụng mock provider cho các tình huống timeout, lỗi và response không đầy đủ.

## 18.3. Evaluation Dataset

Xây dựng tập dữ liệu kiểm thử có tọa độ và precision đã được xác nhận.

Các nhóm bắt buộc:

1. Chung cư/tòa nhà.
2. Khu đô thị.
3. Khu công nghiệp.
4. Nhà riêng/số nhà.
5. Đường phố.
6. Ngõ/ngách.
7. Thôn/xóm.
8. Phường/xã.
9. Địa chỉ thiếu thông tin.
10. Địa chỉ có nhiều candidate cùng tên.
11. Địa chỉ sử dụng tên hành chính cũ.
12. Địa chỉ không tồn tại hoặc không có dữ liệu bản đồ.

## 18.4. Evaluation Metrics

- Retrieval Recall@K.
- Top-1 Accuracy.
- Matching Accuracy.
- Auto-Accept Precision.
- Resolution Rate.
- Fallback Rate.
- Unresolved Rate.
- Precision Distribution.

Ưu tiên tối ưu Auto-Accept Precision, không tối ưu Resolution Rate bằng cách chấp nhận các candidate thiếu bằng chứng.

---

# 19. IMPLEMENTATION PHASES

## Phase 1 – Core Geocoding

Mục tiêu: Hoàn thiện pipeline cơ bản.

Tasks:

1. Xây dựng Geocoding Orchestrator.
2. Xây dựng Address Interpreter.
3. Xây dựng Search Strategy Planner.
4. Định nghĩa Candidate Schema.
5. Xây dựng OSM Adapter.
6. Xây dựng Overture Adapter.
7. Xây dựng Candidate Normalizer.
8. Xây dựng Rule-based Matcher.
9. Xây dựng Scoring Engine.
10. Xây dựng Acceptance Controller.
11. Xây dựng Fallback Controller.
12. Xây dựng Geocoding Result API.

## Phase 2 – Matching Enhancement

1. Fuzzy Name Matching.
2. Alias Management.
3. Candidate Deduplication.
4. Spatial Matching.
5. Dynamic Scoring theo Target Type.
6. Search Cache.
7. Location Repository.
8. Search History.

## Phase 3 – AI Enhancement

1. Embedding Service.
2. Semantic Candidate Matching.
3. LLM Reranking.
4. Query Expansion.
5. AI Decision Logging.

## Phase 4 – Quality Improvement

1. Review API.
2. Review Dashboard.
3. Evaluation Dataset.
4. Confidence Calibration.
5. Matching Optimization.
6. Provider Data Refresh.

---

# 20. ACCEPTANCE CRITERIA

Geocoding Engine phiên bản đầu được xem là đạt yêu cầu khi đáp ứng:

**AC01 – Input**

- Nhận được đầy đủ Normalization Response.
- Xử lý được các thành phần thiếu hoặc null.
- Không thay đổi dữ liệu địa chỉ gốc.

**AC02 – Existing Verified Location**

- Kiểm tra và tái sử dụng được vị trí đã VERIFIED trong Normalization Response.
- Không nhầm lẫn nguồn dữ liệu.

**AC03 – Interpretation**

- Xác định được target type.
- Xác định được target name.
- Xác định được precision mục tiêu.

**AC04 – Search Planning**

- Sinh query phù hợp với từng loại địa chỉ.
- Không sử dụng nguyên chuỗi full address một cách mặc định.
- Có priority và fallback strategy.

**AC05 – Provider Integration**

- Có thể tìm kiếm từ OSM và Overture.
- Không phụ thuộc vào response riêng của từng provider.
- Có khả năng xử lý lỗi độc lập.

**AC06 – Candidate Matching**

- Có Hard Filter.
- Có Name Matching.
- Có Type Compatibility.
- Có Administrative Matching.
- Có Scoring và Ranking.

**AC07 – Acceptance**

- Không mặc định chọn candidate đầu tiên.
- Có AUTO_ACCEPT, REVIEW_REQUIRED và REJECTED.
- Có xử lý trường hợp nhiều candidate gần điểm nhau.

**AC08 – Fallback**

- Fallback theo target type.
- Lưu đầy đủ lịch sử fallback.
- Không tự động hạ cấp mà không ghi nhận.

**AC09 – Result**

- Trả tọa độ hợp lệ khi đã xác định được vị trí.
- Có Precision và Confidence.
- Có nguồn dữ liệu và provider object ID.
- Phân biệt RESOLVED, PARTIALLY_RESOLVED và UNRESOLVED.

**AC10 – Traceability**

- Truy xuất được Search Plan.
- Truy xuất được candidate.
- Truy xuất được lý do lựa chọn.
- Truy xuất được phiên bản thuật toán và dữ liệu.

---

# 21. CÁC QUYẾT ĐỊNH KỸ THUẬT CẦN GIỮ NGUYÊN

1. Geocoding Engine là module độc lập sau Normalization Service.
2. Search Planner không gọi provider trực tiếp.
3. Provider Adapter không thực hiện matching nghiệp vụ.
4. Candidate Matching không tự sinh query.
5. Acceptance Controller kiểm soát toàn bộ quyết định chấp nhận.
6. Precision và Confidence phải được lưu độc lập.
7. Không tự suy diễn tọa độ khi không có dữ liệu.
8. AI không được tự tạo candidate hoặc tọa độ.
9. Tất cả quyết định matching phải truy vết được.
10. Verified Location phải được tái sử dụng và bảo vệ khỏi việc ghi đè không có căn cứ.

---

# 22. KẾT QUẢ KỲ VỌNG

Sau khi hoàn thành, Address Service có hai năng lực độc lập:

**Address Normalization**

Đầu vào địa chỉ thô → Địa chỉ chuẩn hóa + Components + Administrative Information.

**Address Geocoding**

Normalization Response → Search Plan → Candidates → Matching → Acceptance/Fallback → Coordinates + Precision + Confidence.

Hai chức năng có thể được gọi độc lập hoặc kết hợp thành một luồng xử lý tổng thể:

```text
Raw Address
     |
     v
Address Normalization
     |
     v
Geocoding Engine
     |
     v
Verified / Partially Resolved Location
     |
     v
Business Applications
```

Geocoding Engine phải được thiết kế theo hướng mở rộng nguồn dữ liệu, cải tiến thuật toán matching và bổ sung AI mà không ảnh hưởng đến hợp đồng API của Normalization Service hiện tại.

**END OF DOCUMENT**
