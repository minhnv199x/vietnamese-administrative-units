# VADS Rule Engine Refactor – Progress Report

**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Date:** 2026-12-16  
**Plan:** `VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md`

## Completed

| Phase | Deliverable | Status |
|-------|-------------|--------|
| 0 | `VADS_Current_Architecture_Assessment.md` | Done (no code) |
| 1 | P0 regression suite + baseline freeze + `ruleTrace` | Done |
| 2 | Parenthetical preserve-first + `RemovedContent` + `PreservationValidator` | Done |
| 3 | Compound tower codes (`N07 B2`, `N01 T2`, `CT3 X2`) | Done (segmenter) |
| 4 | `StatusEvaluator` — no clean `NORMALIZED` with blocking warnings | Done |
| 5 | Admin boundary `Dầu Giây` + UNKNOWN admin keep | Done (surgical) |

## Corrections locked (P0)

| Case | Before | After |
|------|--------|-------|
| P0A tower codes | `Tòa N07, Tòa B2` | `Tòa N07 B2` |
| P0B parentheses | stripped + `PARENTHETICAL_NOTE_REMOVED` | content kept in detail |
| P0C slash | already kept | still locked |
| P0D/status | `NORMALIZED` + `ADMIN_INPUT_CONFLICT` | downgraded to `PARTIALLY_NORMALIZED` |
| P0E Dầu Giây | `Xã, GIÂY` | `Xã Dầu Giây` / `Phường Dầu Giây` |

## Intentionally deferred (full architecture)

Per plan “smallest refactor”, **not** rewritten yet:

- Full candidate registry + independent extractors + conflict resolver graph
- Public API exposure of `ruleTrace` / `removedContent`
- New status `NORMALIZED_WITH_WARNINGS` / `INVALID_INPUT` in response enum
- Full 20k eval re-run + correction/regression classification report (baseline frozen at `doc/eval-data6-v1.0.13`)

## Verification

```bash
mvn -q "-Dtest=VadsP0RegressionTest,PolicyQ1toQ10Test,VadsAddressNormalizerTest,VadsFixtureCasesTest,PreservationValidatorTest" test
```

All green at time of this report.

## Suggested next steps

1. Re-run 20k eval against API; produce correction/regression/changed-unverified vs `eval-data6-v1.0.13`.
2. Human-confirm remaining aspirational classifications (access types, org/facility).
3. Optional: introduce extractor adapters gradually without changing HTTP contract.
4. Commit/PR when ready (not committed in this session unless requested).
