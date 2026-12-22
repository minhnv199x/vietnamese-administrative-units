# VADS Refactor Audit (v1.1 – Giai đoạn 0)

**Date:** 2026-12-17  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**HEAD (at audit):** `13e75d8` (+ uncommitted refactor work from Phase 1–5 of v1.0)  
**Plan:** `VADS_Java_Rule_Engine_Refactor_v1.1.md`  
**Baseline eval:** `doc/eval-data6-v1.0.13/` vs `doc/eval-data6-refactor-phase1/`  
**Scope:** Read-only mapping of current code; **no new logic in this deliverable**.

---

## 1. Call flow thực tế

```text
POST /api/v1/addresses/normalize
  AddressNormalizationController
    → AddressNormalizationService.normalize
        → SelectedAdministrativeUnitResolver.resolve(wardCode)   // HTTP 400 nếu invalid/NULL
        → VadsAddressNormalizer.normalize(detail, full, selected)
            1. sanitize(detail): Preprocessor → Tokenizer → AdministrativeSuffixSanitizer
            2. VadsAddressSegmenter.segment(tokens, removed[])
            3. VadsComponentRecognizer.recognize(...)
            4. (optional) sanitize(full); remainingKey mismatch → FULL_ADDRESS_MISMATCH
            5. collect mention/note/noise warnings
            6. VadsAddressValidator.validate → candidate status
            7. VadsAddressFormatter.format → flat normalizedDetail
            8. StatusEvaluator.evaluate(status, warnings)
            9. buildRuleTrace + NormalizationResult
        → toResponse (DTO)  // ruleTrace / removedContent KHÔNG expose
```

**Orchestrator:** `normalization/VadsAddressNormalizer.java`.

---

## 2. Class map

| Class | Trách nhiệm | Mutate raw? | Mutate kết quả? |
|-------|-------------|-------------|-----------------|
| `VadsTextPreprocessor` | NFC, whitespace, offset map | Không (copy) | PreprocessedText |
| `VadsTokenizer` | Token + separator `( ) , ; \|` | Không | List\<Token\> |
| `AdministrativeSuffixSanitizer` | Strip admin / noise paren / instruction; KEEP paren inners | Không | `removed[]`, mentions, ledger |
| `VadsAddressSegmenter` | Anchor + free span; compound tower valueEnd | Không | Segments |
| `VadsComponentRecognizer` | Phân loại + heuristic + post-pass | Không | **Có** — list components/unresolved |
| `VadsAddressValidator` | Duplicate, slash, empty, status ứng viên | Không | Enriched structureStatus |
| `VadsAddressFormatter` | Sort + join **một** danh sách phẳng | Không | Output string |
| `StatusEvaluator` | Hạ NORMALIZED nếu BLOCKING warning | Không | Status |
| `PreservationValidator` | Kiểm tra token được bảo toàn | Không | **Chưa gắn pipeline** |
| `RuleTraceEvent` / `RemovedContent` | Audit nội bộ | — | Có trên NormalizationResult, không API |

**Kết luận kiến trúc:** Chưa có Candidate Registry / Resolver độc lập. Quyết định vẫn là “commit sớm + post-pass mutate”. Không được tuyên bố đã có Resolver đầy đủ.

---

## 3. Warning map (P0-relevant)

| WarningCode | Nơi phát sinh | BLOCKING → không NORMALIZED? |
|-------------|---------------|------------------------------|
| PARENTHETICAL_NOTE_REMOVED | Sanitizer noise paren → Normalizer | Không (INFO) |
| INSTRUCTION_NOISE_REMOVED | Sanitizer instruction/directional → Normalizer | Không |
| COMPONENT_TYPE_UNRESOLVED | Recognizer `fromFreeSpan` (+ UnresolvedComponent) | Gián tiếp: unresolved ≠ ∅ → PARTIAL ở Validator |
| DUPLICATE_COMPONENT | Validator (type count, `!allowsMultiple`) | **Không** |
| SLASH_STRUCTURE_UNRESOLVED | Validator (HOUSE/LANE/ALLEY có `/`) | **Không** |
| ADMIN_INPUT_CONFLICT | Mention CONFLICT → Normalizer | **Có** (StatusEvaluator) |
| ADMIN_MAPPING_UNRESOLVED | Mention UNKNOWN → Normalizer | **Có** |
| FULL_ADDRESS_MISMATCH | remainingKey detail≠full | **Có** |
| STREET_UNVERIFIED / BUILDING_UNVERIFIED | Recognizer CONTEXT_INFERENCE | Không |
| DETAIL_ADDRESS_EMPTY | Validator | **Có** |

