# VADS — Chuẩn hoá địa chỉ Việt Nam

Tài liệu lưu trữ duy nhất về **VADS** (Vietnamese Address Data Standard) và **luồng chuẩn hoá dữ liệu đầu vào** trong dịch vụ `vietnamese_administrative_units`.

Đối tượng đọc: nghiệp vụ, tích hợp client, vận hành, kiểm thử, phát triển. Tài liệu mô tả **hành vi đang chạy** của hệ thống.

| Thuộc tính | Giá trị đang triển khai |
|---|---|
| Tiêu chuẩn | VADS |
| Phiên bản hợp đồng API | `VADS-1.2.1` (`normalizationVersion`) |
| Phiên bản luật | `1.0.21` (`sourceMetadata.rulesVersion`) |
| Phiên bản từ điển viết tắt | `1.0.8` (`sourceMetadata.abbreviationsVersion`) |
| Engine | `vads-rule-based` — luật + danh mục |
| Cấu trúc hành chính | Hai cấp từ 01/07/2025: xã/phường/đặc khu → tỉnh/thành phố |
| Nguồn hành chính có thẩm quyền | `wardCode` người dùng chọn trên form |
| API chuẩn hoá | `POST /api/v1/addresses/normalize` |
| API gợi ý khi đang nhập | `GET /api/v1/addresses/autocomplete` |
| Cổng mặc định | `http://localhost:8080` |

---

## Mục lục

