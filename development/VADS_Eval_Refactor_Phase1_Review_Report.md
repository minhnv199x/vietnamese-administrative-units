# Báo cáo đánh giá Eval 20k – Refactor Phase 1

**Ngày chạy:** 2026-12-16  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Baseline:** `doc/eval-data6-v1.0.13/` (rules 1.0.13)  
**Candidate:** `doc/eval-data6-refactor-phase1/`  
**Input:** `doc/data-6.csv` (20.000 dòng)  
**Thời gian chạy:** ~276 giây  

> Mục đích báo cáo: phục vụ **review thủ công** trước khi quyết định merge / chỉnh tiếp.  
> Không dùng tỷ lệ `NORMALIZED` làm KPI độc lập (theo plan §1.3, §8).

---

## 1. Kết luận ngắn (để review)

| Hạng mục | Đánh giá sơ bộ |
|----------|----------------|
| API ổn định | **Đạt** — HTTP 200/400 không đổi |
| P0-B bảo toàn ngoặc | **Cải thiện rõ** — gần hết strip mặc định |
| P0-A mã tòa ghép | **Cải thiện rõ** — không còn tách `N07`/`B2` kiểu cũ |
| P0-D status + conflict | **Đúng hướng** — 0 bản ghi `NORMALIZED` còn `ADMIN_INPUT_CONFLICT` |
| P0-C slash | **Giữ được** — gần như không đổi |
| Chất lượng tổng thể | **Mixed** — bảo toàn thông tin tăng, nhưng phân loại sau preserve còn thô; `NORMALIZED` giảm có chủ đích |

**Khuyến nghị tạm:** Không merge production chỉ dựa trên số `NORMALIZED`. Nên duyệt các nhóm dưới đây (correction / regression / unverified), rồi quyết định patch nhỏ tiếp theo.

---

## 2. Thống kê tổng hợp

### 2.1. Status / HTTP

| Chỉ tiêu | Baseline 1.0.13 | Refactor | Δ |
|----------|----------------:|---------:|--:|
| HTTP 200 | 19 888 | 19 888 | 0 |
| HTTP 400 | 112 | 112 | 0 |
| NORMALIZED | 16 581 | 15 943 | **−638** |
| PARTIALLY_NORMALIZED | 2 448 | 3 146 | **+698** |
| UNRESOLVED | 859 | 799 | **−60** |
| Tỷ lệ NORMALIZED | 82.9% | 79.7% | −3.2 pp |

### 2.2. Mức độ thay đổi nội dung

| Chỉ tiêu | Số dòng |
|----------|--------:|
| Đổi `normalizedDetail` | **1 207** |
| Đổi `status` | **783** |
| Đổi HTTP | 0 |

### 2.3. Ma trận chuyển status

| Chuyển | Số dòng | Ý nghĩa gợi ý |
|--------|--------:|---------------|
| `NORMALIZED → PARTIALLY_NORMALIZED` | **687** | Chủ yếu status-gate conflict + giữ nội dung chưa typed |
| `UNRESOLVED → PARTIALLY_NORMALIZED` | 47 | Có thêm component từ nội dung trước đây bị mất |
| `PARTIALLY_NORMALIZED → NORMALIZED` | 36 | Có cải thiện cấu trúc |
| `UNRESOLVED → NORMALIZED` | 13 | Cải thiện nhận diện |

---

## 3. Warning theo số bản ghi unique

(Đếm **số row có warning**, không phải số lần lặp trong chuỗi.)

| Warning | Baseline | Refactor | Δ | Đánh giá sơ bộ |
|---------|--------:|---------:|--:|----------------|
| PARENTHETICAL_NOTE_REMOVED | 1 080 | **3** | **−1 077** | Correction lớn (INV-06) |
| INSTRUCTION_NOISE_REMOVED | 139 | 6 | −133 | Ít strip `CUỐI`/`ĐẦU`; side-effect cần xem |
| DETAIL_ADDRESS_EMPTY | 146 | 131 | −15 | Hơi tốt hơn |
| BUILDING_UNVERIFIED | 251 | 248 | −3 | Ổn |
| SLASH_STRUCTURE_UNRESOLVED | 1 910 | 1 919 | +9 | Gần như giữ nguyên |
| STREET_UNVERIFIED | 9 516 | 9 579 | +63 | Side-effect preserve |
| ADMIN_INPUT_CONFLICT | 310 | 326 | +16 | Nhẹ |
| ADMIN_MAPPING_UNRESOLVED | 104 | 118 | +14 | UNKNOWN admin giữ lại |
| DUPLICATE_COMPONENT | 1 837 | 2 018 | **+181** | Paren/alias tạo thêm component |
| COMPONENT_TYPE_UNRESOLVED | 3 093 | 3 502 | **+409** | Preserve trước, classify sau |
| FULL_ADDRESS_MISMATCH | 2 | 3 | +1 | Cần xem 1 case mới |

