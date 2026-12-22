# VADS Refactor v1.1 – Phase 5 eval / acceptance report

**Date:** 2026-12-17  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Commit (working tree):** `13e75d8` (+ uncommitted v1.1 changes)  
**Plan:** `VADS_Java_Rule_Engine_Refactor_v1.1.md` §7  
**Eval output:** `doc/eval-data6-v1.1-milestone/`

## Artifacts (§7.5)

| File | Path |
|------|------|
| `summary.json` | `doc/eval-data6-v1.1-milestone/summary.json` |
| `diff.csv` | `doc/eval-data6-v1.1-milestone/diff.csv` (2,518 changed rows) |
| `regression.csv` | `doc/eval-data6-v1.1-milestone/regression.csv` |
| `warning-summary.json` | `doc/eval-data6-v1.1-milestone/warning-summary.json` |
| `component-type-summary.json` | `doc/eval-data6-v1.1-milestone/component-type-summary.json` |
| `preservation-failures.csv` | `doc/eval-data6-v1.1-milestone/preservation-failures.csv` |
| `acceptance-summary.json` | `doc/eval-data6-v1.1-milestone/acceptance-summary.json` |
| Generator | `development/gen-v11-eval-reports.mjs` |

**Baselines compared:** `eval-data6-refactor-phase1` (post v1.0 refactor) ← → `eval-data6-v1.1-milestone`.

## Headline metrics

| Metric | phase1 | v1.1 | Δ |
|--------|------:|-----:|--:|
| HTTP 200 / 400 | 19888 / 112 | 19888 / 112 | 0 |
| NORMALIZED | 15943 (79.7%) | 14731 (73.7%) | −1212 |
| PARTIALLY_NORMALIZED | 3146 (15.7%) | 4307 (21.5%) | +1161 |
| UNRESOLVED | 799 (4.0%) | 850 (4.3%) | +51 |
| Elapsed | 276.28 s | 344.61 s | +68.3 s (~+25%) |
| `detail` changed rows | — | 1016 | — |
| Status NORMALIZED→PARTIAL | — | 1550 | mostly DUPLICATE gate |
| Status →NORMALIZED | — | 343 | — |
| `FULL_ADDRESS_MISMATCH` | 3 occ | 2 occ | −1; **0** still NORMALIZED |
| `PARENTHETICAL_NOTE_REMOVED` | 6 | 6 | unchanged (KEEP → SideContent) |

### Redefined `normalized_clean` (severity-aware)

Eval script bucket `normalized_clean` (14,729) still means “NORMALIZED + has location + no unresolved list” — **not** severity-clean.

Acceptance definition (`acceptance-summary.json`):

- **BLOCKING codes:** `ADMIN_INPUT_CONFLICT`, `ADMIN_MAPPING_UNRESOLVED`, `FULL_ADDRESS_MISMATCH`, `DUPLICATE_COMPONENT`, `COMPONENT_TYPE_UNRESOLVED`
- **`normalized_clean_count`:** 14,710 (NORMALIZED without those codes)
- **`normalized_with_blocking`:** 21 — all are residual `COMPONENT_TYPE_UNRESOLVED` (not in `StatusEvaluator.BLOCKING`; Validator usually downgrades via unresolved list)

| Warning on NORMALIZED | phase1 | v1.1 |
|-----------------------|------:|-----:|
| `DUPLICATE_COMPONENT` | high (≈1636 historically) | **0** |
| `ADMIN_INPUT_CONFLICT` | gated | **0** |
| `FULL_ADDRESS_MISMATCH` | gated | **0** |
| `COMPONENT_TYPE_UNRESOLVED` | ~25 | **21** |
| `SLASH_STRUCTURE_UNRESOLVED` | many | still allowed on NORMALIZED (WARN, not ERROR) |

## Diff classification (agent heuristic)

| Group | Count |
|-------|------:|
| CORRECTION (proposed) | 2476 |
| REGRESSION (proposed) | 3 (all P1) |
| UNVERIFIED | 39 |
| STATUS_ONLY | 0 |
| **Total changed** | **2518** |

### Proposed P1 “regressions” — human note

All three are **false positives** of the shortening heuristic; they match RF P0 fixes:

| Row | Case | Interpretation |
|----:|------|----------------|
| 8021 | RF-002 | `TT021` no longer HOUSE_NUMBER; org still fragmented (`TRUNG TÂM CHĂM`) — remaining P0.1 boundary work |
| 17145 | RF-003 | same pattern for KEYDA / TT02-1 |
| 14881 | RF-009 | `Căn hộ S2403` replaces `Số nhà S2403` + false `Phân khu Căn Hộ` — **correction** |

**P0 automated regression count: 0** (no time-flatten / paren-dup / org-as-BUILDING heuristics fired).

## Smoke (live API after restart)

`PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)` → primary `PK 140, CHÙA LÁNG`; `sideContents: OPERATIONAL_NOTE "17H30 PK ĐÓNG CỬA"` — not flattened into primary.

## Acceptance vs §7 (honest)

| Criterion | Result |
|-----------|--------|
| 100% P0 RF unit tests | Pass (`VadsRfP0RegressionTest` + suite) |
| No P0 regression in 20k (heuristic) | Pass (0 P0 in `regression.csv`) |
| No time/org/gate codes as HOUSE_NUMBER in RF suite | Pass on covered cases |
| Paren not flattened into primary | Pass (SideContent divert) |
| No unexplained `FULL_ADDRESS_MISMATCH` on NORMALIZED | Pass (2 rows, not NORMALIZED) |
| ERROR/FATAL not on NORMALIZED | Mostly pass; 21× `COMPONENT_TYPE_UNRESOLVED` still NORMALIZED |
| Performance ≤ ~276s baseline | **Fail / watch** — 344s (+25%); needs profiling before claiming non-regression |
| Full Candidate Registry / Resolver | **Not done** (out of this milestone) |
| CUỐI / slash `34/` typed ACCESS | **Not done** |

## Verdict

v1.1 milestone **meets the intended semantics slice** (paren SideContent, HOUSE_NUMBER digit-leading, UNIT `số CODE`, org-after-floor, DUPLICATE status gate) with **no P0 automated regressions** on 20k vs phase1.

**Not full §7 acceptance:** residual org-name fragmentation (RF-002/003), 21 NORMALIZED+`COMPONENT_TYPE_UNRESOLVED`, slower eval, slash/ACCESS typing still open. Do **not** treat NORMALIZED% drop as failure — most of −1212 is intentional DUPLICATE/status gating.

## Next recommended

1. Decide whether `COMPONENT_TYPE_UNRESOLVED` joins `StatusEvaluator.BLOCKING` or stays Validator-only (document severity).
2. Org multi-token boundary for `TRUNG TÂM CHĂM SÓC…` (RF-002/003) without per-address regex.
3. Profile +25% latency (SideContent / classifier / extra status pass).
4. Human review sample of `diff.csv` CORRECTION vs UNVERIFIED (39).
5. Commit code + eval artifacts when ready.
