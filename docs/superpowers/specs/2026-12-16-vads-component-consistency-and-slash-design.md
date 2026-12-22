# VADS — Component consistency (nhóm 1) + slash structure (nhóm 2)

**Date:** 2026-12-16  
**Status:** Draft for review  
**Rules bump (planned):** `1.0.13` (rules) / abbreviations as needed  
**Eval baseline:** `doc/eval-data6-v1.0.12`

## 1. Mục tiêu

Gói hai nhóm lỗi có ảnh hưởng định vị / nghĩa thành phần trong **một** đợt thiết kế:

| Nhóm | Vấn đề | Mục tiêu đợt này |
|------|--------|------------------|
| **1 — P0-critical** | Nhận diện sai loại / ranh giới (im lặng, vẫn `NORMALIZED`) | Sửa quan hệ thành phần + consistency pass; không chỉ thêm từ khóa |
| **2 — P0** | Chuỗi số có `/` chưa mô hình hóa cấu trúc | Giữ nguyên chuỗi; gắn trạng thái cấu trúc rõ ràng; **không** parse phân cấp |

**Không nằm trong scope:** mở taxonomy ORGANIZATION / FACILITY / DEPARTMENT (nhóm 3 — P1), geocode, LLM.

## 2. Quyết định đã chọn

### D1 — Kiến trúc: consistency pass sau nhận diện (không rewrite graph)

Giữ pipeline hiện tại (segment → recognize → `reclassify*` → validate → format). Bổ sung / mở rộng **một lớp hậu xử lý quan hệ** trong `VadsComponentRecognizer` (và nếu cần, stop-token trong free-span), thay vì viết lại toàn bộ parser thành dependency graph.

### D2 — Nhóm 2: `structureStatus` tùy chọn trên component (additive)

Khi `HOUSE_NUMBER` / `ALLEY` / `LANE` (và tương đương có số + `/`) chứa `/`:

- Giữ nguyên `value` / `rawValue` (không tách thành nhiều component).
- Gắn `structureStatus: "UNRESOLVED"`.
- Tiếp tục emit warning `SLASH_STRUCTURE_UNRESOLVED` (tương thích client cũ đọc warning).

Khi không có `/` (hoặc không thuộc loại số có cấu trúc slash): **không** gửi field (JSON omit) — tránh nhiễu contract.

**Không** suy luận `ngõ / ngách / số nhà` từ vị trí từng phần của `/` trong đợt này.

### D3 — Nguyên tắc bất biến (giữ từ VADS D6)

Không được đánh mất thông tin gốc chỉ vì chưa xác định được loại / cấu trúc.  
Không được “sửa đẹp” thành `NORMALIZED` khi loại thành phần đã sai.

## 3. Các hướng đã cân nhắc

| | Hướng | Ưu | Nhược |
|---|--------|----|-------|
| A | Chỉ bổ sung keyword (`floor`, `flat`, …) | Nhanh | Không đủ — user đã chỉ ra quan hệ sai vẫn xảy ra |
| **B (chọn)** | Keyword + **suffix** + **consistency rules** + `structureStatus` omit-null | Đúng chỗ đau; API additive; ít rủi ro regression | Cần bộ fixture case nhóm 1 cẩn thận |
| C | Rewrite structural graph / full slash hierarchy parser | Đúng dài hạn | Quá lớn; dễ regression trên 20k eval |

## 4. Nhóm 1 — Consistency rules

### 4.1 Case neo (acceptance)

| ID | Input (rút gọn) | Kỳ vọng chính |
|----|-----------------|---------------|
| C1 | `1301 TÒA 101 USILK VĂN KHÊ` | `Căn hộ 1301`, `Tòa 101`, tên khu/cụm `Usilk Văn Khê` — **không** `Số nhà 1301` |
| C2 | `NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG` | Giữ cụm mã tòa `CT1 A` (hoặc `CT1A`); `Phòng 811`; `Đơn nguyên 2`; tên đô thị/khu không thành `Tòa …` |
| C3 | `… 7 FLOOR, 708 FLAT` | `Tầng 7`, `Căn hộ 708` — **cấm** `Số nhà 7` / `Số nhà 708` |
| C4 | `P2412 TẠI TÒA T5 KHU ĐÔ THỊ VINHOMES TIMES CITY` | Không tạo `Tòa Tại`; `Căn hộ 2412`, `Tòa T5`, KĐT brand |

