# VADS – Đánh giá kiến trúc hiện tại (Phase 0)

**Phiên bản:** 1.0  
**Ngày:** 2026-12-16  
**Phạm vi:** Khảo sát read-only module chuẩn hóa địa chỉ Java; không sửa code.  
**Nguồn plan:** `development/VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md`  
**Rules trên classpath:** `vads-1.0-rules.json` → `rulesVersion` **1.0.13**; `vads-1.0-abbreviations.json` → `abbreviationsVersion` **1.0.6**.

---

## 1. Tóm tắt điều hành

Hệ thống chuẩn hóa VADS nằm trong **một** module Maven/Spring Boot (`vietnamese-administrative-units`), package `vn.pmtn.vnadmin.normalization.*`. Pipeline tuyến tính:

```text
preprocess → tokenize → admin sanitize → segment → recognize → validate → format
```

Điểm mạnh: data-driven keywords/abbreviations, giữ slash nguyên văn, đã có `rawStart`/`rawEnd`, `UnresolvedComponent.candidateTypes`, và một số consistency pass sau nhận diện.

Điểm lệch so với kiến trúc mục tiêu: **không** có lớp candidate registry / resolver độc lập; rule heuristic **mutate** danh sách component trong recognizer; sanitizer **xóa toàn bộ** nội dung ngoặc; status **không** bị hạ khi còn warning nghiêm trọng (`ADMIN_INPUT_CONFLICT`, mất token, …).

**Khuyến nghị Phase tiếp theo:** không rewrite toàn bộ. Refactor từng lớp theo adapter (giữ pipeline), bắt đầu bằng test baseline + trace tối thiểu (Giai đoạn 1), rồi bảo toàn dữ liệu (Giai đoạn 2).

---

## 2. Entry points và ranh giới module

| Vai trò | File | Ghi chú |
|---------|------|---------|
| HTTP | `api/AddressNormalizationController.java` | `POST /api/v1/addresses/normalize` |
| Service | `normalization/service/AddressNormalizationService.java` | Resolve ward → gọi normalizer → DTO |
| Pipeline | `normalization/VadsAddressNormalizer.java` | **Entry chính** của rule engine |
| Config | `normalization/service/VadsNormalizationConfig.java` | Bean `VadsRules`, `VadsAddressNormalizer` |
| Ward resolve | `normalization/service/SelectedAdministrativeUnitResolver.java` | Catalog theo `wardCode` |
| Exception | `api/AddressNormalizationExceptionHandler.java` | `wardCode` NULL / không tồn tại → HTTP 400 |

**Ngoài phạm vi VADS detail normalizer:** `vn.pmtn.vnadmin.parser.*` (legacy admin parse/convert).

**Contract input:** `detailAddress` + `fullAddress` + `wardCode`. Ward/province luôn lấy từ catalog theo `wardCode`; text hành chính trong input chỉ tạo warning/mention.

---

## 3. Cây package hiện tại

```text
vn.pmtn.vnadmin.normalization
├── VadsAddressNormalizer          # orchestrator
├── VadsAddressValidator           # status + structural warnings
├── VadsAddressFormatter           # thứ tự / join output
├── NormalizationResult / NormalizationStatus
├── RecognizedComponent / UnresolvedComponent
├── ComponentSource / StructureStatus
├── VadsWarning / WarningCode / WarningLevel
├── text/                          # preprocess + tokenize
├── admin/                         # strip admin + notes/noise
├── parse/                         # segment + recognize
├── rules/                         # JSON-backed model
└── service/                       # Spring + catalog index
```

**Resources:**

- `src/main/resources/vads/vads-1.0-rules.json`
- `src/main/resources/vads/vads-1.0-abbreviations.json`

**Tests hiện có:** `VadsAddressNormalizerTest`, `VadsFixtureCasesTest`, `PolicyQ1toQ10Test`, service/controller/rule/text tests.

---

## 4. Luồng xử lý hiện tại (chi tiết)

```text
AddressNormalizationController
  → AddressNormalizationService.normalize(request)
      → SelectedAdministrativeUnitResolver.resolve(wardCode)
      → VadsAddressNormalizer.normalize(detail, full, selected)
```

