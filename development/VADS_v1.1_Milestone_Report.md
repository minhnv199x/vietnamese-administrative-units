# VADS Refactor v1.1 – Milestone report

**Date:** 2026-12-17  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Plan:** `VADS_Java_Rule_Engine_Refactor_v1.1.md`

## Deliverables

| Phase | Artifact | Status |
|-------|----------|--------|
| 0 | `development/refactor-audit.md` | Done |
| 1 | `development/change-impact-review.csv` + `.md` (agent proposals) | Done — needs human review of P0 labels |
| 2 | `VadsRfP0RegressionTest` (RF-001…009, 012) | Done — green |
| 3 | Parenthetical → `SideContent`; HOUSE_NUMBER digit-only; org after floor; UNIT `số S2403` | Done |
| 4 | `StatusEvaluator` blocks `DUPLICATE_COMPONENT`; API `sideContents` additive | Done |
| 5 | Full 20k eval + §7.5 reports | Done — `doc/eval-data6-v1.1-milestone/` + `VADS_v1.1_Eval_Acceptance_Report.md` |

## Code changes (smallest semantics)

1. **Paren:** KEEP content diverted to `SideContent` + kind (`ParentheticalClassifier`); removed from primary stream — no flatten into `normalizedDetail`.
2. **HOUSE_NUMBER:** keyword `số` only attaches `isHouseNumberLike` values (blocks `TT021`).
3. **UNIT:** `Căn hộ số S2403` skips SN and takes code token.
4. **ORG:** after building-internal context, `CTY`/`Công ty`/`Trung tâm`… → `ORGANIZATION` not BUILDING.
5. **API:** additive `sideContents[]` (`kind`, `text`, `start`, `end`); empty omitted.
6. **Status:** `DUPLICATE_COMPONENT` blocks clean `NORMALIZED`.

## Tests

```bash
mvn -q "-Dtest=VadsRfP0RegressionTest,VadsP0RegressionTest,VadsAddressNormalizerTest,VadsFixtureCasesTest,PreservationValidatorTest,PolicyQ1toQ10Test" test
```

All green.

## Phase 5 snapshot (vs `eval-data6-refactor-phase1`)

| Metric | phase1 | v1.1 |
|--------|------:|-----:|
| NORMALIZED | 15943 | 14731 |
| PARTIAL | 3146 | 4307 |
| `DUPLICATE` on NORMALIZED | 1636 | **0** |
| Elapsed | 276 s | 345 s |
| Heuristic P0 regressions | — | **0** |

See `development/VADS_v1.1_Eval_Acceptance_Report.md`.

## Remaining (not full §7 acceptance)

- Full Candidate Registry / Resolver rewrite
- Typed ACCESS (`CUỐI`), slash `34/`
- Org multi-token boundary (RF-002/003 still fragmented)
- 21× NORMALIZED + `COMPONENT_TYPE_UNRESOLVED`
- Latency +25% — profile
- Human labeling of `change-impact-review.csv` / sample of `diff.csv`