### 4.2 Luật quan hệ (normative)

1. **Số đứng trước `TÒA` / `TÒA NHÀ` / `BUILDING` / tower-code**  
   - Nếu số khớp pattern căn hộ (3–4 chữ số ± chữ) **và** không có street-chain trong span → ưu tiên `UNIT`, không mặc định `HOUSE_NUMBER`.  
   - Mở rộng `reclassifyHouseNumberBeforeTowerCode` để cover cả keyword `Tòa 101` (không chỉ pattern `CT12`).

2. **Suffix typed units (số + keyword đứng sau)**  
   - Hỗ trợ: `N FLOOR|TẦNG|LẦU` → `FLOOR`; `N FLAT|APARTMENT|CĂN HỘ` → `UNIT`; (giữ `P./PHÒNG` theo ngữ cảnh ROOM/UNIT hiện có).  
   - Cơ chế: mở rộng segmenter/recognizer cho **value-before-keyword** (suffix) với tập keyword whitelist — không dựa vào free-span suy luận số nhà.

3. **Không tách mã tòa/house-code khi thiếu bằng chứng**  
   - Pattern kiểu `CT1 A`, `CT1A`, `NHÀ CT1 A`: ưu tiên một `BUILDING` value; chỉ tách khi có separator rõ hoặc keyword mới giữa hai phần.

4. **Stop-words / giới từ không thành component**  
   - Token fold ∈ `{tai, gan, doi dien, ke, cach, ...}` (danh sách cấu hình trong rules JSON) **không** được dùng làm value của `BUILDING`/`STREET`/`TOWER`.  
   - Nếu đứng một mình giữa hai component đã typed → bỏ khỏi free-span (hoặc strip như noise có kiểm soát), không tạo `Tòa Tại`.

5. **Consistency pass (bước 2)** — chạy sau các `reclassify*` hiện có:  
   - Nếu tồn tại `HOUSE_NUMBER` liền trước `BUILDING`/`TOWER` theo `inputIndex` và thỏa (1) → đổi thành `UNIT`.  
   - Nếu tồn tại `HOUSE_NUMBER` liền trước token/component được gắn FLOOR/FLAT suffix → đổi loại tương ứng (hoặc sửa ngay từ bước nhận diện suffix để pass chỉ còn kiểm tra).  
   - Nếu `BUILDING.label/value` chỉ là stop-word → loại bỏ component đó hoặc đẩy về unresolved **không** typed sai.  
   - Nếu sau pass vẫn có xung đột loại (ví dụ nhiều `HOUSE_NUMBER` từ FLOOR/FLAT) → hạ `PARTIALLY_NORMALIZED` khi cần (không bắt buộc nếu đã sửa hết).

### 4.3 Thay đổi kỹ thuật dự kiến

| Thành phần | Thay đổi |
|------------|----------|
| `vads-1.0-rules.json` | `floor`/`tầng`/`lầu` cho phép suffix; thêm `flat`/`apartment`; stopWords list |
| `vads-1.0-abbreviations.json` | nếu cần sense `FLAT` / glued |
| `VadsAddressSegmenter` | nhận diện anchor suffix (`value` rồi `keyword`) cho whitelist |
| `VadsComponentRecognizer` | mở rộng reclassify; stop-word trong free-span; gộp mã tòa |
| Tests | fixture + `VadsAddressNormalizerTest` cho C1–C4 |

## 5. Nhóm 2 — Slash structure

### 5.1 Hành vi hiện tại (giữ)