1. [Tổng quan](#1-tổng-quan)
2. [Nguyên tắc VADS đã triển khai](#2-nguyên-tắc-vads-đã-triển-khai)
3. [Cấu trúc và thứ tự địa chỉ](#3-cấu-trúc-và-thứ-tự-địa-chỉ)
4. [Danh mục thành phần](#4-danh-mục-thành-phần)
5. [Viết tắt và ngữ cảnh](#5-viết-tắt-và-ngữ-cảnh)
6. [Số nhà, mã định danh, dấu `/`](#6-số-nhà-mã-định-danh-dấu-)
7. [Đơn vị hành chính](#7-đơn-vị-hành-chính)
8. [Chuẩn hoá dữ liệu đầu vào](#8-chuẩn-hoá-dữ-liệu-đầu-vào)
9. [API chuẩn hoá](#9-api-chuẩn-hoá)
10. [API gợi ý khi đang nhập](#10-api-gợi-ý-khi-đang-nhập)
11. [Thư viện địa chỉ, toà nhà, thành phần](#11-thư-viện-địa-chỉ-toà-nhà-thành-phần)
12. [Ví dụ đầy đủ](#12-ví-dụ-đầy-đủ)
13. [Hướng dẫn tích hợp client](#13-hướng-dẫn-tích-hợp-client)
14. [Cảnh báo, trạng thái, lỗi](#14-cảnh-báo-trạng-thái-lỗi)
15. [Ngoài phạm vi](#15-ngoài-phạm-vi)
16. [Nguồn luật và phiên bản](#16-nguồn-luật-và-phiên-bản)

---

## 1. Tổng quan

### 1.1. VADS trong hệ thống này là gì

VADS quy định cách nhận diện, viết lại và sắp xếp **địa chỉ chi tiết** người dùng gõ: căn hộ, phòng, tầng, toà, số nhà, ngõ, ngách, đường, thôn, khu đô thị, cơ sở, mốc địa danh.

Hệ thống **không** tự suy ra phường/xã từ chuỗi nhập. Form đã có dropdown hành chính. `wardCode` là nguồn sự thật. Tên phường/xã và tỉnh/thành trong kết quả luôn lấy từ danh mục hiện hành theo mã đó.

Hai việc VADS làm trên form nhập địa chỉ:

| Luồng | Khi nào chạy | Việc chính |
|---|---|---|
| **Gợi ý (autocomplete)** | Người dùng đang gõ | Đề xuất địa chỉ / đường / toà / thành phần đã lưu, chữ điền form là dạng chuẩn |
| **Chuẩn hoá (normalize)** | Người dùng gửi form, hoặc sau khi chọn gợi ý | Viết lại địa chỉ chi tiết theo VADS, gắn `addressId`, gắn toà nếu có, trả bbox xã/phường |

Hai luồng dùng chung từ điển VADS và thư viện đã lưu. Autocomplete **không** chạy toàn bộ pipeline chuẩn hoá. Normalize **không** phụ thuộc việc người dùng đã chọn gợi ý hay chưa.

### 1.2. Bài toán form

Form gồm ba phần:

1. Ô tự do **địa chỉ chi tiết** (`detailAddress`) — số nhà, ngõ, đường, toà, khu đô thị…
2. Dropdown **phường/xã + tỉnh/thành**, trả `wardCode`.
3. **Địa chỉ đầy đủ** (`fullAddress`) do client nối từ hai phần trên, dùng để đối chiếu.

Người dùng thường:

- Viết tắt: `p2515a`, `kđt`, `tp hà nội`
- Bỏ dấu phẩy: `số 12 ngách 34 ngõ 95 nguyễn trãi`
- Dùng tên hành chính cũ: `Quận 1`, `Phường Bến Nghé`
- Gõ thừa phường/tỉnh vào ô chi tiết
- Dùng `-` / `_` / `.` như dấu tách trường
- Thêm ghi chú: `(gọi trước 15 phút)`

VADS đưa các cách viết đó về một chuỗi ổn định, tách thành phần, và cấp định danh thư viện để lịch hẹn / dẫn đường dùng lại.

### 1.3. Luồng tổng thể trên form

```text
Người dùng chọn wardCode
        │
        ▼
Đang gõ ──► GET /addresses/autocomplete
        │         │
        │         └─► chọn một dòng ──► điền detailAddress (+ wardCode của dòng gợi ý)
        ▼
Gửi form ──► POST /addresses/normalize
                  │
                  ├─ chuẩn hoá chuỗi theo VADS
                  ├─ cấp / tái sử dụng addressId
                  ├─ gắn buildingId nếu nhận ra toà
                  └─ trả bbox xã/phường nếu có GIS
```

### 1.4. Những gì VADS làm và không làm

**Làm**

- Giữ nguyên chuỗi gốc trong response (`rawDetailAddress`, `rawFullAddress`).
- Nhận diện thành phần theo từ khoá, viết tắt, mẫu mã, ngữ cảnh vị trí.
- Viết đầy đủ viết tắt đã xác định được nghĩa.
- Sắp xếp thành phần theo thứ tự cố định.
- Loại phần hành chính khỏi địa chỉ chi tiết; gắn lại phường/tỉnh từ `wardCode`.
- Giữ phần chưa xác định được, không xoá, không đoán.
- Cấp `addressId` cho mọi request hợp lệ.
- Tạo / khớp toà trong thư viện khi nhận ra thành phần toà / KĐT / khối.

**Không làm**

- Không dùng AI/LLM để bịa số nhà, tên đường, tên phường.
- Không geocode trong pipeline chuẩn hoá.
- Không lấy toạ độ căn hộ.
- Không đổi `wardCode` theo chữ người dùng gõ.
- Không tách `192/12/223` thành số nhà / ngách / ngõ khi thiếu căn cứ.
- Không đưa Quốc gia vào chuỗi địa chỉ đầu ra (`includeCountryInAddress = false`).

### 1.5. Quan hệ với các API khác của dịch vụ

| Nhu cầu | API |
|---|---|
| Dropdown tỉnh / xã mới | `/api/v1/current/...` |
| Free-text chưa biết mới hay cũ, chưa có `wardCode` | `/api/v1/resolve` hoặc `/resolve/compact` |
| Đã chọn phường/xã, cần chuẩn hoá địa chỉ chi tiết | `/api/v1/addresses/normalize` |
| Đang gõ, cần gợi ý từ thư viện | `/api/v1/addresses/autocomplete` |
| Điểm thuộc xã/phường nào | `/api/v1/gis/contains` |

`/parse`, `/convert`, `/resolve` là pipeline khác. Normalize **không** gọi các API đó.

---

## 2. Nguyên tắc VADS đã triển khai

Bản tiêu chuẩn gốc nêu ba nguyên tắc nền. Bản đang chạy giữ ba nguyên tắc đó và bổ sung các quyết định đã chốt trong quá trình làm API.

| Mã | Nguyên tắc | Cách hệ thống thực hiện |
|---|---|---|
| VADS-P01 | Thứ tự cố định | Chuỗi đầu ra luôn ghép theo thứ tự VADS, không theo thứ tự người dùng gõ. |
| VADS-P02 | Viết đầy đủ | Viết tắt đã xác định được nghĩa được mở rộng: `kđt` → `Khu đô thị`, `p2515a` → `Căn hộ 2515A`. Nhãn số nhà chuẩn là `Số`. Nhãn toà chuẩn là `Toà`. |
| VADS-P03 | Hành chính hiện hành | Quận/huyện/phường cũ trong chuỗi bị loại khỏi địa chỉ chi tiết. Phường/tỉnh trên kết quả lấy từ `wardCode`. |
| VADS-P04 | `wardCode` có thẩm quyền | Mâu thuẫn giữa chữ nhập và dropdown **không** đổi phường đã chọn. Hệ thống cảnh báo, giữ lựa chọn dropdown. |
| VADS-P05 | Không suy diễn khi thiếu căn cứ | Viết tắt đa nghĩa, ranh giới mơ hồ, chỉ có số nhà, chỉ có mốc địa danh → `UNRESOLVED`. Phần chưa rõ vẫn được giữ. |
| VADS-P06 | Không làm mất dữ liệu gốc | Response luôn trả chuỗi raw. Thành phần chưa rõ nằm trong `unresolvedComponents`. |
| VADS-P07 | Không bắt buộc dấu phẩy | Dấu phẩy là ranh giới mạnh. Không có dấu phẩy thì tách theo từ khoá, mẫu mã, ngữ cảnh. |
| VADS-P08 | Giữ mã định danh | `20A`, `20-1`, `BT4-12`, `192/12/223`, `2515A` giữ nguyên chữ, số, dấu. |
| VADS-P09 | Hai trạng thái tin cậy | Chỉ `NORMALIZED` hoặc `UNRESOLVED`. Client chỉ được thay ô nhập bằng kết quả khi `NORMALIZED`. |

Nguyên tắc bổ sung:

- Không bắt buộc mọi địa chỉ phải có đủ mọi thành phần.
- Không tự thêm số nhà, đường, phường còn thiếu.
- Không đổi `Hẻm` thành `Ngách`, không đổi `Kiệt` thành `Ngõ`.
- Không coi khu đô thị / khu công nghiệp là đơn vị hành chính.
- Không suy tầng từ mã căn hộ (`2515A` không tự thành `Tầng 25`).
- Tên đường trùng tên tỉnh vẫn được giữ nếu đứng sau từ khoá đường: `123 Đường Hà Nội` → `Số 123, Đường Hà Nội`.

---

## 3. Cấu trúc và thứ tự địa chỉ

### 3.1. Hướng sắp xếp

Địa chỉ chuẩn đi **từ vị trí nhỏ nhất đến khu vực lớn nhất**. Thành phần không có dữ liệu thì bỏ qua. Không tạo giá trị giả.

Hai chuỗi đầu ra:

| Trường | Nội dung |
|---|---|
| `normalizedDetailAddress` | Chỉ phần chi tiết, **không** gồm phường/tỉnh |
| `normalizedFullAddress` | Phần chi tiết + tên đầy đủ phường/xã + tên đầy đủ tỉnh/thành theo `wardCode` |

Quốc gia không được nối vào hai chuỗi này.

### 3.2. Thứ tự thành phần chi tiết

Thứ tự lấy từ `order` trong luật. Số nhỏ hơn đứng trước.

| Thứ tự | Loại | Nhãn xuất mặc định | Ví dụ |
|---:|---|---|---|
| 10 | Căn hộ | Căn hộ | Căn hộ 2515A |
| 20 | Phòng | Phòng | Phòng 302 |
| 22 | Giường | Giường | Giường 55 |
| 25 | Ki-ốt | Ki-ốt | Ki-ốt 15 |
| 30 | Tầng / Lầu | Tầng hoặc Lầu | Tầng 5 |
| 40 | Cầu thang / Đơn nguyên | Cầu thang hoặc Đơn nguyên | Đơn nguyên 2 |
| 50 | Khối / Block / Dãy | Khối, Khối nhà, Dãy | Khối A |
| 55 | Số nhà | **Số** | Số 12 |
| 60 | Biệt thự | Biệt thự | Biệt thự BT4-12 |
| 65 | Liền kề | Liền kề / Nhà liền kề | Liền kề LK12 |
| 70 | Lô / Thửa đất | Lô, Lô đất, Thửa đất | Lô B2 |
| 80 | Tháp | Tháp / Toà tháp | Toà tháp B |
| 85 | Toà / Nhà / Chung cư | Toà, Toà nhà, Nhà, Chung cư, Sảnh, Cổng | Toà Gemek 2 |
| 90 | Cơ sở / tổ chức | Giữ nguyên cụm gốc | Bệnh viện A |
| 110 | Ngách / Hẻm | Ngách hoặc Hẻm | Ngách 34 |
| 120 | Ngõ / Kiệt | Ngõ hoặc Kiệt | Ngõ 95 |
| 125 | Cột km | Km | Km 35 |
| 130 | Đường / Phố / Quốc lộ… | Đường, Phố, Đại lộ, Quốc lộ… | Đường Nguyễn Trãi |
| 140 | Tổ dân phố / Tổ / Khu phố | Tổ dân phố, Tổ, Khu phố | Tổ 5 |
| 150 | Thôn / Xóm / Ấp / Bản / Buôn / Làng / Khóm | Giữ tên gọi địa phương | Thôn Đông |
| 160 | Khu dân cư / Khu tập thể | Khu dân cư, Khu tập thể… | Khu tập thể Thành Công |
| 165 | Phân khu / Khu | Phân khu hoặc Khu | Phân khu Anh Đào |
| 170 | Khu đô thị | Khu đô thị / Khu đô thị mới | Khu đô thị Nam An Khánh |
| 180 | Khu / cụm công nghiệp | Khu công nghiệp, Cụm công nghiệp… | Khu công nghiệp Quang Minh |
| 185 | Khu chức năng | Khu thương mại, Khu du lịch, Khu nghỉ dưỡng | Khu du lịch … |
| 190 | Mốc địa danh | Giữ cụm gốc | Gần cầu Đông Trù |

Sau phần chi tiết, formatter nối:

1. Tên đầy đủ xã/phường theo `wardCode` — ví dụ `Xã An Khánh`
2. Tên đầy đủ tỉnh/thành theo `wardCode` — ví dụ `Thành phố Hà Nội`

### 3.3. Địa chỉ trong toà nhà

Khi địa chỉ có căn hộ, phòng, tầng, khối, tháp hoặc toà, hệ thống coi đây là **địa chỉ trong công trình**. Tên khu đô thị / phân khu / khu dân cư được kéo lên đứng cùng cụm toà, **trước** số nhà và đường.

Ví dụ:

```text
Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh
```

Mã toà ngắn đứng trước tên cụm:

```text
Toà CT3, Chung cư Iris Garden
```

Số nhà đi cùng chuỗi đường. Nếu vừa có toà vừa có số nhà + đường, số nhà vẫn đứng ngay trước ngõ/đường.

### 3.4. Thành phần chưa xác định

Phần không nhận ra loại được giữ nguyên chữ, đặt ngay sau thành phần đứng trước nó trong chuỗi gốc. Không xoá. Không đoán loại.

### 3.5. Cách viết chuẩn trên chuỗi đầu ra

| Đầu vào thường gặp | Đầu ra chuẩn |
|---|---|
| `số nhà 12`, `nhà số 12`, `số 12` | `Số 12` |
| `Tòa Gemek 2`, `toà gemek 2` | `Toà Gemek 2` |
| `Nhà văn hóa` | `Nhà văn hoá` |
| `Ủy ban` | `Uỷ ban` |
| `p. tây hồ` (khi bị loại vì là hành chính) | không còn trong địa chỉ chi tiết |
| `đường nguyễn trãi` | `Đường Nguyễn Trãi` nếu có từ khoá `đường` |
| `nguyễn trãi` sau số nhà, không có từ khoá đường | `Nguyễn Trãi` — không tự thêm `Đường` |

Các thành phần cách nhau bởi `", "` (dấu phẩy + một khoảng trắng).

Dấu `/`, `-`, `.` bên trong mã được giữ: `Số 192/12/223`, `Số 20-1`, `Biệt thự BT4-12`.

### 3.6. Nhãn đường theo địa bàn

Một số tên phố cổ Hà Nội được gắn nhãn `Phố` khi tỉnh đã chọn là `01`, dù người dùng không gõ chữ `Phố`.

Ví dụ sống: `số 12 hàng bạc` + `wardCode=00070` → `Số 12, Phố Hàng Bạc`.

Cùng tên ở tỉnh khác không áp dụng danh sách này. Hệ thống không tự đổi `Đường` thành `Phố` ngoài danh sách đã xác nhận.

---

## 4. Danh mục thành phần

### 4.1. Nhóm công trình

| Thành phần | Từ khoá nhận diện (rút gọn) | Ghi chú |
|---|---|---|
| Căn hộ | căn hộ, căn, apartment, flat | `P2515A` (P dính mã) cũng ra căn hộ |
| Phòng | phòng, room | `P.302` / `P 302` ra phòng |
| Giường | giường, giường số | Dùng cho cơ sở y tế |
| Ki-ốt | ki-ốt, kiot, kiosk | |
| Tầng | tầng, lầu, floor | `T. 5` chỉ thành tầng khi có ngữ cảnh toà |
| Cầu thang / Đơn nguyên | cầu thang, thang, đơn nguyên | |
| Khối | khối, khối nhà, block, dãy | |
| Tháp | tháp, toà tháp, tower | |
| Toà | toà, toà nhà, nhà, chung cư, building, plaza, residence, sảnh, cổng | `CT1` dính mã → `Toà CT1` |
| Biệt thự | biệt thự; `BT4-12` giữ tiền tố `BT` | |
| Liền kề | liền kề, nhà liền kề; `LK12` | |
| Lô | lô, lô đất, thửa đất | Không nhầm với số nhà |

Quy tắc:

- Giữ nguyên mã công trình.
- Không tách `CT1 A` thành hai thành phần nếu thiếu dấu tách rõ.
- Không dùng giới từ `tại`, `gần`, `đối diện` làm tên toà (`Tòa Tại` bị cấm).
- Tên toà / KĐT dài hơn 40 ký tự vẫn nằm trong chuỗi chuẩn hoá, nhưng **không** tạo hoặc gắn building.

**Ranh giới giữa tên công trình và địa chỉ đường**

Sau khi nhận diện toà hoặc tháp, bộ chuẩn hoá có thể tách phần cuối thành số nhà và tên đường khi địa chỉ chưa có số nhà và cũng chưa có tên đường. Bộ chuẩn hoá đối chiếu mã tỉnh, phần cuối tên công trình, số nhà và tên đường với `building-street-boundaries.txt`. Danh mục hiện chỉ có dữ liệu Hà Nội (mã `01`).

| Đầu vào | Cách xử lý |
|---|---|
| `Chung cư Home City 177 Trung Kính` | Giữ `Home City`, tách số `177` và đường `Trung Kính`. |
| `Toà Park 8 458 Minh Khai` | Giữ `Park 8`, tách số `458` và đường `Minh Khai`. |
| `Toà Landmark 72 Phạm Hùng` | Giữ số `72` trong tên vì thiếu bằng chứng để tách. |

Đường suy ra từ vị trí có cảnh báo `STREET_UNVERIFIED`. Nếu chưa biết nhãn đường hay phố, hệ thống giữ tên trần.

**Chỉ dẫn và mốc tham chiếu**

Trong `Toà Vesta cạnh BigC Hà Đông`, phần `cạnh BigC Hà Đông` được giữ dưới dạng nội dung phụ và thể hiện qua cảnh báo `NON_ADDRESS_CONTENT`. Trong `Toà A đối diện Toà 17T3`, chỉ Toà A là công trình đích. Nếu chỉ có `Đối diện Toà 17T3`, hệ thống giữ thông tin chưa phân giải và không gắn 17T3 làm toà đích.

### 4.2. Nhóm số nhà và giao thông

| Thành phần | Từ khoá | Ghi chú |
|---|---|---|
| Số nhà | số, số nhà, nhà số | Nhãn xuất luôn là `Số` |
| Ngách / Hẻm | ngách, nghách, hẻm | Giữ `Hẻm` nếu người dùng gọi hẻm |
| Ngõ / Kiệt | ngõ, kiệt | Giữ `Kiệt` nếu người dùng gọi kiệt |
| Km | cây số; `KM35` | Không coi là mã toà |
| Đường | đường, phố, đại lộ, quốc lộ, tỉnh lộ, đường tỉnh, đường huyện, đường liên xã, đường cao tốc | `phố` chỉ khớp khi có dấu |

Ngõ / ngách / hẻm / kiệt được phép xuất hiện nhiều lần: `Ngõ 5, Ngõ 7`.

### 4.3. Nhóm khu vực

| Thành phần | Từ khoá |
|---|---|
| Tổ dân phố | tổ dân phố, tổ, khu phố, tiểu khu |
| Thôn | thôn, xóm, ấp, bản, buôn, sóc, làng, khóm |
| Khu dân cư | khu dân cư, khu tái định cư, khu tập thể, tập thể, khu nhà ở, khu chung cư |
| Phân khu | phân khu, khu + mã ngắn |
| Khu đô thị | khu đô thị, khu đô thị mới, khu đt, khu đtm |
| Công nghiệp | khu công nghiệp, cụm công nghiệp, cụm tiểu thủ công nghiệp, khu chế xuất, khu kinh tế, khu công nghệ cao |
| Khu chức năng | khu thương mại, khu du lịch, khu nghỉ dưỡng |

Các khu này không phải đơn vị hành chính. Không đưa chúng vào trường phường/xã.

Một số tên dự án được nhận là khu đô thị dù không có chữ `KĐT`, ví dụ `Vinhomes Smart City`, `Ecopark`, `Ciputra`, `Times City`. Danh sách nằm trong `urbanAreaBrands` của file luật.

### 4.4. Cơ sở và mốc địa danh

Cơ sở (`ORGANIZATION`) nhận khi cụm **bắt đầu đoạn**: bệnh viện, phòng khám, trường đại học, công ty, văn phòng, chợ, siêu thị, khách sạn, UBND… `Cơ sở 2` cũng thuộc nhóm này. Nhiều dòng tổ chức được phép: `Trường Đại học A, Cơ sở 2`.

Mốc địa danh (`LANDMARK`) nhận khi đoạn bắt đầu bằng: gần, đối diện, bên cạnh, cạnh, sát, phía sau, phía trước, ngã ba, ngã tư, đình, chùa.

Địa chỉ **chỉ có** mốc địa danh → `UNRESOLVED` + `LANDMARK_ONLY`. Không tự biến mốc thành số nhà.

### 4.5. Thành phần hành chính trên response

`ward` và `province` **không** lấy từ chữ người dùng. Chúng lấy từ catalog theo `wardCode`:

- `value` / `normalizedValue`: tên đầy đủ, ví dụ `Xã An Khánh`, `Thành phố Hà Nội`
- `verificationStatus`: `VERIFIED`
- `source`: `WARD_CODE_MASTER`

`district` luôn là mảng rỗng trên hợp đồng hiện tại. Quận/huyện chỉ xuất hiện trong `administrative.mentions` / `legacyAddress`.

---

## 5. Viết tắt và ngữ cảnh

### 5.1. Nguyên tắc

- Đầu vào được viết tắt.
- Đầu ra viết đầy đủ khi đã xác định được nghĩa.
- Viết tắt đa nghĩa mà thiếu ngữ cảnh thì **giữ nguyên**, đưa vào `unresolvedComponents`, cảnh báo `ABBREVIATION_AMBIGUOUS`.
- Không đổi mã định danh.

### 5.2. Điều kiện chọn nghĩa

| Điều kiện | Ý nghĩa | Ví dụ |
|---|---|---|
| `ANY` | Mở rộng khi gặp viết tắt | `KĐT` → Khu đô thị |
| `GLUED_CODE` | Dính liền mã có chữ số | `P2515A`, `BT4-12`, `CT1`, `KM35` |
| `SEPARATED_CODE` | Cách mã bởi dấu chấm hoặc khoảng trắng | `P.302`, `CH 12` |
| `NUMERIC_VALUE` | Giá trị bắt đầu bằng số | `Ng. 12` |
| `NAME_VALUE` | Giá trị bắt đầu bằng chữ | `Đ. Nguyễn Trãi`, `BV Bạch Mai` |
| `BUILDING_CONTEXT_NUMERIC` | Số + trong địa chỉ đã có thành phần toà | `T. 5, Toà A` → Tầng 5 |
| `MEDICAL_CONTEXT_CODE` | Mã phòng + ngữ cảnh y tế | `P308 Khoa Nội` → Phòng 308 |

### 5.3. Từ điển viết tắt đang dùng

| Viết tắt | Mở rộng khi đủ ngữ cảnh | Đa nghĩa / không tự mở |
|---|---|---|
| `kđt` | Khu đô thị | |
| `kđtm` | Khu đô thị mới | |
| `kdc` | Khu dân cư | |
| `ktđc` | Khu tái định cư | |
| `ktt` | Khu tập thể | |
| `kcn` | Khu công nghiệp | |
| `ccn` | Cụm công nghiệp | |
| `kcx` | Khu chế xuất | |
| `kkt` | Khu kinh tế | |
| `tdp` | Tổ dân phố | |
| `kp` | Khu phố | |
| `ql` / `tl` / `đt` / `đl` | Quốc lộ / Tỉnh lộ / Đường tỉnh / Đại lộ | |
| `cc` | Chung cư | |
| `ch` + mã tách | Căn hộ | |
| `bt` dính mã | Biệt thự, giữ `BT` trong mã | |
| `lk` | Liền kề | |
| `ct` + mã | Toà, giữ `CT` trong mã | |
| `sn` + mã tách | Số | |
| `p` dính mã | Căn hộ (`P2515A`) | |
| `p` + mã tách | Phòng (`P.302`) | |
| `p` + tên | Có thể là phường — xử lý ở bước hành chính | Phường / Phòng / Căn hộ |
| `t` + số + ngữ cảnh toà | Tầng | Tỉnh / Tầng / Toà |
| `ng` + số | Ngõ | Ngõ / Nguyễn |
| `đ` + tên | Đường | Đường / Đông |
| `km` + số | Km | |
| `bv`, `bvđk`, `pk`, `pkđk`, `ttyt`, `bs`, `tttm` | Bệnh viện, phòng khám, trung tâm y tế, bác sĩ, trung tâm thương mại | Cần giá trị đi kèm |
| `h` | **Không mở** | Huyện / Hẻm |
| `k` | **Không mở** | Kiệt |
| `tt` | Toà nếu kèm mã; khu tập thể nếu kèm tên | Thị trấn / Trung tâm / Toà / Khu tập thể |

### 5.4. Ví dụ giải nghĩa

| Đầu vào | Kết quả | Lý do |
|---|---|---|
| `P.302, Toà A` | `Phòng 302, Toà A` | `P` + mã tách, ngữ cảnh toà |
| `p2515a gemek 2` | `Căn hộ 2515A, Toà Gemek 2` | `P` dính mã căn |
| `P. Tây Hồ` | Loại như đơn vị hành chính nếu khớp danh mục | Không giữ trong địa chỉ chi tiết |
| `T. 5, Toà A` | `Tầng 5, Toà A` | Có ngữ cảnh toà |
| `H. 12, đường Nguyễn Trãi` | Giữ `H. 12`, nhận `Đường Nguyễn Trãi` | `H.` vừa có thể là huyện vừa có thể là hẻm |
| `Ng. Nguyễn Trãi` | Giữ nguyên | `Ng.` có thể là ngõ hoặc Nguyễn |

---

## 6. Số nhà, mã định danh, dấu `/`

### 6.1. Giữ nguyên mã

| Đầu vào | Đầu ra |
|---|---|
| `20A` | `Số 20A` |
| `20Bis` | `Số 20Bis` |
| `20-1` | `Số 20-1` |
| `192/12/223 Nguyễn Trãi` | `Số 192/12/223, Nguyễn Trãi` |
| `BT4-12` | `Biệt thự BT4-12` |

Không bỏ chữ cái, không đổi `/` thành `-`, không bỏ số 0 thuộc mã.

### 6.2. Dấu `/`

Hệ thống **không** mặc định `192/12/223` là số nhà / ngách / ngõ.

Khi số nhà, ngõ hoặc ngách chứa `/`:

- Giữ nguyên `value`
- Gắn `structureStatus: "UNRESOLVED"` trên `componentList`
- Cảnh báo `SLASH_STRUCTURE_UNRESOLVED`
- Cảnh báo này **không** chặn `NORMALIZED`

Ví dụ sống: `Ngõ 84/24` → `NORMALIZED`, `normalizedDetailAddress = "Ngõ 84/24"`.

Số nhà dạng lỗi `192//12` → `HOUSE_NUMBER_AMBIGUOUS`, `UNRESOLVED`.

### 6.3. Chỉ có số nhà

`123` một mình → nhận `Số 123` nhưng `HOUSE_NUMBER_AMBIGUOUS` và `UNRESOLVED`, vì chưa biết số đó thuộc đường / ngõ / thôn nào. `partialNormalized` vẫn trả phần đã nhận ra.

### 6.4. Dấu `-` `_` `.` dùng như dấu tách trường

Nếu `detailAddress` hoặc `fullAddress` dùng `-` / `_` / `.` như dấu tách **hơn 3 lần**, các dấu đó được đổi thành dấu phẩy trước khi parse.

Giữ nguyên:

- Gạch nối mã: `B6-04`, `121-123`
- Dấu viết tắt: `P.`, `TP.`

Ví dụ sống:

```text
Căn hộ 2515A-Toà Gemek 2-KĐT Nam An Khánh-Xã An Khánh-Hà Nội
→ Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh
```

### 6.5. Tách khi không có dấu phẩy

1. Quét trái sang phải, khớp từ khoá dài nhất trên dạng không phân biệt hoa thường.
2. Từ khoá chỉ hợp lệ khi có giá trị theo sau.
3. Token ngay sau từ khoá luôn thuộc giá trị: `Đường số 5` không bị tách thành đường + số nhà.
4. Giá trị kiểu mã lấy đúng phần mã. Ngõ/ngách nếu token đầu là số thì chỉ lấy số đó: `ngõ 95 nguyễn trãi` → `Ngõ 95` + phần còn lại.
5. Token đầu chuỗi khớp mẫu số nhà → `Số`.
6. Tên không nhãn đứng sau số nhà / ngõ → đường, cảnh báo `STREET_UNVERIFIED` nếu suy theo vị trí.
7. Tên không nhãn đứng sau căn hộ / phòng / tầng → toà, cảnh báo `BUILDING_UNVERIFIED`.
8. Nếu sau căn hộ có cụm vừa số vừa chữ kiểu `Gemek 2 Lê Đức Thọ` thì có nhiều cách tách → giữ nguyên cụm đó, `COMPONENT_BOUNDARY_AMBIGUOUS`, `UNRESOLVED`.

---

## 7. Đơn vị hành chính

### 7.1. Mô hình hiện hành

Từ 01/07/2025 hệ thống dùng hai cấp:

```text
Phường / Xã / Đặc khu  →  Tỉnh / Thành phố trực thuộc Trung ương
```

Quận, huyện, thị xã, thành phố thuộc tỉnh, thị trấn **không** được đưa vào chuỗi địa chỉ hiện hành. Chúng vẫn được nhận diện để loại khỏi ô chi tiết và ghi vào dữ liệu lịch sử.

### 7.2. `wardCode` là nguồn sự thật

| Việc | Hành vi |
|---|---|
| Pad mã | `9877` → `09877` |
| Không có trong danh mục hiện hành | HTTP 400 |
| Tên phường / tỉnh trên response | Luôn từ catalog theo `wardCode` |
| Người dùng gõ phường khác dropdown | Cảnh báo `ADMIN_INPUT_CONFLICT`, **không** đổi `wardCode` |
| Người dùng gõ đúng phường/tỉnh đã chọn | Loại khỏi địa chỉ chi tiết, `REDUNDANT_ADMIN_REMOVED` |

Ví dụ: chọn `wardCode=00199` (Phường Láng). Gõ `12 Lê Lợi, Phường Bến Nghé, Quận 1` thì kết quả hành chính vẫn là phường đã chọn, không phải Bến Nghé.

### 7.3. Loại phần hành chính khỏi địa chỉ chi tiết

Hệ thống nhận:

- Tiền tố đầy đủ: Phường, Xã, Đặc khu, Thị trấn, Quận, Huyện, Thị xã, Thành phố, Tỉnh
- Viết tắt: `P.`, `X.`, `Q.`, `H.`, `TX.`, `TT.`, `TP.`, `T.` khi tên khớp danh mục
- Tên trần khi chiếm trọn một đoạn giữa dấu phẩy, hoặc tên tỉnh ở cuối chuỗi
- Alias tỉnh: `HN`, `HCM`, `TP.HCM`, `Sài Gòn`, `SG`, `Đà Nẵng`…

Không loại tên đường trùng tên tỉnh khi đứng ngay sau từ khoá đường.

Tên trần trùng danh mục hành chính vẫn có thể bị loại. Trên dữ liệu sống, `Nguyễn Trãi` đứng một mình hoặc đứng sau dấu phẩy có thể bị nhận là xã cũ `Xã Nguyễn Trãi` và loại khỏi địa chỉ chi tiết. Muốn giữ tên đường, nên gõ kèm nhãn: `Đường Nguyễn Trãi`.

`P` + số chỉ coi là phường khi địa chỉ **không** có ngữ cảnh công trình (toà / tầng / căn hộ / khối). `P.302, Toà A` là phòng, không phải phường.

### 7.4. Phân loại lần nhắc hành chính

Mỗi lần phát hiện nằm trong `administrative.mentions`:

| `status` | Ý nghĩa | Cảnh báo |
|---|---|---|
| `MATCHES_SELECTED` | Trùng phường/tỉnh đã chọn | `REDUNDANT_ADMIN_REMOVED` |
| `LEGACY` | Đơn vị trước sắp xếp, thuộc địa bàn tỉnh đã chọn | `LEGACY_ADMIN_DETECTED` |
| `CONFLICT` | Đơn vị hiện hành khác lựa chọn, hoặc đơn vị cũ ngoài tỉnh đã chọn | `ADMIN_INPUT_CONFLICT` |
| `UNKNOWN` | Có tiền tố hành chính nhưng tên không có trong danh mục | `ADMIN_MAPPING_UNRESOLVED` |

`administrative.conversionStatus`:

| Giá trị | Khi nào |
|---|---|
| `NOT_REQUIRED` | Không phát hiện đơn vị cũ |
| `CONVERTED_BY_WARD_CODE` | Có đơn vị cũ; đã thay bằng đơn vị hiện hành theo `wardCode` |

`administrative.legacyAddress` nối các cụm cũ đã loại, ví dụ `Phường Bến Nghé, Quận 1`. `null` nếu không có.

`administrative.source` luôn là `WARD_CODE`.

### 7.5. Hệ thống không tự chọn phường mới từ địa chỉ cũ

Nếu người dùng chỉ gõ `Quận Thanh Xuân, Thành phố Hà Nội` mà dropdown đã chọn một `wardCode`, kết quả hành chính là phường của `wardCode` đó. Hệ thống không tự suy ra một phường mới từ tên quận cũ.

Nếu địa chỉ cũ tách thành nhiều phường mới, người dùng phải chọn đúng phường trên dropdown. VADS không đoán.

### 7.6. Đối chiếu `fullAddress`

Sau khi loại hành chính, phần chi tiết còn lại của `fullAddress` phải khớp `detailAddress` (so trên dạng đã gấp dấu). Lệch → `FULL_ADDRESS_MISMATCH`, chặn `NORMALIZED`. Pipeline vẫn chuẩn hoá theo `detailAddress`.

Khuyến nghị client: `fullAddress = detailAddress + ", " + ward.fullName + ", " + province.fullName`.

---

## 8. Chuẩn hoá dữ liệu đầu vào

### 8.1. Tổng quan

Chuẩn hoá dữ liệu đầu vào là toàn bộ việc biến địa chỉ người dùng đang nhập thành:

- chuỗi chuẩn để hiển thị / lưu
- thành phần tách sẵn
- định danh thư viện (`addressId`, `buildingId`)
- tín hiệu đủ tin để client thay ô nhập hay phải hỏi lại người dùng

Có hai cửa vào, một kho dữ liệu chung:

```text
                 ┌─────────────────────────┐
  đang gõ  ───►  │ Autocomplete            │──► gợi ý chữ chuẩn
                 └───────────┬─────────────┘
                             │ đọc
                             ▼
                 ┌─────────────────────────┐
                 │ Thư viện                │
                 │ address / alias         │
                 │ building / alias        │
                 │ address_component       │
                 └───────────▲─────────────┘
                             │ ghi khi normalize
                 ┌───────────┴─────────────┐
  gửi form ───►  │ Normalize + VADS        │──► chuỗi chuẩn + ID
                 └─────────────────────────┘
```

Autocomplete chỉ gợi ý bản ghi **đã từng được chuẩn hoá và lưu**. Normalize là nguồn ghi thư viện.

### 8.2. Pipeline normalize

```text
Request (detailAddress, fullAddress, wardCode)
    │
    ├─ kiểm tra bắt buộc / độ dài / wardCode
    ├─ đổi dấu tách - _ . nếu dùng hơn 3 lần
    ├─ NFC, gom khoảng trắng, giữ / - .
    ├─ loại ghi chú ngoặc, chỉ dẫn, phần hành chính
    ├─ tách thành phần (từ khoá, viết tắt, mẫu, ngữ cảnh)
    ├─ kiểm tra trùng, dấu /, số nhà đứng một mình, chỉ landmark
    ├─ cổng giá trị toà / KĐT (dấu câu mép, ghi chú vận hành lẫn vào tên)
    ├─ ghép chuỗi theo thứ tự VADS + phường/tỉnh từ wardCode
    ├─ chốt status: mọi cảnh báo blocksNormalized → UNRESOLVED
    ├─ thư viện toà: khớp hoặc tạo candidate
    ├─ thư viện địa chỉ: khớp hash raw hoặc hash chuẩn, cấp addressId
    ├─ nếu NORMALIZED: ghi lại address_component
    └─ gắn bbox xã/phường nếu có GIS
```

Thư viện toà / địa chỉ / GIS là phần làm giàu. Nếu một bước này lỗi, API chuẩn hoá vẫn trả kết quả VADS; `selectedLocation` có thể thiếu `address` hoặc `ward`.

### 8.3. Luật normalize đã chốt

1. Không yêu cầu dấu phẩy.
2. `wardCode` quyết định phường/tỉnh đầu ra.
3. Không suy diễn loại khi thiếu căn cứ.
4. Phần chưa rõ vẫn có mặt trong chuỗi nội bộ; với `UNRESOLVED`, client đọc `partialNormalized` chứ không đọc các trường chuẩn ở root.
5. Căn hộ / phòng / tầng / số nhà không bung catalog autocomplete riêng; gợi ý địa chỉ đầy đủ đã phủ tiền tố đó.
6. Tên đường suy theo vị trí vẫn `NORMALIZED` được, kèm `STREET_UNVERIFIED`.
7. Tên toà suy theo vị trí vẫn `NORMALIZED` được, kèm `BUILDING_UNVERIFIED`.
8. Ghi chú trong ngoặc bị loại khỏi chuỗi chuẩn; nếu phần còn lại đủ tin thì vẫn `NORMALIZED`, kèm `NON_ADDRESS_CONTENT` không chặn.
9. Chỉ dẫn vận hành kiểu đuôi câu vẫn có thể chặn `NORMALIZED`.
10. Giá trị toà / KĐT bẩn (`COMPONENT_VALUE_IMPURE`) chặn `NORMALIZED` và không ghi building.

### 8.4. Pipeline autocomplete

```text
q, limit
  │
  ├─ trim; dưới 2 ký tự → suggestions = []
  ├─ chuẩn hoá nhẹ chữ tìm: Số nhà/Nhà số → Số; Tòa → Toà; hóa → hoá; ủy → uỷ
  ├─ tách câu theo dấu phẩy; đoạn thiếu dấu phẩy vẫn tách theo nhãn đã biết
  ├─ tìm địa chỉ đầy đủ khớp tiền tố cả câu  → đứng trước
  ├─ nhận loại đoạn đang gõ (thường là đoạn cuối)
  │     có nhãn  → đúng loại đó
  │     không nhãn, đoạn trước là Số/Ngõ/Ngách → đường
  │     không nhãn, đoạn trước là căn hộ/phòng/tầng/toà → toà
  │     không nhãn, không đủ ngữ cảnh → cả đường lẫn toà
  ├─ số nhà / căn hộ / phòng / tầng: không bung catalog riêng
  └─ chọn dòng thành phần: giữ tiền tố đã gõ, thay đoạn cuối bằng chữ chuẩn
```

### 8.5. Luật autocomplete đã chốt

1. Chỉ gợi ý địa chỉ đã có `normalized_address`. Alias raw chỉ dùng để **tìm ra** bản ghi, không đưa raw lên form.
2. Tìm tiền tố, **phân biệt dấu**. `Toa Gem` không khớp `Toà Gemek 2`.
3. Bỏ qua dấu cách khi tìm: `Gemek2` khớp `Gemek 2`, `NguyễnTrãi` khớp `Nguyễn Trãi`.
4. `Tòa` và `Toà` đều tìm được bản ghi lưu `Toà`; chữ trả về là `Toà`.
5. `Số nhà` và `Số` đều tìm được bản ghi lưu `Số`; chữ trả về là `Số`.
6. `limit` mặc định 10, tối đa 20.
7. Địa chỉ đầy đủ xếp trước gợi ý thành phần. Trong mỗi nhóm, `usage_count` cao hơn đứng trước.
8. Cùng tên đường ở nhiều xã/phường thì nhiều dòng, mỗi dòng một `wardCode`.
9. Gợi ý toà nối tên cha nếu có: `Toà G3, KĐT Vinhome Green Bay`. Bản ghi loại `PROJECT` (KĐT) không nối cha.
10. Không tự thêm `Căn hộ` / `Phòng` / `Số` vào phần người dùng chưa gõ nhãn.
11. Chọn gợi ý **không** thay cho normalize. Muốn `addressId` vẫn phải gọi `/normalize`.

### 8.6. Quan hệ hai luồng

| Việc | Autocomplete | Normalize |
|---|---|---|
| Hiểu `wardCode` | Không bắt buộc; mỗi gợi ý tự mang `wardCode` | Bắt buộc |
| Chạy đủ luật VADS | Không | Có |
| Ghi thư viện | Không | Có |
| Trả `addressId` | Không | Có |
| Trả chuỗi chuẩn | Có, trong `detailAddress` của từng dòng | Có, khi `NORMALIZED` |
| Dùng khi đang gõ | Có | Không nên gọi mỗi phím |

Luồng khuyến nghị: gõ → chọn gợi ý → điền `detailAddress` và `wardCode` → gọi normalize → nếu `NORMALIZED` thì dùng `normalizedDetailAddress` / `normalizedFullAddress`.

---

## 9. API chuẩn hoá

### 9.1. Giao thức

```http
POST /api/v1/addresses/normalize
Content-Type: application/json
```

HTTP 200 khi request hợp lệ, kể cả khi `status = UNRESOLVED`.  
HTTP 400 khi thiếu trường, JSON sai, hoặc `wardCode` không có trong danh mục hiện hành.

### 9.2. Request

```json
{
  "detailAddress": "p2515a gemek 2 kđt nam an khánh",
  "fullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877"
}
```

| Trường | Kiểu | Bắt buộc | Ràng buộc | Ý nghĩa |
|---|---|---|---|---|
| `detailAddress` | string | có | không rỗng, tối đa 500 ký tự | Địa chỉ chi tiết người dùng nhập |
| `fullAddress` | string | có | không rỗng, tối đa 1000 ký tự | Địa chỉ đầy đủ để đối chiếu |
| `wardCode` | string | có | mã xã/phường **mới**; số được pad 5 chữ số | Phường/xã đã chọn trên dropdown |

### 9.3. Response thành công — nhìn tổng thể

Client nên đọc theo thứ tự:

1. `status` — có được phép thay ô nhập hay không
2. `normalizedDetailAddress` / `normalizedFullAddress` — chỉ có khi `NORMALIZED`
3. `partialNormalized` — phần đã nhận ra khi `UNRESOLVED`
4. `warnings` — lý do, có chặn hay không, nên làm gì
5. `selectedLocation` — `addressId`, toà, bbox xã
6. `components` / `componentList` — thành phần đã tách
7. `administrative` — phần hành chính phát hiện trong chữ nhập
8. `unresolvedComponents` — cụm giữ nguyên vì chưa rõ loại

Các trường `null` bị bỏ khỏi JSON (`NON_NULL`). Vì vậy response `UNRESOLVED` thường **không có** `normalizedDetailAddress`, `normalizedFullAddress`, `components` ở root.

### 9.4. Ý nghĩa từng trường root

| Trường | Kiểu | Khi nào có | Ý nghĩa |
|---|---|---|---|
| `rawDetailAddress` | string | luôn | Đúng chuỗi `detailAddress` client gửi, chưa sửa |
| `rawFullAddress` | string | luôn | Đúng chuỗi `fullAddress` client gửi |
| `wardCode` | string | luôn | Mã đã pad 5 chữ số |
| `status` | string | luôn | `NORMALIZED` hoặc `UNRESOLVED` |
| `normalizedDetailAddress` | string | chỉ `NORMALIZED` | Địa chỉ chi tiết đã chuẩn hoá; client được dùng để thay ô nhập |
| `normalizedFullAddress` | string | chỉ `NORMALIZED` | Chi tiết + phường + tỉnh theo `wardCode` |
| `components` | object | chỉ `NORMALIZED` | Thành phần theo khoá VADS; mỗi khoá là **mảng** |
| `selectedLocation` | object | thường có | Định danh địa chỉ / toà / bbox xã |
| `partialNormalized` | object | `UNRESOLVED` và còn thành phần tin được | Bản xem trước, **không** dùng để tự thay ô nhập |
| `warnings` | array | luôn, có thể rỗng | Cảnh báo / lỗi nghiệp vụ |
| `normalizationVersion` | string | luôn | `VADS-1.2.1` |
| `traceId` | string | luôn | UUID của lần gọi, phục vụ đối soát log |
| `administrative` | object | luôn | Nguồn hành chính, chuyển đổi, lần nhắc |
| `sourceMetadata` | object | luôn | Engine và phiên bản luật / từ điển |
| `componentList` | array | khi có thành phần | Danh sách phẳng, giữ thứ tự xuất, có `start`/`end` |
| `unresolvedComponents` | array | khi có cụm chưa rõ | Chữ giữ nguyên + lý do |

### 9.5. `status` — ý nghĩa với client

| `status` | Ý nghĩa | Client nên làm |
|---|---|---|
| `NORMALIZED` | Mọi phần chi tiết đã nhận diện; không còn cảnh báo chặn | Được thay ô nhập bằng `normalizedDetailAddress`. Được lưu `normalizedFullAddress`. |
| `UNRESOLVED` | Chưa đủ tin để thay dữ liệu người dùng | Giữ chữ gốc. Hiện `warnings`. Có thể hiện `partialNormalized` như gợi ý, không tự ghi đè. |

`NORMALIZED` vẫn có thể kèm cảnh báo không chặn, ví dụ `STREET_UNVERIFIED`, `BUILDING_UNVERIFIED`, `SLASH_STRUCTURE_UNRESOLVED`, `LEGACY_ADMIN_DETECTED`.

Có cảnh báo `blocksNormalized: true` thì `status` luôn là `UNRESOLVED`, kể cả khi parser đã tách được nhiều thành phần.

### 9.6. `components` — bản đồ thành phần

Mỗi khoá là mảng. Mảng rỗng nghĩa là địa chỉ không có loại đó.

Các khoá luôn có mặt khi `components` được trả:

`unit`, `room`, `floor`, `building`, `subArea`, `urbanArea`, `industrialZone`, `houseNumber`, `alley`, `hamlet`, `street`, `neighborhood`, `ward`, `district`, `province`, `country`, `organization`, `lane`, `tower`, `block`, `villa`, `townhouse`, `plot`, `landmark`, `bed`, `kiosk`, `staircase`, `residentialGroup`, `residentialArea`, `functionalZone`, `kilometerMarker`

Các khoá của `components` nhóm theo loại VADS nội bộ. Để phân biệt toà và tổ hợp trong cùng mảng `components.building`, đọc `buildingType` trên từng phần tử. Sảnh và cổng không có `buildingType` riêng.

| Loại nội bộ | Khoá JSON |
|---|---|
| `TOWER` | `building` (cùng toà) |
| `SUBDIVISION` | `subArea` |
| `RESIDENTIAL_GROUP`, `RESIDENTIAL_AREA` | `neighborhood` |
| `LANE` | `lane` (ngách/hẻm) |
| `ALLEY` | `alley` (ngõ/kiệt) |

Mỗi phần tử thành phần chi tiết:

| Trường | Ý nghĩa |
|---|---|
| `value` | Giá trị lõi, ví dụ `2515A`, `Gemek 2`, `12` |
| `normalizedValue` | Hiện bằng `value` với thành phần chi tiết |
| `sourceText` | Cụm gốc đã nhận, ví dụ `p2515a` |
| `verificationStatus` | `RECOGNIZED` với thành phần chi tiết |
| `buildingId` | Có khi thành phần gắn được thư viện toà |
| `buildingType` | Loại công trình theo thư viện hoặc theo quy tắc nhận diện khi chưa có liên kết. Có thể có loại mà chưa có ID. |
| `buildingStatus` | `PENDING` / `VERIFIED` / … |
| `locationStatus` | `EMPTY` / `PENDING` / `VERIFIED` / `NEEDS_REVIEW` |
| `locationSource` | Nguồn toạ độ, chỉ khi có |
| `latitude` / `longitude` | Chỉ khi `locationStatus = VERIFIED` |
| `parentBuildingId` | Toà cha nếu có |

Phường / tỉnh:

| Trường | Ý nghĩa |
|---|---|
| `value`, `normalizedValue` | Tên đầy đủ từ catalog |
| `confidence` | `1.0` |
| `verificationStatus` | `VERIFIED` |
| `source` | `WARD_CODE_MASTER` |
| `sourceText` | `null` — không lấy từ chữ nhập |

`confidence` của thành phần chi tiết hiện không trả. Đừng suy ra độ tin từ việc thiếu trường này; hãy đọc `status` và `warnings`.

### 9.7. `componentList` — danh sách phẳng để truy vết

Dùng khi cần biết loại, nhãn, vị trí trên chuỗi gốc.

| Trường | Ý nghĩa |
|---|---|
| `type` | Công trình dùng `PROJECT`, `COMPLEX`, `BUILDING`, `BLOCK`, `UNIT_BLOCK`. Sảnh và cổng dùng `BUILDING_ACCESS`. Các thành phần khác giữ loại VADS như `UNIT`, `HOUSE_NUMBER`, `STREET`. |
| `buildingId` | ID của công trình trên chính dòng này, nếu có liên kết. |
| `parentBuildingId` | ID công trình cha trực tiếp nếu đã biết. Cha có thể nằm ngoài danh sách. |
| `label` | Nhãn xuất: `Căn hộ`, `Toà`, `Số`, `Đường`… Có thể rỗng nếu tên đường suy theo vị trí và không thêm nhãn |
| `value` | Giá trị lõi |
| `text` | Chữ đã đưa vào chuỗi chuẩn, ví dụ `Căn hộ 2515A` |
| `raw` | Cụm trên đầu vào |
| `start`, `end` | Khoảng `[start, end)` trên `rawDetailAddress` |
| `source` | Căn cứ nhận diện |
| `structureStatus` | `UNRESOLVED` khi số nhà/ngõ/ngách chứa `/`; không gửi field này nếu không có `/` |

Ví dụ rút gọn cho `P2202 TÒA V1 CHUNG CƯ HOME CITY 177 TRUNG KÍNH`. Các ID chỉ dùng để minh hoạ quan hệ.

```json
{
  "componentList": [
    { "type": "UNIT", "value": "2202" },
    { "type": "BUILDING", "value": "V1", "buildingId": 3514, "parentBuildingId": 977 },
    { "type": "COMPLEX", "value": "Home City", "buildingId": 977, "parentBuildingId": 1571 },
    { "type": "HOUSE_NUMBER", "value": "177" },
    { "type": "STREET", "value": "Trung Kính" }
  ]
}
```

V1 thuộc Home City vì `parentBuildingId` của V1 bằng `buildingId` của Home City. Thứ tự phần tử chỉ thể hiện thứ tự xuất địa chỉ. Công trình 1571 không xuất hiện trong chuỗi đầu vào nên không được tự thêm vào danh sách.

`source`:

| Giá trị | Ý nghĩa |
|---|---|
| `KEYWORD` | Khớp từ khoá đầy đủ: `căn hộ`, `ngõ`, `đường` |
| `ABBREVIATION` | Mở từ viết tắt: `kđt`, `p2515a` |
| `PATTERN` | Khớp mẫu, ví dụ số nhà đứng đầu chuỗi không có chữ `số` |
| `CONTEXT_INFERENCE` | Suy theo vị trí; thường kèm `*_UNVERIFIED` |
| `ADMIN_REFERENCE` | Từ danh mục hành chính |

### 9.8. `partialNormalized`

Chỉ xuất hiện khi `status = UNRESOLVED` **và** parser còn ít nhất một thành phần tin được.

| Trường | Ý nghĩa |
|---|---|
| `normalizedDetailAddress` | Chuỗi ghép từ thành phần đã nhận, **không** gồm cụm unresolved |
| `normalizedFullAddress` | Chuỗi trên + phường + tỉnh theo `wardCode` |
| `components` | Cùng schema `components`, nhưng **không** gắn `buildingId` |

`partialNormalized` để hiển thị / hỗ trợ sửa. Không dùng làm địa chỉ đã chốt.

Nếu `UNRESOLVED` vì không còn thành phần nào (ví dụ chỉ còn viết tắt mơ hồ), `partialNormalized` vắng mặt.

### 9.9. `selectedLocation`

Đây là định danh điểm đến cho lịch hẹn / dẫn đường.

```json
"selectedLocation": {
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
}
```

| Trường | Ý nghĩa |
|---|---|
| `address` | Định danh địa chỉ. `null` nếu thư viện địa chỉ lỗi. |
| `address.addressId` | ID ổn định trong cùng `wardCode`. Mọi request hợp lệ đều cố cấp ID này, kể cả `UNRESOLVED`. |
| `address.locationStatus` | Trạng thái toạ độ của **địa chỉ**. |
| `address.locationSource` | Nguồn toạ độ địa chỉ, chỉ khi có. |
| `address.latitude` / `longitude` | Chỉ khi `locationStatus = VERIFIED`. |
| `address.building` | Toà chính gắn với địa chỉ. `null` nếu không có toà. Field này luôn có mặt trong JSON (`null` hoặc object). |
| `address.building.buildingId` | ID toà. |
| `address.building.name` | Tên lõi. |
| `address.building.displayName` | Tên hiển thị: `Toà Gemek 2`, `Chung cư …`, `KĐT …`. |
| `address.building.buildingType` | `PROJECT`, `COMPLEX`, `BUILDING`, `BLOCK`, `UNIT_BLOCK`. |
| `address.building.buildingStatus` | `PENDING` khi mới tạo từ API; `VERIFIED` khi đã xác nhận. |
| `address.building.locationStatus` | Trạng thái toạ độ **toà**. |
| `address.building.latitude` / `longitude` | Chỉ khi toạ độ toà `VERIFIED`. |
| `address.building.parentBuildingId` | KĐT / cụm cha nếu đã gắn. |
| `ward` | Bbox xã/phường theo `wardCode`. `null` nếu không có GIS. |
| `ward.bbox` | `minLon,minLat,maxLon,maxLat` |
| `ward.latitude` / `longitude` | Tâm bbox, không phải toạ độ số nhà. |

Cách chọn toà chính: ưu tiên tháp/toà, rồi chung cư, rồi KĐT, rồi khối, rồi đơn nguyên. Hai thực thể cùng hạng → không chọn primary.

`locationStatus` / `buildingStatus` khác nhau:

- `buildingStatus` nói toà đã được xác nhận danh tính hay chưa.
- `locationStatus` nói toạ độ đã được xác nhận hay chưa.
- Toạ độ chỉ trả khi `locationStatus = VERIFIED`. `PENDING` / `EMPTY` không kèm lat/long.

Tâm bbox xã **không** thay toạ độ nhà hoặc toà. Dùng để khoanh vùng bản đồ khi chưa có điểm đã xác nhận.

### 9.10. `warnings`

| Trường | Ý nghĩa |
|---|---|
| `code` | Mã ổn định, xem [mục 14](#14-cảnh-báo-trạng-thái-lỗi) |
| `severity` | `INFO` / `WARNING` / `ERROR` |
| `sourceText` | Cụm gốc liên quan |
| `message` | Câu giải thích cho người / client |
| `reason` | Chi tiết thêm, có thể `null` |
| `blocksNormalized` | `true` thì `status` bắt buộc `UNRESOLVED` |
| `suggestedAction` | `REQUEST_ADDRESS_CORRECTION`, `CONFIRM_ADMINISTRATIVE_AREA`, `REMOVE_NON_ADDRESS_CONTENT`, hoặc `null` |
| `level`, `field`, `text` | Tên cũ giữ để tương thích: cùng nghĩa `severity`, field request, `sourceText` |

Client mới nên đọc `severity`, `sourceText`, `blocksNormalized`, `suggestedAction`.

### 9.11. `administrative`

| Trường | Ý nghĩa |
|---|---|
| `source` | `WARD_CODE` |
| `conversionStatus` | `NOT_REQUIRED` hoặc `CONVERTED_BY_WARD_CODE` |
| `legacyAddress` | Các cụm hành chính cũ đã loại, hoặc `null` |
| `mentions` | Từng lần nhắc hành chính trong `detailAddress` / `fullAddress` |

Mỗi mention:

| Trường | Ý nghĩa |
|---|---|
| `field` | `detailAddress` hoặc `fullAddress` |
| `text` | Cụm gốc |
| `start`, `end` | Vị trí trên chuỗi raw của field đó |
| `level` | `WARD`, `DISTRICT`, `PROVINCE`, `CITY`… |
| `era` | `CURRENT` hoặc `LEGACY` |
| `status` | `MATCHES_SELECTED`, `LEGACY`, `CONFLICT`, `UNKNOWN` |
| `matchedCode` | Mã danh mục khớp được, nếu có |
| `matchedName` | Tên danh mục khớp được, nếu có |

### 9.12. `unresolvedComponents`

| Trường | Ý nghĩa |
|---|---|
| `text` | Cụm giữ nguyên |
| `start`, `end` | Vị trí trên `rawDetailAddress` |
| `reason` | Thường trùng mã cảnh báo: `ABBREVIATION_AMBIGUOUS`, `COMPONENT_TYPE_UNRESOLVED`, `COMPONENT_BOUNDARY_AMBIGUOUS` |
| `candidateTypes` | Các loại từng được cân nhắc; có thể rỗng |

### 9.13. `sourceMetadata`

| Trường | Ý nghĩa |
|---|---|
| `engine` | `vads-rule-based` |
| `rulesVersion` | Phiên bản file luật, hiện `1.0.21` |
| `abbreviationsVersion` | Phiên bản từ điển, hiện `1.0.8` |
| `administrativeReference` | `catalog:wards,provinces,legacy_units,ward_mappings` |

Khi đối soát hai lần chuẩn hoá, so `normalizationVersion` + `rulesVersion` + `abbreviationsVersion`.

### 9.14. Lỗi HTTP 400

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Dữ liệu đầu vào không hợp lệ",
  "fieldErrors": {
    "detailAddress": "must not be blank"
  }
}
```

| Tình huống | `message` / `fieldErrors` |
|---|---|
| Thiếu / rỗng / quá dài | `Dữ liệu đầu vào không hợp lệ` + field tương ứng |
| JSON sai | `Body JSON không hợp lệ` |
| `wardCode` lạ | `wardCode không tồn tại trong danh mục hiện hành: …` |

`UNRESOLVED` vẫn là HTTP 200. Đừng coi 200 là “địa chỉ đã chuẩn xong”; phải đọc `status`.

---

## 10. API gợi ý khi đang nhập

### 10.1. Giao thức

```http
GET /api/v1/addresses/autocomplete?q={chuỗi đang gõ}&limit={n}
```

`/api/v2/addresses/autocomplete` đã bỏ, gọi sẽ 404.

### 10.2. Request

| Tham số | Bắt buộc | Mặc định | Ý nghĩa |
|---|---|---|---|
| `q` | không | rỗng | Chuỗi đang nhập. Dưới 2 ký tự → danh sách rỗng |
| `limit` | không | 10 | Số dòng, tối đa 20. `≤ 0` thì dùng mặc định |

Không nhận `wardCode`. Mỗi dòng tự mang `wardCode` của bản ghi.

### 10.3. Response

```json
{
  "query": "Căn hộ 2515A, Toà Gem",
  "suggestions": [
    {
      "label": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
      "detailAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
      "fullAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội",
      "wardCode": "09877",
      "source": "ADDRESS"
    }
  ]
}
```

| Trường | Ý nghĩa |
|---|---|
| `query` | Đúng `q` sau khi trim |
| `suggestions` | Danh sách gợi ý, đã cắt theo `limit` |
| `label` | Chữ hiện trên dropdown |
| `detailAddress` | Chuỗi điền vào ô nhập khi chọn |
| `fullAddress` | `detailAddress` + tên phường + tên tỉnh của bản ghi |
| `wardCode` | Mã phường của bản ghi; client nên chọn lại dropdown theo mã này trước khi normalize |
| `source` | Nguồn dòng gợi ý |

`source`:

| Giá trị | Ý nghĩa |
|---|---|
| `ADDRESS` | Khớp cả địa chỉ đã chuẩn hoá |
| `BUILDING` | Khớp thư viện toà / chung cư / khối |
| `STREET` | Khớp thành phần đường đã lưu |
| `ALLEY`, `LANE`, `HAMLET`, `PROJECT`, … | Khớp thành phần đã lưu. Với KĐT, bộ phân tích nhận `URBAN_AREA` và tra `component_type = PROJECT`. |

Với dòng `ADDRESS`, `label` thường bằng cả `detailAddress`.  
Với dòng thành phần, `label` là tên thành phần (`Nguyễn Văn Linh`, `Toà Gemek 2, KĐT …`), còn `detailAddress` đã giữ tiền tố người dùng đang gõ (`Số 125, Nguyễn Văn Linh`).

### 10.4. Cách hiểu `detailAddress` khi chọn

| Đang gõ | Chọn dòng | Ô nhập sau khi chọn |
|---|---|---|
| `số 125, Nguyễn Văn Linh` | đường `Nguyễn Văn Linh` | `Số 125, Nguyễn Văn Linh` |
| `Căn hộ 2515A, Toà Gem` | toà `Toà Gemek 2` | `Căn hộ 2515A, Toà Gemek 2` |
| `Căn hộ 2515A` | địa chỉ đầy đủ | cả chuỗi địa chỉ đã lưu |
| `Nguyễn Trãi` | đường | `Nguyễn Trãi` hoặc `Đường Nguyễn Trãi` tuỳ bản ghi |

Autocomplete **không** tự thêm nhãn người dùng chưa gõ.

### 10.5. Điều kiện có dữ liệu gợi ý

Autocomplete chỉ giàu khi đã có người gọi normalize thành công trước đó:

- `ADDRESS` cần `address.normalized_address`
- thành phần cần `address_component`, chỉ được ghi khi normalize ra `NORMALIZED`
- toà cần bản ghi `building` trạng thái `PENDING` hoặc `VERIFIED`

Môi trường mới, thư viện trống: API vẫn 200, `suggestions` có thể rỗng.

---

## 11. Thư viện địa chỉ, toà nhà, thành phần

### 11.1. Việc thư viện giải quyết

Cùng một chỗ ở bị gõ nhiều kiểu:

```text
p2515a gemek 2 kđt nam an khánh
Căn hộ 2515A, Tòa Gemek 2, KĐT Nam An Khánh
Căn hộ 2515A-Toà Gemek 2-KĐT Nam An Khánh-Xã An Khánh-Hà Nội
```

Sau normalize, các cách viết này phải gặp lại cùng `addressId` trong cùng `wardCode` nếu hash raw hoặc hash chuẩn trùng.

### 11.2. Address library

Mỗi request normalize hợp lệ đều lookup / tạo một dòng `address`.

Khớp theo thứ tự:

1. Hash raw: `SHA-256(wardCode + xuống dòng + detailAddress gốc)`
2. Hash chuẩn: `SHA-256(wardCode + xuống dòng + normalizedDetailAddress)` — chỉ khi `NORMALIZED`

Nếu hash raw và hash chuẩn trỏ hai dòng khác nhau: ưu tiên dòng chuẩn đã `VERIFIED`; không thì giữ dòng raw.

`UNRESOLVED` vẫn có `addressId`, nhưng `normalized_address` có thể trống. Dòng đó không vào autocomplete địa chỉ đầy đủ.

Mỗi lần normalize tăng `usage_count`. Autocomplete dùng số này để xếp hạng.

### 11.3. Address component

Khi `status = NORMALIZED`, hệ thống thay thế các dòng thành phần của `addressId`. Cột `component_type` dùng cùng loại với `componentList[].type`. Ví dụ, Toà V1 và Chung cư Home City lần lượt có loại `BUILDING` và `COMPLEX`.

`address.building_id` trỏ tới công trình chính của địa chỉ. `address_component.building_id` trỏ tới công trình của từng dòng. Tra `building.parent_building_id` qua ID của dòng để lấy quan hệ cha hiện tại.

Sau script 18, áp dụng hai migration theo thứ tự trước khi chạy phiên bản mới.

1. [19_address_component_building.sql](sql/19_address_component_building.sql) chuyển loại thành phần và thêm `building_id`. Dữ liệu cũ chỉ được gắn ID nếu có đúng một công trình khớp loại, phường và tên (bỏ khoảng trắng, không phân biệt hoa thường) trong chuỗi từ công trình chính lên các cấp cha, tối đa 5 cấp. Dòng thiếu bằng chứng giữ ID rỗng.
2. [20_drop_address_component_vads_type.sql](sql/20_drop_address_component_vads_type.sql) xoá cột tạm `vads_type`. Bảng sau migration chỉ dùng `component_type` để phân loại. Nếu đã chạy 19 thì chỉ cần chạy 20. Không chạy lại riêng script 19 sau bước này.

`UNRESOLVED` không ghi thành phần.

Đây là nguồn gợi ý đường, ngõ, thôn, KĐT… Autocomplete distinct theo `(ward_code, type, text)`.

### 11.4. Building library

Chạy sau VADS, trên các thành phần: KĐT, chung cư, toà, tháp, khối, đơn nguyên.

Cấp khớp trong cùng `wardCode`:

1. Alias đã chuẩn hoá
2. `match_key` lõi (bỏ khoảng, bỏ nhiễu `tower` / `thap`)

Cả hai bước chỉ xét ứng viên đúng `building_type`, kể cả khi kiểm tra lại trước khi tạo. Alias khác loại không chặn việc tìm theo khóa lõi. Ví dụ `Toà Gemek 2` và `Chung cư Gemek 2` có thể tạo hai ID cho `BUILDING` và `COMPLEX`. Các cách viết cùng loại vẫn có thể dùng chung ID.

Khi request **không** kèm KĐT/cha mà có nhiều bản cùng tên lõi: chọn một bản mạnh nhất — `VERIFIED` thắng `PENDING`, rồi `usage_count` cao hơn, rồi `id` nhỏ hơn. Áp dụng cho KĐT, chung cư và mọi toà, kể cả mã ngắn `CT1`.

Khi request **có** cha: chỉ nhận bản cùng cha hoặc chưa có cha.

Thứ tự từ cấp cao xuống thấp là `PROJECT → COMPLEX → BUILDING → BLOCK → UNIT_BLOCK`. Có thể bỏ qua cấp trung gian. Khi gắn cha, toàn bộ chuỗi tổ tiên phải cùng phường, tồn tại và tăng dần về cấp. KĐT (`PROJECT`) không nhận cha. Quy tắc này không tự sửa các liên kết cũ.

Trong phạm vi Hà Nội, phần tên không nhãn suy luận sau công trình có thể chuyển từ `URBAN_AREA` sang `STREET` nếu khớp danh sách tên đường trong `BuildingBoundary` và chưa có đường khác. Giữ nhãn KĐT tường minh và các tên mơ hồ như Linh Đàm. Đường suy luận có cảnh báo `STREET_UNVERIFIED`.

Quy tắc theo tỉnh tách đuôi số nhà và đường trong tên toà hoặc dự án khi khớp bộ tỉnh, phần cuối tên, số nhà và tên đường trong `vads/building-street-boundaries.txt`, đồng thời chưa có số nhà hoặc đường riêng. Ví dụ `Mandarin Garden 2 99 Tân Mai` giữ số 2 trong tên. Mốc sau “gần”, “cạnh”, “đối diện” có thể chuyển sang ghi chú hoặc `UNRESOLVED` nếu thiếu đích rõ ràng.

Hệ quả đã chấp nhận: `Toà CT1` không kèm KĐT sẽ trả một CT1 mạnh nhất trong phường, có thể không đúng KĐT thực tế. Muốn đúng cụm thì địa chỉ cần nêu KĐT.

Tên dài hơn 40 ký tự: không tạo / không gắn building; địa chỉ vẫn được tạo.

Sảnh / cổng không tạo building riêng. BLOCK từ bốn từ trở lên vẫn giữ trong kết quả phân tích nhưng không dùng để gắn hoặc tạo ID khối. Đây là ngưỡng sàng lọc mô tả dài, có thể bỏ sót khối có tên riêng.

#### Tách số nhà và đường theo bằng chứng độc lập với tên công trình

VADS ưu tiên mẫu tên đã duyệt theo phường, sau đó theo tỉnh. Mẫu có số nhà theo tỉnh so khớp tối đa sáu từ cuối của tên sau khi bỏ khoảng trắng, ví dụ Central Point và Centralpoint. Khi thiếu mẫu tên, Hà Nội có thể dùng cặp số nhà và tên đường trong `vads/numbered-streets.txt`. Cơ chế này chỉ xác định ranh giới thành phần, không thay đổi phường hoặc suy ra ID dự án.

Tạo danh sách ứng viên bằng bản xuất TSV từ `src/test/building_evidence.sql`, CSV nguồn và kết quả NormalizationCorpus cùng thứ tự. Dùng đường dẫn đầu ra mới. Kiểm tra các thay đổi trước khi cập nhật tài nguyên.

```shell
python src/test/mine_numbered_streets.py target/evidence.tsv data-9.csv target/p0-full.jsonl target/candidates.txt
```

- Chỉ lấy phường có kết quả thuộc Hà Nội. Tên đường phải có ít nhất ba địa chỉ chi tiết khác nhau ghi rõ “đường” hoặc “phố” trong phường.
- Cùng phường cần tổng đếm từ các nhóm tên công trình trong TSV ít nhất 2 và có mẫu ghi số ngay trước nhãn đường/phố. Mẫu toàn Hà Nội (dấu *) cần tổng ít nhất 8 và ít nhất hai chuỗi địa chỉ tường minh khác nhau. Một địa chỉ có nhiều thành phần có thể đóng góp cho nhiều nhóm.
- Chỉ suy luận nếu còn tên có ít nhất bốn chữ cái và không chứa số. Ngoài phường yêu cầu tên có từ hai từ. Bảo vệ đuôi dễ nhầm như Landmark, Licogi, Park và Gemek. Giữ nguyên nếu đã có số nhà hoặc đường riêng. Đường suy luận vẫn có cảnh báo STREET_UNVERIFIED.
- Ví dụ `CC SKY Center 176 Định Công` giữ tên SKY Center, tách số 176 và đường Định Công. Các cặp là bằng chứng thống kê, không xác nhận công trình trên thực địa.

#### Phân biệt số nhà và mã toà

Khi chưa có số nhà, VADS xét số đứng ngay trước tên đường đã rà soát tại Hà Nội, kể cả trường hợp ban đầu tên đường được suy luận thành dự án. Ví dụ `CC 3 Nguyễn Huy Tưởng` cho ra số nhà 3 và đường Nguyễn Huy Tưởng. Nếu số có đuôi chữ như `34T`, chỉ tách theo quy tắc này khi có từ “Số”. Giữ nguyên mã khi không đủ bằng chứng, khi có dấu phân cách trước đường hoặc khi phần phía sau có nhãn KĐT.

Thư viện chỉ nhận mã thuần số từ 1 đến 99 cho Toà hoặc Tháp khi đã xác định được cha COMPLEX. Không dùng số đó để tìm công trình trong toàn phường khi thiếu cha. Chặn tạo và gắn ID cho giá trị dạng “Số + số nhà + nội dung khác” ở cấp dự án, chung cư và toà, kể cả khi parser chưa tách được tên đường.

#### Rà soát ranh giới tên công trình offline

1. Chạy câu SELECT trong `src/test/building_evidence.sql` bằng tài khoản chỉ đọc, xuất TSV UTF-8 không tiêu đề vào `target/evidence.tsv`. Giữ nguyên các cột HEX và các ô trống, kể cả mã phường bắt đầu bằng 0. Các dòng đầu lấy tên và alias, các dòng sau đếm địa chỉ có thành phần công trình và đường cùng xuất hiện.
2. Chạy từ thư mục dự án bằng Python 3, chỉ dùng thư viện chuẩn.

```shell
python src/test/mine_building_boundaries.py target/evidence.tsv data-9.csv target/review5.csv
```

3. Xem xét theo phường. `distinct_raw` đếm nội dung địa chỉ chi tiết khác nhau có dấu phân cách hoặc nhãn tường minh. `addresses` đếm địa chỉ trong CSDL. `street_examples` đếm cách ghi khác nhau có nhãn đường hoặc phố. `standalone` cho biết tên sau khi tách đã xuất hiện riêng trong building hoặc alias. Hai nguồn có thể xuất phát từ cùng một lần nhập, không cộng các số đếm để kết luận đúng.
4. Công cụ yêu cầu ít nhất ba mẫu đường và ít nhất một lần có ranh giới trong CSV hoặc cặp đã tách trong CSDL. Khi duyệt bộ đầu tiên, chỉ chọn ứng viên có cả hai nguồn, có tên độc lập và kiểm tra tên thương mại, mã toà, số giai đoạn và địa danh trùng tên đường. Giữ nguyên tên mơ hồ. Công cụ không ghi vào tài nguyên của API.
5. Đưa từng mẫu đã duyệt vào `src/main/resources/vads/ward-building-boundaries.txt` theo thứ tự `ward|name|number|street`. Để trống số khi chỉ tách đường. Khớp toàn bộ giá trị theo token, giữ dấu, bỏ qua hoa thường. Ưu tiên mẫu theo phường trước bộ theo tỉnh. Bỏ qua nếu địa chỉ đã có đường hoặc số nhà. Chạy kiểm thử Maven và đối chiếu hai lần chạy `NormalizationCorpus` cùng dữ liệu trước khi phát hành. Bộ quy tắc nạp trong bộ nhớ, thay đổi sau khi build và khởi động lại. Không có truy vấn bổ sung khi normalize.

Các lời nhắn như “đến nơi gọi KH”, “bấm chuông” được giữ ở phần nội dung phụ khi đã xác định đích. Đuôi quận/huyện chỉ tách theo các mẫu đã duyệt trong `AdministrativeSuffixSanitizer` và kết quả nhận diện hành chính. Ví dụ giữ “Mipec Long Biên” nhưng tách “Hà Đông” khỏi “Newskyline Văn Quán Hà Đông”.

### 11.5. Vòng đời toạ độ

Cả `address` và `building` dùng:

| `locationStatus` | Ý nghĩa | Response có lat/long? |
|---|---|---|
| `EMPTY` | Chưa có toạ độ | không |
| `PENDING` | Có toạ độ tạm, chưa xác nhận | không |
| `VERIFIED` | Đã xác nhận | có |
| `NEEDS_REVIEW` | Cần xem lại | không |

Normalize hiện **không** tự geocode. Toạ độ do quy trình xác nhận / vận hành ghi sau.

### 11.6. Bảng dữ liệu liên quan

| Bảng | Vai trò |
|---|---|
| `address` | Định danh địa chỉ theo `ward_code` + hash |
| `address_alias` | Các cách gõ raw trỏ về cùng `address_id` |
| `address_component` | Thành phần của địa chỉ đã `NORMALIZED` |
| `building` | Toà / chung cư / KĐT / khối |
| `building_alias` | Cách gọi khác của cùng toà |
| `wards`, `provinces` | Danh mục hiện hành |
| `legacy_units`, `ward_mappings` | Nhận diện tên cũ |
| `gis_wards` | Bbox xã/phường |

SQL liên quan, chạy sau catalog: `07`, `08`, `09`, `10`, `11`, `12`, `13`, `14`, `15`, `16`, `17`, `18`.

---

## 12. Ví dụ đầy đủ

Các response dưới đây lấy từ API đang chạy. `traceId` và một số `addressId` / `buildingId` thay đổi theo từng lần gọi và theo dữ liệu thư viện. Hãy đọc **cấu trúc và ý nghĩa**, không đóng cứng ID.

### 12.1. Chung cư — `NORMALIZED`

Request:

```json
{
  "detailAddress": "p2515a gemek 2 kđt nam an khánh",
  "fullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877"
}
```

Kết quả chính:

```json
{
  "rawDetailAddress": "p2515a gemek 2 kđt nam an khánh",
  "rawFullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877",
  "status": "NORMALIZED",
  "normalizedDetailAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
  "normalizedFullAddress": "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội",
  "normalizationVersion": "VADS-1.2.1"
}
```

Đọc kết quả:

- `p2515a` → `Căn hộ 2515A` (`ABBREVIATION`)
- `gemek 2` → `Toà Gemek 2` vì đứng sau căn hộ (`CONTEXT_INFERENCE` + `BUILDING_UNVERIFIED`)
- `kđt nam an khánh` → `Khu đô thị Nam An Khánh`
- Phường/tỉnh không lấy từ chữ nhập; lấy từ `wardCode=09877`
- `BUILDING_UNVERIFIED` không chặn `NORMALIZED`
- `selectedLocation.address.addressId` dùng cho lịch hẹn
- `selectedLocation.address.building.buildingId` là toà Gemek 2
- `selectedLocation.ward` là bbox Xã An Khánh, tâm bbox không phải toạ độ căn hộ

`componentList` rút gọn:

```json
[
  { "type": "UNIT", "label": "Căn hộ", "value": "2515A", "text": "Căn hộ 2515A", "raw": "p2515a", "start": 0, "end": 6, "source": "ABBREVIATION" },
  { "type": "BUILDING", "label": "Toà", "value": "Gemek 2", "text": "Toà Gemek 2", "raw": "gemek 2", "start": 7, "end": 14, "source": "CONTEXT_INFERENCE" },
  { "type": "PROJECT", "label": "Khu đô thị", "value": "Nam An Khánh", "text": "Khu đô thị Nam An Khánh", "raw": "kđt nam an khánh", "start": 15, "end": 31, "source": "ABBREVIATION" }
]
```

### 12.2. Nhà trong ngõ, không dấu phẩy — `NORMALIZED`

Request:

```json
{
  "detailAddress": "số 12 ngách 34 ngõ 95 nguyễn trãi",
  "fullAddress": "số 12 ngách 34 ngõ 95 nguyễn trãi, Phường Láng, Thành phố Hà Nội",
  "wardCode": "00199"
}
```

```text
normalizedDetailAddress = Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi
normalizedFullAddress   = Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi, Phường Láng, Thành phố Hà Nội
status                  = NORMALIZED
warnings                = STREET_UNVERIFIED
selectedLocation.address.building = null
```

`Nguyễn Trãi` không có chữ `đường` nên nhãn đường để trống, tên vẫn được giữ, cảnh báo suy theo vị trí. Nếu người dùng gõ `đường nguyễn trãi` thì đầu ra là `Đường Nguyễn Trãi` và không còn `STREET_UNVERIFIED`.

### 12.3. Phố cổ được gắn nhãn `Phố`

```text
detailAddress = số 12 hàng bạc
wardCode      = 00070   # Phường Hoàn Kiếm
→ Số 12, Phố Hàng Bạc
```

### 12.4. Địa chỉ cũ — loại quận/phường cũ, giữ `wardCode` đã chọn

Request:

```json
{
  "detailAddress": "12 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM",
  "fullAddress": "12 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM, Phường Sài Gòn, Thành phố Hồ Chí Minh",
  "wardCode": "26740"
}
```

```text
status                  = NORMALIZED
normalizedDetailAddress = Số 12, Lê Lợi
normalizedFullAddress   = Số 12, Lê Lợi, Phường Sài Gòn, Thành phố Hồ Chí Minh
conversionStatus        = CONVERTED_BY_WARD_CODE
legacyAddress           = Phường Bến Nghé, Quận 1
warnings                = LEGACY_ADMIN_DETECTED, REDUNDANT_ADMIN_REMOVED, STREET_UNVERIFIED
```

`Phường Sài Gòn` đến từ `wardCode=26740`, không đến từ việc hệ thống tự map Bến Nghé. Nếu dropdown chọn nhầm phường, VADS vẫn tin dropdown và chỉ cảnh báo khi chữ nhập mâu thuẫn.

### 12.5. Ngõ có dấu `/` — vẫn `NORMALIZED`

```text
detailAddress = Ngõ 84/24
wardCode      = 00199
→ NORMALIZED
→ Ngõ 84/24
→ SLASH_STRUCTURE_UNRESOLVED, blocksNormalized = false
→ componentList[0].structureStatus = UNRESOLVED
```

### 12.6. Ghi chú trong ngoặc

```text
detailAddress = Số 12 Nguyễn Trãi (gọi trước 15 phút)
→ NORMALIZED
→ Số 12, Nguyễn Trãi
→ NON_ADDRESS_CONTENT + STREET_UNVERIFIED
```

Ghi chú không còn trong chuỗi chuẩn. Client không nên nối lại `(gọi trước 15 phút)` vào địa chỉ lưu.

### 12.7. Chỉ có mốc địa danh — `UNRESOLVED`, có `partialNormalized`

Request:

```json
{
  "detailAddress": "Gần cầu Đông Trù",
  "fullAddress": "Gần cầu Đông Trù, Phường Láng, Thành phố Hà Nội",
  "wardCode": "00199"
}
```

Response rút gọn:

```json
{
  "status": "UNRESOLVED",
  "partialNormalized": {
    "normalizedDetailAddress": "Gần cầu Đông Trù",
    "normalizedFullAddress": "Gần cầu Đông Trù, Phường Láng, Thành phố Hà Nội"
  },
  "warnings": [
    {
      "code": "LANDMARK_ONLY",
      "severity": "ERROR",
      "blocksNormalized": true,
      "suggestedAction": "REQUEST_ADDRESS_CORRECTION",
      "message": "Địa chỉ chi tiết chỉ có mốc địa danh, không đủ thành phần địa chỉ độc lập để chuẩn hóa."
    }
  ],
  "selectedLocation": {
    "address": { "addressId": 258126, "locationStatus": "EMPTY", "building": null },
    "ward": { "bbox": "105.797617,21.01055,105.814926,21.030351", "latitude": 21.0204505, "longitude": 105.8062715 }
  }
}
```

Root không có `normalizedDetailAddress`. Client giữ `Gần cầu Đông Trù`, yêu cầu người dùng bổ sung số nhà / đường / toà. `addressId` vẫn được cấp để không mất dấu lần nhập, nhưng chưa phải địa chỉ đã chốt.

### 12.8. Viết tắt `H.` mơ hồ — `UNRESOLVED`

```text
detailAddress = H. 12, đường Nguyễn Trãi
wardCode      = 00199
→ UNRESOLVED
→ unresolvedComponents: H. 12 / ABBREVIATION_AMBIGUOUS
→ partialNormalized.normalizedDetailAddress = Đường Nguyễn Trãi
```

`H.` vừa có thể là huyện, vừa có thể là hẻm, nên hệ thống giữ nguyên `H. 12`. Phần `Đường Nguyễn Trãi` đã nhận ra nằm trong `partialNormalized`. Client không được tự đổi `H. 12` thành `Hẻm 12`.

Nếu gõ `H. 12, Nguyễn Trãi` không có chữ `đường`, danh mục sống còn có thể loại `Nguyễn Trãi` như tên xã cũ. Khi đó có thể không còn `partialNormalized`.

### 12.9. `fullAddress` lệch `detailAddress`

```text
detailAddress = Số 12 Ngõ 5
fullAddress   = Số 12 Ngõ 6, Phường Láng, Thành phố Hà Nội
wardCode      = 00199
→ UNRESOLVED
→ FULL_ADDRESS_MISMATCH
→ partialNormalized.normalizedDetailAddress = Số 12, Ngõ 5
```

Hệ thống tin `detailAddress`, không tin phần chi tiết trong `fullAddress`.

### 12.10. Tỉnh trong `fullAddress` khác tỉnh của `wardCode`

```text
detailAddress = Số 12 Ngõ 5
fullAddress   = Số 12 Ngõ 5, Phường Láng, Thành phố Hồ Chí Minh
wardCode      = 00199
→ UNRESOLVED
→ ADMIN_INPUT_CONFLICT
→ suggestedAction = CONFIRM_ADMINISTRATIVE_AREA
→ partial vẫn ghép Phường Láng, Thành phố Hà Nội
```

### 12.11. Ô chi tiết chỉ còn hành chính

```text
detailAddress = p. tây hồ, tp hà nội
wardCode      = 00103   # Phường Tây Hồ
→ UNRESOLVED
→ REDUNDANT_ADMIN_REMOVED + DETAIL_ADDRESS_EMPTY
```

Ô chi tiết phải còn số nhà / đường / toà / thôn… Dropdown đã giữ phường rồi.

### 12.12. Chỉ có số nhà

```text
detailAddress = 123
→ UNRESOLVED
→ HOUSE_NUMBER_AMBIGUOUS
→ partialNormalized = Số 123, Phường Láng, Thành phố Hà Nội
```

### 12.13. Autocomplete khi đang gõ toà

```http
GET /api/v1/addresses/autocomplete?q=Căn hộ 2515A, Toà Gem&limit=5
```

Các dòng đầu là địa chỉ đầy đủ khớp tiền tố, sau đó là toà. Một dòng toà thực tế:

```json
{
  "label": "Chung cư Gemek 2, KĐT An Khánh",
  "detailAddress": "Căn hộ 2515A, Chung cư Gemek 2, KĐT An Khánh",
  "fullAddress": "Căn hộ 2515A, Chung cư Gemek 2, KĐT An Khánh, Xã An Khánh, Thành phố Hà Nội",
  "wardCode": "09877",
  "source": "BUILDING"
}
```

Client điền `detailAddress`, đổi dropdown sang `wardCode=09877`, rồi gọi normalize.

### 12.14. Autocomplete giữ tiền tố số nhà

```http
GET /api/v1/addresses/autocomplete?q=số 125, Nguyễn Văn Linh&limit=5
```

```json
{
  "label": "Nguyễn Văn Linh",
  "detailAddress": "Số 125, Nguyễn Văn Linh",
  "fullAddress": "Số 125, Nguyễn Văn Linh, Phường Phúc Lợi, Thành phố Hà Nội",
  "wardCode": "00136",
  "source": "STREET"
}
```

Cùng tên đường ở phường khác là một dòng khác, `wardCode` khác.

### 12.15. Autocomplete phân biệt dấu, bỏ khoảng trắng

| `q` | Kết quả |
|---|---|
| `Toa Gem` | rỗng — thiếu dấu `à` |
| `Toà Gem` | khớp toà / địa chỉ Gemek |
| `Gemek2` | khớp `Gemek 2` |
| `Số nhà 12` | tìm như `Số 12`, chữ trả về dùng `Số` |
| `a` | rỗng — dưới 2 ký tự |
| `Căn hộ 2515A` | địa chỉ đầy đủ đã lưu; không bung catalog căn hộ |

### 12.16. Bảng ví dụ nhanh

| `detailAddress` | `wardCode` | `normalizedDetailAddress` khi thành công | `status` thường gặp |
|---|---|---|---|
| `p2515a gemek 2 kđt nam an khánh` | `09877` | `Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh` | `NORMALIZED` |
| `số 12 ngách 34 ngõ 95 nguyễn trãi` | `00199` | `Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi` | `NORMALIZED` |
| `số 12 ngách 34 ngõ 95 đường nguyễn trãi` | `00199` | `Số 12, Ngách 34, Ngõ 95, Đường Nguyễn Trãi` | `NORMALIZED` |
| `12 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM` | `26740` | `Số 12, Lê Lợi` | `NORMALIZED` |
| `Tầng 5 P.302 Toà A` | `00199` | `Phòng 302, Tầng 5, Toà A` | `NORMALIZED` |
| `Lô B2 KCN Quang Minh` | `00199` | `Lô B2, Khu công nghiệp Quang Minh` | `NORMALIZED` |
| `bt4-12 kđt nam an khánh` | `09877` | `Biệt thự BT4-12, Khu đô thị Nam An Khánh` | `NORMALIZED` |
| `H. 12, đường Nguyễn Trãi` | `00199` | — | `UNRESOLVED`; partial = `Đường Nguyễn Trãi` |
| `Gần cầu Đông Trù` | `00199` | — | `UNRESOLVED` |
| `123` | `00199` | — | `UNRESOLVED` |
| `căn hộ 1203 Gemek 2 Lê Đức Thọ` | `09877` | — | `UNRESOLVED` vì ranh giới mơ hồ; partial = `Căn hộ 1203` |
| `căn hộ 1203 Gemek 2 đường Nguyễn Trãi` | `09877` | `Căn hộ 1203, Toà Gemek 2, Đường Nguyễn Trãi` | `NORMALIZED` |
| `Nguyễn Trãi` | `00199` | — | `UNRESOLVED`; tên trần bị nhận là xã cũ, ô chi tiết trống |

---

## 13. Hướng dẫn tích hợp client

### 13.1. Việc client phải làm

1. Bắt người dùng chọn phường/xã hiện hành; gửi đúng `wardCode` lấy từ `/current/...`.
2. `fullAddress` nối đúng: chi tiết + phường + tỉnh.
3. Debounce autocomplete; không gọi khi `q` ngắn hơn 2 ký tự.
4. Khi chọn gợi ý: điền `detailAddress`, đồng bộ dropdown theo `wardCode` của dòng đó.
5. Khi submit: gọi normalize.
6. Chỉ thay dữ liệu lưu khi `status === "NORMALIZED"`.
7. Lưu `rawDetailAddress` song song với bản chuẩn.
8. Lưu `selectedLocation.address.addressId`. Nếu có `building.buildingId` thì lưu thêm.
9. Không dùng `ward.latitude/longitude` làm toạ độ nhà.
10. Chỉ dùng lat/long của address/building khi `locationStatus === "VERIFIED"`.

### 13.2. Việc client không nên làm

- Không tự parse lại địa chỉ sau khi đã có kết quả VADS.
- Không nối quận/huyện vào chuỗi hiện hành.
- Không ghi đè ô nhập khi `UNRESOLVED`.
- Không coi HTTP 200 là chuẩn hoá thành công.
- Không gọi normalize trên mỗi ký tự.
- Không gửi `wardCode` cũ 3 cấp.

### 13.3. Gợi ý thông báo cho người dùng

| Tín hiệu | Thông báo |
|---|---|
| `REQUEST_ADDRESS_CORRECTION` | Địa chỉ chưa đủ rõ, vui lòng ghi số nhà, đường hoặc toà. |
| `CONFIRM_ADMINISTRATIVE_AREA` | Phường/tỉnh trong ô nhập khác lựa chọn trên danh sách. Giữ lựa chọn danh sách hoặc sửa lại. |
| `REMOVE_NON_ADDRESS_CONTENT` | Hãy bỏ ghi chú, số điện thoại, chỉ dẫn ra khỏi ô địa chỉ. |
| `LEGACY_ADMIN_DETECTED` | Đã bỏ tên quận/phường cũ; địa chỉ hành chính lấy theo phường đang chọn. |
| `STREET_UNVERIFIED` / `BUILDING_UNVERIFIED` | Có thể hiện địa chỉ chuẩn; không cần chặn gửi form. |
| Tên đường trùng tên xã/phường | Khuyến khích gõ `Đường …` / `Phố …` để hệ thống không loại như đơn vị hành chính. |

### 13.4. Pseudocode

```text
onType(q):
  if length(q) < 2: hide suggestions
  else show autocomplete(q)

onPick(suggestion):
  detailAddress = suggestion.detailAddress
  selectWard(suggestion.wardCode)

onSubmit():
  res = normalize(detailAddress, fullAddress, wardCode)
  save rawDetailAddress
  save addressId = res.selectedLocation.address.addressId
  if res.status == NORMALIZED:
    save res.normalizedDetailAddress
    save res.normalizedFullAddress
    save buildingId if present
  else:
    keep user text
    show res.warnings
    optionally preview res.partialNormalized
```

---

## 14. Cảnh báo, trạng thái, lỗi

### 14.1. Mức độ

| `severity` | Ý nghĩa thường gặp |
|---|---|
| `INFO` | Đã xử lý êm: loại hành chính trùng, loại chỉ dẫn |
| `WARNING` | Vẫn có thể `NORMALIZED`: suy đường/toà, dấu `/`, phát hiện địa chỉ cũ, viết tắt mơ hồ không còn chặn status nếu phần còn lại đủ |
| `ERROR` | Thường đi với `blocksNormalized = true` |

Quyết định cuối cùng không nằm ở `severity` mà ở `blocksNormalized` và `status`.

### 14.2. Danh mục mã cảnh báo

| Mã | Chặn `NORMALIZED` | `suggestedAction` | Ý nghĩa |
|---|---|---|---|
| `REDUNDANT_ADMIN_REMOVED` | không | — | Đã loại phường/tỉnh trùng lựa chọn |
| `LEGACY_ADMIN_DETECTED` | không | — | Đã loại đơn vị cũ, thay bằng đơn vị theo `wardCode` |
| `ADMIN_INPUT_CONFLICT` | có | `CONFIRM_ADMINISTRATIVE_AREA` | Chữ nhập khác phường/tỉnh đã chọn |
| `ADMIN_MAPPING_UNRESOLVED` | có | `REQUEST_ADDRESS_CORRECTION` | Có tiền tố hành chính nhưng tên không có trong danh mục |
| `FULL_ADDRESS_MISMATCH` | có | `REQUEST_ADDRESS_CORRECTION` | Phần chi tiết của `fullAddress` khác `detailAddress` |
| `ABBREVIATION_AMBIGUOUS` | không | — | Viết tắt nhiều nghĩa, giữ nguyên cụm |
| `SLASH_STRUCTURE_UNRESOLVED` | không | — | Giữ nguyên số có `/` |
| `HOUSE_NUMBER_AMBIGUOUS` | có | `REQUEST_ADDRESS_CORRECTION` | Số nhà thiếu ngữ cảnh hoặc dạng số lỗi |
| `UNIT_AMBIGUOUS` | có | `REQUEST_ADDRESS_CORRECTION` | Không đủ căn cứ xác định căn hộ/phòng |
| `STREET_UNVERIFIED` | không | — | Tên đường suy theo vị trí |
| `BUILDING_UNVERIFIED` | không | — | Tên toà suy theo vị trí |
| `COMPONENT_VALUE_IMPURE` | có | `REQUEST_ADDRESS_CORRECTION` | Tên toà/KĐT lẫn ghi chú hoặc dấu câu mép |
| `COMPONENT_TYPE_UNRESOLVED` | có | `REQUEST_ADDRESS_CORRECTION` | Không xác định được loại thành phần |
| `COMPONENT_BOUNDARY_AMBIGUOUS` | có | `REQUEST_ADDRESS_CORRECTION` | Nhiều cách tách hợp lệ |
| `DUPLICATE_COMPONENT` | có | `REQUEST_ADDRESS_CORRECTION` | Cùng loại, khác giá trị, không thuộc loại được lặp |
| `DETAIL_ADDRESS_EMPTY` | có | `REQUEST_ADDRESS_CORRECTION` | Sau khi loại hành chính, ô chi tiết trống |
| `LANDMARK_ONLY` | có | `REQUEST_ADDRESS_CORRECTION` | Chỉ có mốc địa danh |
| `PARENTHETICAL_NOTE_REMOVED` | không | — | Đã loại phụ chú trong ngoặc |
| `INSTRUCTION_NOISE_REMOVED` | không | — | Đã loại chỉ dẫn / từ định hướng |
| `NON_ADDRESS_CONTENT` | tuỳ trường hợp | `REMOVE_NON_ADDRESS_CONTENT` | Ghi chú / chỉ dẫn / địa chỉ phụ. Ghi chú ngoặc có thể không chặn nếu phần còn lại đã `NORMALIZED`; chỉ dẫn đuôi câu vẫn chặn |
| `REQUIRED_COMPONENT_MISSING` | có | `REQUEST_ADDRESS_CORRECTION` | Thiếu thành phần bắt buộc theo cấu hình nghiệp vụ |

Loại được phép lặp, không bị `DUPLICATE_COMPONENT` chỉ vì xuất hiện nhiều lần: ngõ, ngách, tổ chức, thôn. Trùng hệt cùng vai trò và cùng giá trị thì gộp, không cảnh báo.

### 14.3. Điều kiện `UNRESOLVED`

Một trong các điều kiện sau:

- Có ít nhất một warning `blocksNormalized = true`
- Không nhận ra thành phần chi tiết nào
- Còn `unresolvedComponents`
- Chỉ có số nhà
- Chỉ có landmark

### 14.4. Bảo toàn dữ liệu

Hệ thống không được:

1. Tự tạo số nhà, đường, phường, mã hành chính
2. Đổi `wardCode` theo chữ nhập
3. Tách dấu `/` khi chưa đủ căn cứ
4. Đổi mã công trình
5. Xoá cụm chưa xác định khỏi hồ sơ unresolved
6. Lấy tên tổ chức làm tên đường
7. Coi KĐT / KCN là phường
8. Đưa quận/huyện vào chuỗi hiện hành

---

## 15. Ngoài phạm vi

- LLM / AI sinh địa chỉ
- Geocoding trong normalize
- Danh mục đường toàn quốc
- CMS duyệt toà, merge tay, Photon
- Tọa độ từng căn hộ
- Autocomplete theo `wardCode` bắt buộc
- Giữ field cũ `selectedBuilding` / `selectedAddress` / `normalizedAddress` / `PARTIALLY_NORMALIZED`
- API `/api/v2/addresses/autocomplete`

Các API catalog, parse, convert, resolve, GIS vẫn được mô tả ở `README.md` của dịch vụ. `README-VADS.md` chỉ chịu trách nhiệm VADS và luồng chuẩn hoá đầu vào.

---

## 16. Nguồn luật và phiên bản

### 16.1. File luật đang chạy

| File | Việc |
|---|---|
| `src/main/resources/vads/vads-1.0-rules.json` | Thành phần, thứ tự, từ khoá, tiền tố hành chính, alias tỉnh, nhãn phố cổ, brand KĐT |
| `src/main/resources/vads/vads-1.0-abbreviations.json` | Từ điển viết tắt và điều kiện ngữ cảnh |
| [building-street-boundaries.txt](src/main/resources/vads/building-street-boundaries.txt) | Mỗi dòng dữ liệu gồm mã tỉnh, phần cuối tên công trình, số nhà và tên đường, phân cách bằng dấu `\|`. |
| `src/main/resources/application.yml` | `vnadmin.vads.rules-resource`, `vnadmin.vads.abbreviations-resource` |

Đổi luật hoặc từ điển thì tăng `rulesVersion` / `abbreviationsVersion`. Đổi hợp đồng response thì tăng `normalizationVersion`.

### 16.2. Mã nguồn chính

| Package / lớp | Việc |
|---|---|
| `api.AddressNormalizationController` | `POST /normalize` |
| `api.AddressAutocompleteController` | `GET /autocomplete` |
| `normalization.VadsAddressNormalizer` | Pipeline VADS |
| `normalization.service.AddressNormalizationService` | Gắn thư viện + GIS + dựng response |
| `address.AddressAutocompleteService` | Gợi ý |
| `address.AddressLibraryService` | `addressId` |
| `building.BuildingLibraryService` | `buildingId` |

### 16.3. Kiểm thử đối chiếu

- `src/test/resources/vads/vads-test-cases.json` — bộ tình huống VADS
- `src/test/java/vn/pmtn/vnadmin/api/AddressNormalizationControllerTest.java` — hợp đồng normalize
- `src/test/java/vn/pmtn/vnadmin/api/AddressAutocompleteControllerTest.java` — hợp đồng autocomplete
- [BuildingBoundaryTest.java](src/test/java/vn/pmtn/vnadmin/normalization/BuildingBoundaryTest.java) kiểm tra ranh giới tên toà, mã có số và mốc tham chiếu.
- [AddressNormalizeIntegrationTest.java](src/test/java/vn/pmtn/vnadmin/address/AddressNormalizeIntegrationTest.java) đối chiếu loại và ID từng dòng với `componentList` khi chuẩn hoá lặp lại.
- [NormalizationCorpus.java](src/test/java/vn/pmtn/vnadmin/normalization/NormalizationCorpus.java) chạy bộ chuẩn hoá với danh mục hành chính chỉ đọc. Dùng cùng một CSV theo đúng thứ tự để tạo `target/before.jsonl` và `target/after.jsonl`, rồi chạy `python src/test/compare_building.py`. Hai tệp `target/building-diff.csv` và `target/building-review.csv` chứa dữ liệu địa chỉ, cần giữ cục bộ. Phép so sánh này kiểm tra kết quả nhận diện, không kiểm tra ID thư viện.

Khi sửa luật, chạy lại các test này và gọi thử các ví dụ ở [mục 12](#12-ví-dụ-đầy-đủ).

Bộ test dùng danh mục giả lập nhỏ. Một số tên trên danh mục sống có thể bị nhận là đơn vị hành chính cũ dù test giả lập vẫn giữ chúng làm tên đường. Khi lệch, lấy hành vi API sống làm chuẩn cho tài liệu này. Ví dụ điển hình: tên trần `Nguyễn Trãi`.

### 16.4. Phiên bản hợp đồng cần nhớ

| Mốc | Thay đổi đã vào bản đang chạy |
|---|---|
| VADS 1.0 gốc | Thứ tự cố định, viết đầy đủ, không suy diễn dấu `/` |
| API normalize | `wardCode` có thẩm quyền; không gọi `/parse` `/resolve` |
| VADS-1.2.1 | Chỉ còn `NORMALIZED` / `UNRESOLVED`; root chuẩn bị `null` khi unresolved; `partialNormalized` |
| Response location | Một `selectedLocation.address`, toà nằm trong `address.building`, thêm `ward` bbox |
| Nhãn chuẩn | `Số`, `Toà`, `hoá`, `uỷ` |
| Autocomplete | Gợi ý theo thành phần trên `/api/v1`; tìm compact; chỉ trả chữ đã chuẩn hoá |
| Thư viện | Mọi normalize cấp `addressId`; `NORMALIZED` ghi `address_component` |

### 16.5. Tài liệu này thay thế

Sau khi dùng `README-VADS.md` làm bản lưu trữ, các file mô tả rời về VADS / normalize / autocomplete / building library không còn là nguồn đọc chính. Khi hành vi API đổi, cập nhật **file này trước**.

---

**VADS — một `wardCode`, một địa chỉ chi tiết, một chuỗi chuẩn, một `addressId`.**