### Status-gate (INV-09)

| Chỉ tiêu | Baseline | Refactor |
|----------|--------:|---------:|
| `NORMALIZED` **và** có `ADMIN_INPUT_CONFLICT` | **221** | **0** |

Đây là điểm đạt yêu cầu plan: không còn “status sạch” khi còn xung đột hành chính.

---

## 4. Phân nhóm thay đổi để review

Phân loại theo plan §7.2. Vì chưa có ground truth đầy đủ cho 20k, hầu hết là **changed-but-unverified**; chỉ các case P0 đã khóa test được coi là correction chắc hơn.

### 4.1. Nhóm A — Parenthetical preserve (~975 dòng đổi detail có dấu `(`)

**Hướng đúng (candidate correction):**

| Row | Input (rút) | Trước | Sau |
|----:|-------------|-------|-----|
| 37 | `81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)` | mất ngoặc | giữ `Ngõ 323/83`, `Xuân Đỉnh` |
| 46 | `… (SẢNH 33 PHAN BỘI CHÂU)` | mất sảnh | giữ `Sảnh 33` |
| 67 | `P12A06 (TẦNG 13, PHÒNG 06), HH2A…` | mất tầng/phòng | giữ `Tầng 13`, `Phòng 06` |
| 179 | `(LÀNG CAO XÁ CŨ)` | mất alias | giữ `Làng Cao Xá Cũ` |

**Cần review (unverified / có rủi ro regression chất lượng):**

| Row | Vấn đề |
|----:|--------|
| 5 | `(MỚI)/(379 CŨ)` → tạo thêm `Số nhà 379`, `Mới`, `Cũ` + DUPLICATE |
| 362 | `(17H30 PK ĐÓNG CỬA)` — ghi chú giờ mở cửa bị parse thành địa chỉ |
| 253 | ngoặc lặp tên → `VÂN ĐIỀM, VÂN ĐIỀM` |

**Hỏi review:** Có chấp nhận temporary `PARTIALLY` / `DUPLICATE` để đổi lấy bảo toàn thông tin, rồi phân loại ACCESS/ALIAS/NOISE ở vòng sau?

### 4.2. Nhóm B — Mã tòa ghép (ít nhất 19 case tách đôi rõ)

**Candidate correction:**

| Row | Trước | Sau |
|----:|-------|-----|
| 6274 | `Tòa N07, Tòa B2` | `Tòa N07 B2` |
| 1319 / 2702 / … | `Tòa N01, Tòa T4` | `Tòa N01 T4` |
| 8 | `Tòa nhà N07, Tòa B1.1` | `Tòa nhà N07 B1.1` |
| 225 | `Tòa CT3B, Tòa X2` | `Tòa CT3B X2` (tên khu còn unresolved) |

**Hỏi review:** Có case nào phải **tách** hai tòa thật (hai keyword/separator) mà rule hiện tại đang gộp sai không?

### 4.3. Nhóm C — Status-only (detail không đổi)

Ví dụ row 56, 79, 85, 227…: detail giống baseline, chỉ `NORMALIZED → PARTIALLY` vì còn `ADMIN_INPUT_CONFLICT`.

**Đánh giá đề xuất:** Đây là **correction theo contract chất lượng** (INV-09), không phải regression nội dung.

### 4.4. Nhóm D — `CUỐI` / access phrase (~25 dòng)

Trước đây bị strip (`INSTRUCTION_NOISE_REMOVED`); nay giữ nhưng thường thành token/`COMPONENT_TYPE_UNRESOLVED`:

| Row | Sau (vấn đề) |
|----:|--------------|
| 43 / 1584 / 1609 | `CUỐI, Ngách …` — `CUỐI` đứng riêng |
| 337 | `…, Cuối, Duy Tân` |
| 387 | `Ngách Cuối Cùng Của` — gộp tốt hơn bản cũ |

