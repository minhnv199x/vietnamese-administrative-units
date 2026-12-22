# Response Contract Audit — VADS v1.2.1 (Giai đoạn 0)

**Date:** 2026-12-17  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Plan:** `VADS_Java_Rule_Engine_Refactor_v1.2.1.md`  
**Scope:** Read-only. No public API change in this deliverable.

---

## 1. Entry points

| Layer | Class | Notes |
|-------|-------|-------|
| HTTP | `AddressNormalizationController` | `POST /api/v1/addresses/normalize` |
| Request | `AddressNormalizeRequest` | `detailAddress`, `fullAddress`, `wardCode` (all `@NotBlank`) |
| Service | `AddressNormalizationService` | Resolve ward → normalize → DTO |
| Engine | `VadsAddressNormalizer` | sanitize → segment → recognize → validate → format → `StatusEvaluator` |
| Invalid ward | `SelectedAdministrativeUnitResolver` + exception handler | **HTTP 400** — not a normalization `status` |

**Consumers in workspace:** No Java/TS callers of this normalize endpoint found under `GIT/` (`vnadmin_service` is a different API surface). Primary consumers today: local eval (`doc/eval_data1.mjs`) and unit/integration tests. **Breaking response change is acceptable with eval/test updates**, but must be documented.

---

## 2. Current `status` values

`NormalizationStatus`: `NORMALIZED` | `PARTIALLY_NORMALIZED` | `UNRESOLVED`

| Producer | Behavior |
|----------|----------|
| `VadsAddressValidator` | empty → `UNRESOLVED`; unresolved spans or bare house-number → `PARTIALLY_NORMALIZED`; else `NORMALIZED` |
| `StatusEvaluator` | If candidate `NORMALIZED` + blocking warning → **downgrade to `PARTIALLY_NORMALIZED`** |

v1.2.1: only `NORMALIZED` | `UNRESOLVED`. Partial data moves to `partialNormalized` inside `UNRESOLVED`.

---

## 3. Current response shape vs v1.2.1

| Concern | Current API | v1.2.1 target |
|---------|-------------|---------------|
| Status | 3 values | 2 values |
| Detail field | `normalizedDetailAddress` | `normalizedDetail` |
| Full address | `normalizedAddress` (detail + wardFull + provinceFull [+ country?]) | same formula; **no district** (already true) |
| Raw | `rawDetailAddress`, `rawFullAddress` | `rawAddress` (single) |
| Components | `Map` + `componentList` (flat items) | structured arrays + ward/province from wardCode |
| Partial | N/A (PARTIAL status + root fields filled) | `partialNormalized` object; root nulls when UNRESOLVED |
| Warnings | `{code, level, field, text, message}` | + `severity` ERROR/FATAL, `reason`, `blocksNormalized`, `suggestedAction` |
| Non-address | `sideContents[]` (KEEP) | `NON_ADDRESS_CONTENT` warning → UNRESOLVED; not in detail |
| Extra | `administrative`, `unresolvedComponents`, `sourceMetadata`, `standard`/`version` | Plan samples omit; keep as non-conflicting extras or fold into `normalizationVersion`/`traceId` |

**`normalizedAddress` today** (`VadsAddressFormatter`):  
`detail parts + selected.wardFullName() + selected.provinceFullName() [+ country if rules]`.  
**Already wardCode-sourced; no district.** Align with §3.1.1 (optionally drop country from string if rules flag on).

---

## 4. Warning catalog gaps

