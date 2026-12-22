# Duplicate Component Resolver Refactor

## Root cause

`VadsAddressValidator` flagged `DUPLICATE_COMPONENT` whenever
`count(type) > 1 && !type.allowsMultiple()`. Only `LANE`, `ALLEY`, and
`ORGANIZATION` allowed multiples.

`Tòa` / `Nhà` / `Chung cư` / `Sảnh` all map to `BUILDING`, so hierarchical
addresses (`Tòa B` + `Chung cư Sông Nhuệ`) were false positives and blocked
`NORMALIZED` via `blocksNormalized=true`.

## Design

Replace count-based detection with `DuplicateComponentResolver`:

1. **Exact merge (Group A/B):** same type + same compare key (folded value,
   whitespace-collapsed, punctuation kept) → keep one canonical candidate
   (KEYWORD > ABBREVIATION > PATTERN > ADMIN > CONTEXT; longer span; earlier index).
2. **Semantic coexistence:** remaining same-type components with **distinct**
   semantic roles (tower / apartment_complex / building_access; thôn vs xóm;
   tổ vs khu phố) do **not** warn.
3. **Ambiguous conflict (Group C):** same semantic role + different values →
   keep components and emit blocking `DUPLICATE_COMPONENT`.

No API schema change. Raw fields untouched.

## Eval before/after (`data-6.csv`, 20 000 rows)

Baseline: `doc/eval-data6-v1.2.1` → after: `doc/eval-data6-dup-resolver`

| Metric | Before | After |
|---|---:|---:|
| `DUPLICATE_COMPONENT` rows | 1 827 | 704 |
| Cleared duplicate rows | — | 1 123 |
| New duplicate rows | — | 0 |
| `NORMALIZED` | 13 959 | 14 842 |
| `UNRESOLVED` → `NORMALIZED` | — | 928 |
| `NORMALIZED` → `UNRESOLVED` | — | 45 (all `LANDMARK_ONLY`; baseline had wrong status) |
| `LANDMARK_ONLY` | 54 | 54 (0 flipped to NORMALIZED) |
| Blocking on NORMALIZED | 0 | 0 |

Artifacts: `status-changes.csv`, `unresolved-to-normalized.jsonl`, `before-after-summary.json`.

Remaining duplicates are mostly same-role conflicts: `STREET:2`, same-label `BUILDING:2` (two towers), `HOUSE_NUMBER:2`, `URBAN_AREA:2`.