`StatusEvaluator.BLOCKING` hiện tại:

```text
ADMIN_INPUT_CONFLICT | ADMIN_MAPPING_UNRESOLVED | FULL_ADDRESS_MISMATCH | DETAIL_ADDRESS_EMPTY
```

→ **P0.4 gap:** `DUPLICATE_COMPONENT`, `SLASH_STRUCTURE_UNRESOLVED` (và ERROR-class unresolved semantics) vẫn có thể đi kèm `NORMALIZED`.

---

## 4. ComponentType / formatter flatten

**Có sẵn:** ORGANIZATION, LANDMARK, BUILDING, TOWER, HOUSE_NUMBER, UNIT, …  

**Thiếu so với v1.1 §4.1:** ACCESS_INFORMATION, OPERATIONAL_NOTE, ALTERNATE/FORMER_ADDRESS (vai trò riêng).  

**Lệch taxonomy:** keyword `sảnh` / `cổng` đang map **BUILDING**, không phải access.

**Formatter:** mọi `RecognizedComponent` + `UnresolvedComponent` → một chuỗi `normalizedDetail` (flatten). Không có kênh primary vs alternate vs access vs note.

---

## 5. Hotspot P0.1–P0.5 → file/method

| P0 | Nguyên nhân gốc trong code | File / method |
|----|----------------------------|---------------|
| **P0.1** Org/mã cơ sở → HOUSE_NUMBER/BUILDING | Keyword `số` + `ValueKind.CODE` nhận mọi code-like (`TT021`); sau FLOOR free-span → BUILDING; lexicon ORGANIZATION thiếu `trung tâm` (chăm sóc…) | `VadsComponentRecognizer.fromKeyword/fromFreeSpan`; `VadsPatterns`; `vads-1.0-rules.json` |
| **P0.2** Ngoặc KEEP flatten | KEEP chỉ xóa `()`; token trong ngoặc vào stream chính → recognizer tạo HOUSE_NUMBER trùng / street phụ | `AdministrativeSuffixSanitizer.removeParentheticalNotes` |
| **P0.3** Access cổng → HOUSE_NUMBER | Không type ACCESS; `cổng`/`sảnh` = BUILDING; số sau VÀO CỔNG bị `isHouseNumberLike` | Sanitizer KEEP + Recognizer free-span |
| **P0.4** Status gating thiếu | BLOCKING set hẹp; DUPLICATE/SLASH không hạ status | `StatusEvaluator` |
| **P0.5** Cắt tên / mismatch | Admin strip vs remainingKey; boundary tên riêng | Sanitizer + Normalizer full compare |

---

## 6. Provenance hiện có

| Artifact | Có? | API? |
|----------|-----|------|
| rawStart/rawEnd trên component/unresolved | Có | Có |
| ruleTrace | Có (synthesize) | **Không** |
| removedContent ledger | Có (noise paren) | **Không** |
| Candidate accept/reject log | **Không** | — |
| Parenthetical kind / role | **Không** | — |

---

## 7. Khoảng trống vs kiến trúc mục tiêu v1.1

1. Không có lớp thông tin PRIMARY / ENTITY / ACCESS / ALTERNATE / NOTE trước format.  
2. Không có Resolver evidence-based; post-pass mutate list.  
3. KEEP paren = flatten (đúng bảo toàn raw, sai semantics).  
4. Status severity catalog chưa đủ.  
5. `normalized_clean` trong eval script ≈ “NORMALIZED + has location”, **không** = không warning ERROR.

---

## 8. Gate Giai đoạn 0

- [x] Entry + call flow  
- [x] Class / warning / status map  
- [x] P0 hotspot gắn file  
- [x] Xác nhận **chưa** có Candidate Registry/Resolver đầy đủ  
- [x] Baseline hash + eval folders ghi nhận  

**Next (Giai đoạn 1):** phân loại 1.207 dòng đổi → `change-impact-review.md` (agent đề xuất; P0 cần human review).  
**Không sửa logic cho đến khi có regression tests tái hiện P0 (Giai đoạn 2).**