| Code | Current level | Blocks NORMALIZED today? | v1.2.1 |
|------|---------------|--------------------------|--------|
| `ADMIN_INPUT_CONFLICT` | WARNING | Yes (`StatusEvaluator`) | ERROR, blocks |
| `ADMIN_MAPPING_UNRESOLVED` | WARNING | Yes | ERROR, blocks |
| `FULL_ADDRESS_MISMATCH` | INFO | Yes | ERROR, blocks |
| `DUPLICATE_COMPONENT` | WARNING | Yes | blocks if unsafe |
| `DETAIL_ADDRESS_EMPTY` | WARNING | Yes | blocks |
| `COMPONENT_TYPE_UNRESOLVED` | WARNING | Indirect (validator PARTIAL) | ERROR, blocks |
| `COMPONENT_BOUNDARY_AMBIGUOUS` | WARNING | No | blocks |
| `HOUSE_NUMBER_AMBIGUOUS` | WARNING | No (unless only HN) | blocks |
| `SLASH_STRUCTURE_UNRESOLVED` | WARNING | No | conditional |
| `STREET_UNVERIFIED` / `BUILDING_UNVERIFIED` | WARNING | No | **must not block** (verificationStatus only) |
| `PARENTHETICAL_NOTE_REMOVED` / `INSTRUCTION_NOISE_REMOVED` | INFO | No | Replace path: `NON_ADDRESS_CONTENT` |
| **`NON_ADDRESS_CONTENT`** | — | — | **Missing — add** |
| **`UNIT_AMBIGUOUS`** / **`REQUIRED_COMPONENT_MISSING`** | — | — | Missing — add if needed |

`WarningLevel` today: only `INFO` | `WARNING`. Need `ERROR` | `FATAL`.

---

## 5. Component taxonomy mapping

Current `ComponentType` → proposed schema keys:

| Current | v1.2.1 array key |
|---------|------------------|
| UNIT | `unit` |
| ROOM | `room` |
| FLOOR | `floor` |
| BUILDING / TOWER | `building` (tower remains distinguishable via type/label or keep `tower` extra) |
| SUBDIVISION | `subArea` |
| URBAN_AREA | `urbanArea` |
| INDUSTRIAL_ZONE | `industrialZone` |
| HOUSE_NUMBER | `houseNumber` |
| ALLEY | `alley` |
| HAMLET | `hamlet` |
| STREET | `street` |
| RESIDENTIAL_GROUP / RESIDENTIAL_AREA | `neighborhood` (or keep both keys) |
| ward / province (from selected) | `ward` / `province` with `source=WARD_CODE_MASTER` |
| ORGANIZATION, LANDMARK, LANE, BED, … | **Keep as extra keys** — do not force into BUILDING |

§12.4 open point: organization/facility — **do not coerce to BUILDING**; either keep `organization` key or treat as unresolved / non-address for NORMALIZED gate.

---

## 6. sideContents vs NON_ADDRESS_CONTENT

v1.1 diverted paren KEEP → `SideContent` without flattening.  
v1.2.1: such content **blocks NORMALIZED** via `NON_ADDRESS_CONTENT`; may remain in internal ledger but must not appear in `normalizedDetail` / partial components.

Kinds that imply non-address for status: `OPERATIONAL_NOTE`, `ACCESS_INFORMATION`, `LANDMARK_RELATION`, `UNKNOWN_NOTE`; also `ALTERNATE_ADDRESS` / `FORMER_ADDRESS` when contract does not support them as primary (RF-011/012 → UNRESOLVED).

---

## 7. Mapping old → new (migration)

| Old | New |
|-----|-----|
| `status=PARTIALLY_NORMALIZED` | `status=UNRESOLVED` + `partialNormalized` populated when detail components exist |
| `status=UNRESOLVED` with root detail filled | root `normalizedDetail`/`normalizedAddress`/`components` = **null**; move into `partialNormalized` if trusted parts exist |
| `status=NORMALIZED` + blocking warnings | Impossible; evaluator → UNRESOLVED |
| `sideContents` | Prefer warnings; may omit from public response once warnings carry `sourceText` |
| `normalizedDetailAddress` | Rename → `normalizedDetail` |
| `componentList` | Optional debug; primary = structured `components` |
| Eval KPI `PARTIALLY_NORMALIZED` | Count as UNRESOLVED; track `partialNormalized != null` rate |

**Backward compatibility proposal:** No dual-status shim (plan forbids PARTIAL). Ship breaking JSON; bump `normalizationVersion` to `VADS-1.2.1`. Update `eval_data1.mjs` + tests in same milestone.

---

## 8. Gate decision (Phase 0)

§13 decisions are **locked**. Consumers outside this repo: none found.  
→ Proceed to Phase 1 docs then Phase 2+ implementation.

**Risks:** Large test churn (`PARTIALLY_NORMALIZED` assertions); eval script field renames; NORMALIZED rate will drop when non-address content blocks.