Trong `VadsAddressNormalizer.normalize`:

1. **Sanitize detail** — `VadsTextPreprocessor` → `VadsTokenizer` → `AdministrativeSuffixSanitizer`
2. **Segment** — `VadsAddressSegmenter.segment(tokens, removed[])`
3. **Recognize** — `VadsComponentRecognizer.recognize(...)`
4. **Gộp warnings** — admin mentions, notes/noise, full↔detail mismatch, recognition
5. **Validate** — `VadsAddressValidator.validate` → `NormalizationStatus`
6. **Format** — `VadsAddressFormatter.format` → `normalizedDetail` / `normalizedFull`

```text
raw text
  → PreprocessedText (NFC, whitespace; giữ / - .)
  → List<Token> (word + separator; bare/fold; char spans)
  → SanitizedInput (boolean[] removed; AdminMention[]; strippedNotes/Noise)
  → List<Segment> (anchor | free span)
  → RecognitionResult (components, unresolved, warnings)
  → Validation (status, enriched components)
  → Formatted strings + ordered components
```

---

## 5. Mapping lớp hiện tại → kiến trúc mục tiêu

| Lớp mục tiêu (plan §4) | Hiện trạng | Gap |
|------------------------|------------|-----|
| RawAddress immutable | Raw còn trong `NormalizationResult`; preprocess tạo bản copy có span map | Chưa có type `RawAddress` riêng; raw không bị ghi đè — **đạt phần lớn INV-01** |
| Input Validation | Ward resolve trước pipeline; HTTP 400 khi ward invalid | Đã tách khỏi parser — **OK** |
| Tokenizer / Span Builder | `VadsTokenizer` + `Token` + `PreprocessedText` offsets | Không có multi-segmentation candidate; segmenter quyết định ranh giới sớm |
| Candidate Extractors | Logic nằm trong `VadsAddressSegmenter` + `VadsComponentRecognizer` (+ post-pass `reclassify*`) | Extractor không độc lập; ghi thẳng vào list component |
| Candidate Registry | Không có | Chỉ `UnresolvedComponent.candidateTypes` (soft hint) |
| Context & Constraint Resolver | Implicit: thứ tự heuristic + post-pass mutate | Không có ACCEPTED/REJECTED audit; không hard-constraint gate |
| Normalizer / Formatter | `VadsAddressFormatter` | Không nhận unresolved span như first-class ledger |
| Preservation Validator | **Không có** | Token bị `removed[]` chỉ còn warning string |
| Address Consistency Validator | Một phần trong `VadsAddressValidator` + post-pass recognizer | Thiếu quan hệ cha-con / conflict minh bạch |
| Status Evaluator | `VadsAddressValidator` | Warning severity **không** hạ status; `ADMIN_INPUT_CONFLICT` vẫn có thể `NORMALIZED` |
| Audit Trace | Partial: `rawStart/End`, `ComponentSource`, warnings | Không có Rule ID ổn định / decision log |

---

## 6. Nơi mutate / xóa / phân loại / quyết định status

### 6.1. Mutate chuỗi

| Stage | Class | Hành vi |
|-------|-------|---------|
| Preprocess | `text/VadsTextPreprocessor` | NFC, collapse whitespace, map dấu ngoặc/trích dẫn “fancy”; **không** đổi `/` `-` `.` |
| Matching fold | `text/VadsText` | NFD strip diacritics → `foldKey` (chỉ matching) |
| Format value | `parse/VadsComponentRecognizer` | `formatCode`, `formatName`, `formatHouseNumberValue`, street label |
| Output join | `VadsAddressFormatter` | Reorder + join `", "` |

Token là immutable record; “xóa” dùng `boolean[] removed` song song.

### 6.2. Xóa token / span

| Class | Cơ chế |
|-------|--------|
| `admin/AdministrativeSuffixSanitizer` | **Hotspot lớn (~690 dòng):** xóa toàn bộ `(...)` → `PARENTHETICAL_NOTE_REMOVED`; instruction noise; directional; admin segments; prefix admin; trailing province/ward |
| Segmenter | Bỏ qua token `removed` và separator như boundary |