- `Ngõ 84/24`, `Ngách 27/24`, `30/83/4 Đường …` → **một** component, `value` giữ nguyên chuỗi có `/`.
- Validator đã gắn `SLASH_STRUCTURE_UNRESOLVED`.

### 5.2 Bổ sung contract

`AddressNormalizeResponse.ComponentItem` thêm field tùy chọn:

```text
structureStatus: "UNRESOLVED" | null/omitted
```

| Điều kiện | `structureStatus` |
|-----------|-------------------|
| type ∈ {HOUSE_NUMBER, ALLEY, LANE} và `value` chứa `/` | `"UNRESOLVED"` |
| Khác | omit |

`RecognizedComponent` thêm `StructureStatus structureStatus` (nullable; default null).

Warning `SLASH_STRUCTURE_UNRESOLVED` **giữ nguyên** (không thay thế bằng field).

### 5.3 Việc không làm trong đợt này

- Không tách `84/24` → hai `ALLEY`.
- Không đoán `30` = số nhà, `83` = ngõ, …
- Không thêm `RESOLVED` hierarchy model (để phase sau nếu có luật chính thức).

### 5.4 Acceptance nhóm 2

| Input | Kỳ vọng |
|-------|---------|
| `Ngõ 84/24` | một `ALLEY` value `84/24`, `structureStatus=UNRESOLVED`, có warning slash |
| `Ngõ 1/62/23` | tương tự, không tách |
| `30/83/4 Đường An Phú Đông 12` | `HOUSE_NUMBER` `30/83/4` + street; slash unresolved |
| `Ngách 27/24 Ngõ Thổ Quan` | `ALLEY` + `LANE`/street name; không tách slash |
| `Ngõ 466/67 Ngô Gia Tự` | một ngõ `466/67` + tên đường |

## 6. Ảnh hưởng API / versioning

- **Additive only:** thêm `structureStatus` (omit khi null). Client cũ bỏ qua field mới.
- Bump `rulesVersion` → `1.0.13` (hoặc bản kế tiếp khi implement).
- Không đổi `standard`/`version` VADS document level trừ khi đồng bộ doc `vads.md`.

## 7. Kiểm thử & eval

1. Unit/fixture: C1–C4 + slash table trên.  
2. Regression: `mvn test` full.  
3. Eval: `node doc/eval_data1.mjs data-6.csv eval-data6-v1.0.13`.  
4. So sánh vs `eval-data6-v1.0.12`:  
   - Case nhóm 1 trong bảng 4.1 phải đúng.  
   - Không tăng mạnh `NORMALIZED`-sai (ưu tiên sửa nghĩa hơn tăng rate).  
   - `SLASH_STRUCTURE_UNRESOLVED` vẫn hiện diện; không xuất hiện pattern tách ngõ kép từ một chuỗi `/`.

## 8. Thứ tự triển khai đề xuất

1. Stop-words + suffix FLOOR/FLAT (chặn C3, C4 nhanh).  
2. Mở rộng reclassify số trước TÒA / tower (C1).  
3. Gộp mã tòa `CT1 A` (C2).  
4. `structureStatus` trên model + DTO + validator gắn status.  
5. Eval + chỉnh edge cases.

## 9. Ngoài scope rõ ràng

- Nhóm 3 taxonomy (ORGANIZATION/FACILITY/DEPARTMENT/ACCESS_INFORMATION) — spec riêng.  
- Parse phân cấp dấu `/`.  
- Đổi ý nghĩa warning codes hiện có (chỉ bổ sung field).

## 10. Open points (chấp nhận mặc định nếu không phản hồi)

| # | Điểm | Mặc định |
|---|------|----------|
| O1 | `FLAT` → `UNIT` label `Căn hộ` hay label `Flat`? | Label `Căn hộ` (chuẩn hóa VADS) |
| O2 | Stop-word list có localize EN (`at`, `near`)? | Có: `at`, `near`, `opposite` cùng fold |
| O3 | `structureStatus` có trên `components` map hay chỉ `componentList`? | Cả hai nơi serialize `ComponentItem` |
