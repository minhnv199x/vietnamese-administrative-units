# VADS Refactor v1.2.1 – Milestone report

**Date:** 2026-12-17  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Plan:** `VADS_Java_Rule_Engine_Refactor_v1.2.1.md`

## Deliverables

| Phase | Artifact / change | Status |
|-------|-------------------|--------|
| 0 | `development/response-contract-audit.md` | Done |
| 1 | `development/known-issues-matrix.md` | Done |
| 2 | 2-status enum + warning catalog + response DTO | Done |
| 3 | `NON_ADDRESS_CONTENT` from side/noise/paren | Done |
| 4 | Inherit v1.1 component fixes (no rewrite) | Done |
| 5 | `StatusEvaluator` → UNRESOLVED; ResponseBuilder null roots | Done |
| 6 | Eval 20k `doc/eval-data6-v1.2.1/` | Done — NORMALIZED 13941, UNRESOLVED 5947, blocking-on-NORMALIZED **0** |
| 7 | `VADS_v1.2.1_Eval_Acceptance_Report.md` | Done |

## Contract changes

- **Status:** only `NORMALIZED` | `UNRESOLVED` (`PARTIALLY_NORMALIZED` removed).
- **UNRESOLVED:** root `normalizedDetail` / `normalizedAddress` / `components` = `null`; trusted slice in `partialNormalized` (or null).
- **NORMALIZED:** root fields filled; `partialNormalized = null`; no `blocksNormalized` warnings.
- **Warnings:** `severity`, `sourceText`, `reason`, `blocksNormalized`, `suggestedAction`.
- **New code:** `NON_ADDRESS_CONTENT` (ERROR, blocks).
- **`normalizationVersion`:** `VADS-1.2.1`.
- **Alias:** JSON still exposes `normalizedDetailAddress` via `@JsonProperty` getter.

## Key classes

- `NormalizationStatus`, `WarningCode`, `WarningLevel`, `VadsWarning`, `StatusEvaluator`
- `AddressNormalizeResponse`, `AddressNormalizationService`
- `VadsAddressNormalizer` (emits non-address warnings from side/noise)
- `VadsAddressValidator` (candidate status never PARTIAL)

## Tests

```bash
mvn -q "-Dtest=VadsRfP0RegressionTest,VadsAddressNormalizerTest,PreservationValidatorTest,PolicyQ1toQ10Test,VadsP0RegressionTest,VadsFixtureCasesTest,AddressNormalizationServiceTest,AddressNormalizationControllerTest,VadsResponseContractV121Test" test
```

## Remaining

- Full RF-001…024 suite rename/coverage vs plan §8 (subset covered).
- CUỐI / relative access outside paren (false-positive guard).
- Org multi-token boundary (RF-009 still often UNRESOLVED).
- Eval KPI interpretation: NORMALIZED rate will drop by design.