**P0-B mapping:** `removeParentheticalNotes` xóa **mọi** nội dung trong ngoặc, không phân loại alternate/access/alias/noise.

### 6.3. Phân loại component

| Class | Vai trò |
|-------|---------|
| `parse/VadsAddressSegmenter` | Keyword / abbr / suffix anchors → `Segment`; `valueEnd` quyết định độ dài value |
| `parse/KeywordScanner` | Longest-first keyword |
| `parse/VadsComponentRecognizer` | Keyword→type; abbr senses; **free-span heuristics**; post-pass promote/split/reclassify/merge |
| `parse/VadsPatterns` | Shape: code / house number / building code / malformed |

**P0-A mapping (mã tòa ghép):** Trong `valueEnd`, keyword Tòa + `SHORT_CODE`/`isCodeLike` + digit có thể cắt value còn **một** token (`N07`), token tiếp (`B2`) thành free span → nhận diện thành Tòa thứ hai. Đây là nguyên nhân cấu trúc của regression `Tòa N07 B2` → `Tòa N07` + `Tòa B2`.

**P0-C mapping:** Slash được giữ trong value; validator gắn `StructureStatus.UNRESOLVED` + `SLASH_STRUCTURE_UNRESOLVED` — đúng hướng “không split mù”, nhưng chưa gắn marker grammar đầy đủ.

### 6.4. Quyết định status

```text
components empty → UNRESOLVED
unresolved non-empty OR chỉ toàn HOUSE_NUMBER → PARTIALLY_NORMALIZED
else → NORMALIZED
```

**Vi phạm INV-09 so với plan:** `ADMIN_INPUT_CONFLICT`, `PARENTHETICAL_NOTE_REMOVED`, `FULL_ADDRESS_MISMATCH`, `DETAIL_ADDRESS_EMPTY` (khi đã có path khác), `SLASH_STRUCTURE_UNRESOLVED` **không** chặn `NORMALIZED`.

---

## 7. Enum / model quan trọng

**`ComponentType`:** UNIT, ROOM, BED, KIOSK, FLOOR, STAIRCASE, BLOCK, TOWER, BUILDING, ORGANIZATION, VILLA, TOWNHOUSE, PLOT, HOUSE_NUMBER, LANE, ALLEY, KILOMETER_MARKER, STREET, RESIDENTIAL_GROUP, HAMLET, RESIDENTIAL_AREA, SUBDIVISION, URBAN_AREA, INDUSTRIAL_ZONE, FUNCTIONAL_ZONE, LANDMARK.

Đã có `ORGANIZATION` và `LANDMARK`; chưa có first-class FACILITY / DEPARTMENT / ACCESS_INFORMATION / ALIAS / FORMER_ADDRESS / UNRESOLVED type (dùng `UnresolvedComponent` riêng).

**Status:** `NORMALIZED` | `PARTIALLY_NORMALIZED` | `UNRESOLVED` — không có `NORMALIZED_WITH_WARNINGS` / `INVALID_INPUT` ở layer normalizer (invalid ward ở API).

**WarningCode (16):** gồm `PARENTHETICAL_NOTE_REMOVED` (INFO), `SLASH_STRUCTURE_UNRESOLVED`, `ADMIN_INPUT_CONFLICT`, `ADMIN_MAPPING_UNRESOLVED`, `STREET_UNVERIFIED`, `BUILDING_UNVERIFIED`, `COMPONENT_TYPE_UNRESOLVED`, `DUPLICATE_COMPONENT`, `DETAIL_ADDRESS_EMPTY`, …

**Provenance hiện có trên `RecognizedComponent`:** type, label, value, text, raw, rawStart/End, source, inputIndex, structureStatus.

---

## 8. Rule chồng lấn / xung đột quan sát được