**Hỏi review:** Ưu tiên map `CUỐI`/`ĐẦU` → `ACCESS_INFORMATION` / LANDMARK, hay tạm chấp nhận unresolved?

### 4.5. Nhóm E — Admin UNKNOWN giữ lại

Ví dụ row 72, 109, 1066: phần phường/tỉnh không map được trước đây bị xóa; nay còn trong detail → thường kéo xuống `PARTIALLY`.

**Đúng INV-02**, nhưng output “xấu hơn” về mặt thẩm mỹ. Cần quyết định product: giữ raw admin unknown hay strip + warning như cũ.

### 4.6. Case đặc biệt cần đối chiếu catalog thật

| Row | Input | Baseline | Refactor (API thật) | Ghi chú |
|----:|-------|----------|---------------------|---------|
| 1123 | `84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY` | `… Xã, GIÂY` (cắt sai) | `… Ấp Lộ 25 -` + strip admin | Trên **FakeIndex** unit test giữ `Xã Dầu Giây`; trên **catalog production** hành vi khác — cần review riêng |

---

## 5. Checklist nghiệm thu theo plan (tạm thời)

| # | Tiêu chí | Trạng thái eval |
|---|----------|-----------------|
| 1 | Raw input truy vết được | Có (`rawDetailAddress` + spans nội bộ) |
| 2 | Không âm thầm mất token ngoặc | **Gần đạt** (1080 → 3 strip) |
| 3 | Không tách mã tòa ghép tùy tiện | **Đạt trên sample P0 + nhóm B** |
| 4 | Slash không split mù | **Đạt** (+9 warning, không đổi bản chất) |
| 5 | Không `NORMALIZED` khi conflict hành chính | **Đạt** (221 → 0) |
| 6 | Extractor/resolver tách lớp đầy đủ | **Chưa** (refactor tối thiểu) |
| 7 | Báo cáo correction/regression/unverified | **Báo cáo này** — chờ human label |
| 8 | Regression = 0 trên fixture đã khóa | Unit/P0 suite xanh; 20k chưa có expected đầy đủ |

---

## 6. Đề xuất hướng xử lý tiếp (sau khi review)

Theo mức ưu tiên review:

1. **Chốt policy ngoặc:** whitelist noise (giờ mở cửa, “cách … km”) vs ACCESS/ALIAS/FORMER — giảm case như row 362.  
2. **Typed access cho `CUỐI`/`ĐẦU`/`SẢNH`:** tránh component rời / unresolved.  
3. **Dedup sau preserve:** số nhà trùng giữa ngoài ngoặc và trong ngoặc (row 37).  
4. **Đối chiếu row 1123 trên catalog production** vs FakeIndex.  
5. **Không tối ưu lại `NORMALIZED`** bằng cách strip lại thông tin.

---

## 7. Tài liệu / artifact liên quan

| File | Vai trò |
|------|---------|
| `doc/eval-data6-v1.0.13/` | Baseline đóng băng |
| `doc/eval-data6-refactor-phase1/` | Kết quả candidate (summary, csv, jsonl) |
| `development/VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md` | Plan gốc |
| `development/VADS_Current_Architecture_Assessment.md` | Phase 0 |
| `development/VADS_Refactor_Progress_Report.md` | Tiến độ code |
| `src/test/resources/vads/vads-p0-regression-cases.json` | Fixture P0 đã khóa |

---

## 8. Kết luận để hội chấm

Refactor phase 1 **đúng hướng bất biến** (bảo toàn thông tin, không ép status sạch khi còn conflict, sửa mã tòa ghép). Eval 20k cho thấy trade-off có chủ đích: giảm `NORMALIZED`, tăng partial/unresolved-type warnings.

**Cần quyết định của người đánh giá:**

1. Có chấp nhận trade-off hiện tại để tiếp tục vòng phân loại (ACCESS/ALIAS/NOISE)?  
2. Những nhóm nào (4.1 noise-paren, 4.4 CUỐI, 4.5 UNKNOWN admin, row 1123) là blocker trước merge?  
3. Có yêu cầu chạy thêm vòng eval sau patch nhỏ, hay đủ để merge branch nội bộ?