| Vùng | Cách xử lý hiện tại | Rủi ro |
|------|---------------------|--------|
| Abbr `P` (Phường / Phòng / Căn hộ) | Admin sanitizer vs `SenseCondition` | Sai loại khi thiếu ngữ cảnh |
| Abbr `T` / `TT` | Sense có điều kiện | Ambiguous → warning hoặc ép sai |
| Keyword dài vs ngắn (`khu` vs `khu đô thị`) | Longest-first | Ổn nếu JSON đúng |
| StopWords vs LANDMARK (`gần`, `đối diện`) | Free-span trim stopWords; keyword vẫn anchor landmark | Có thể vừa strip vừa nhận |
| Admin strip vs keyword multi-word | `coveredPositions` chặn prefix trong keyword | Phức tạp, khó audit |
| Free-span tower vs street guess | Thứ tự heuristic trong `fromFreeSpan` | Quyết định sớm, khó rollback |
| Post-pass `reclassify*` / `split*` / `merge*` | Mutate list sau nhận diện | “Rule thứ hai” không có registry |
| Warnings vs status | Hầu hết warning không hạ status | `NORMALIZED` + conflict |

---

## 9. Ánh xạ lỗi P0 trong plan → hotspot code

| P0 | Ví dụ | Hotspot | Hướng sửa tối thiểu (không rewrite) |
|----|-------|---------|-------------------------------------|
| **P0-A** mã tòa ghép | `TÒA N07 B2`, `N01 T2`, `CT3 X2` | `VadsAddressSegmenter.valueEnd` (cắt single code) + free-span `isBuildingCodeLike` | Cho phép multi-token building code khi token kế là code-like; không tạo BUILDING thứ hai thiếu keyword; regression test bắt buộc |
| **P0-A** UNIT/FLOOR | `1301 TÒA 101`, `7 FLOOR`, `708 FLAT` | `reclassifyHouseNumberBeforeTowerCode`, `suffixAnchorAt` | Đã có hướng trong spec `docs/superpowers/specs/2026-12-16-vads-component-consistency-and-slash-design.md` — giữ và bảo vệ bằng fixture |
| **P0-A** `Tòa Tại` | `P2412 TẠI TÒA T5` | stopWords / free-span value | Đã cải thiện; cần regression lock |
| **P0-B** ngoặc | `(81 NGÕ…)`, `(SẢNH…)` | `AdministrativeSuffixSanitizer.removeParentheticalNotes` | Parse nội dung ngoặc thành candidate; chỉ strip khi noise whitelist; else unresolved/access |
| **P0-C** slash | `NGÕ 84/24`, `30/83/4` | Validator + patterns | Giữ nguyên (đã đúng hướng); cải thiện gắn marker; đừng split global |
| **P0-D** admin conflict | 310 conflict / 104 unresolved | Mentions → warning; status bỏ qua | Severity + Status Evaluator: conflict chưa giải quyết → không `NORMALIZED` sạch |
| **P0-E** cắt tên | `DẦU GIÂY` → `Xã` + `GIÂY` | Admin sanitizer / name boundary | AdministrativeCandidate cần cụm tên đầy đủ theo catalog; không cắt token đơn |

---

## 10. Những gì phiên bản hiện tại đã làm tốt (phải giữ)

Từ plan §2.3 và code/spec hiện có — **bắt buộc có regression trước khi refactor:**

1. `1301 TÒA 101 USILK…` → Căn hộ + Tòa + tên khu (không Số nhà).
2. `P2412 TẠI TÒA T5…` → không `Tòa Tại`.
3. `NHÀ CT1 A` → một BUILDING (merge letter tail).
4. `7 FLOOR` / `708 FLAT` → Tầng / Căn hộ (suffix anchors).
5. Slash số giữ nguyên + `SLASH_STRUCTURE_UNRESOLVED` / `structureStatus`.
6. Giảm `BUILDING_UNVERIFIED` / `DUPLICATE_COMPONENT` (cần so sánh eval, không phá).

Spec liên quan đã có: `docs/superpowers/specs/2026-12-16-vads-component-consistency-and-slash-design.md`.

---

## 11. Kế hoạch refactor nhỏ nhất (đề xuất sau Phase 0)

Tuân thủ plan §9–§10: **không** rewrite parser; mỗi giai đoạn commit + test + báo cáo riêng.

### Giai đoạn 1 – Test & trace (không đổi semantics)

1. Đóng băng 20k input (`doc/eval-data6*` hoặc nguồn baseline đã dùng).
2. Fixture regression từ mọi ví dụ P0 + case “đã làm tốt”.
3. Lưu output hiện tại làm **baseline** (không phải ground truth).
4. Trace tối thiểu: gắn `ruleId`/`sourceDetail` ổn định trên component/warning (additive, không đổi API public nếu contract cấm — ưu tiên field nội bộ / debug).
5. Script/báo cáo correction / regression / changed-but-unverified.

### Giai đoạn 2 – Bảo toàn dữ liệu

1. Thay `removeParentheticalNotes` “xóa hết” bằng phân loại span ngoặc (access / former / alias / noise / unresolved).
2. Removed-content ledger (span + reason + ruleId) thay vì chỉ string warning.
3. Preservation validator trên bộ fixture đã xác nhận.
4. Slash: giữ hành vi hiện tại; bổ sung gắn marker khi đủ evidence.

### Giai đoạn 3 – Candidate vs resolver (từng nhóm)

1. Adapter: `BuildingCandidateExtractor` / `UnitFloorExtractor` bọc logic hiện có; output candidate thay vì mutate sớm.
2. Registry + resolver với hard constraints (INV-03, INV-04, INV-07).
3. Sửa `valueEnd` / free-span tower để không tách mã ghép thiếu bằng chứng.
4. Gate: toàn bộ regression mã tòa ghép + UNIT/ROOM/FLOOR pass.

### Giai đoạn 4 – Validator & status

1. Severity: `ADMIN_INPUT_CONFLICT`, mất dữ liệu, `FULL_ADDRESS_MISMATCH` = blocking.
2. Status evaluator sau validator; không `NORMALIZED` khi còn lỗi nghiêm trọng.
3. Tương thích API: giữ 3 status hiện có; có thể thêm quality fields nếu cần (không tự đổi contract enum).

### Giai đoạn 5 – Mở rộng

1. ACCESS_INFORMATION / FACILITY / DEPARTMENT (additive hoặc map tạm sang LANDMARK/ORGANIZATION + unresolved).
2. Administrative boundary (Dầu Giây).
3. Chạy lại 20k; review từng nhóm changed.

---

## 12. Rủi ro và ràng buộc

1. Đang làm việc trên branch `main` (ahead origin); có thay đổi local chưa commit — **không** merge refactor trực tiếp lên main khi chưa có nhánh/worktree riêng và consent.
2. Expected output cho 20k **chưa** phải là ground truth; chỉ fixture P0 được xác nhận mới dùng làm gate regression = 0.
3. Không đổi contract API (`NormalizationStatus` values, response shape) nếu chưa phân tích client.
4. Không thêm if/else hardcode từng địa chỉ.
5. Spec consistency/slash (1.0.13) đã chọn “consistency pass sau nhận diện” — Phase 3 phải **tương thích** hướng đó, không đập bỏ pass hiện có trước khi có candidate layer.

---

## 13. Deliverable checklist Phase 0

- [x] Đọc module normalization Java
- [x] Liệt kê class / service / regex / rule / thứ tự thực thi
- [x] Xác định mutate / xóa / classify / status
- [x] Vẽ luồng hiện tại
- [x] Mapping rule → nhóm chức năng + chồng lấn
- [x] Đề xuất refactor nhỏ nhất theo giai đoạn
- [x] **Không sửa code** trong giai đoạn này

---

## 14. Kết luận Phase 0

Kiến trúc hiện tại là **rule engine tuyến tính + heuristic nhận diện nặng**, đã có một số cải thiện đúng hướng (UNIT trước Tòa, suffix FLOOR/FLAT, giữ slash, merge `CT1 A`). Các P0 còn lại bám vào hotspot rõ: **segmenter valueEnd (mã tòa ghép)**, **sanitizer xóa ngoặc**, **validator bỏ qua severity**, **thiếu preservation/audit**.

Bước tiếp theo đúng plan: **Giai đoạn 1 — regression suite + baseline + trace tối thiểu**, trước mọi thay đổi semantics.
