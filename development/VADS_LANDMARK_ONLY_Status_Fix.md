# Fix: LANDMARK_ONLY must not yield NORMALIZED

**Date:** 2026-12-17  
**Eval evidence:** 45 rows in `eval-data6-v1.2.1` with `status=NORMALIZED` + `LANDMARK_ONLY`

## Root cause

1. `WarningCode.LANDMARK_ONLY` was `INFO` with `blocksNormalized=false`.
2. `VadsAddressValidator` emitted the warning correctly when all components were `LANDMARK`, but still set candidate status to `NORMALIZED`.
3. `StatusEvaluator` therefore left status as `NORMALIZED`.

Detection of landmark-only was already general (no per-address hardcoding).

## Fix

| File | Change |
|------|--------|
| `WarningCode` | `LANDMARK_ONLY` → `ERROR`, `blocksNormalized=true`, `suggestedAction=REQUEST_ADDRESS_CORRECTION` |
| `VadsAddressValidator` | Candidate status `UNRESOLVED` when all components are `LANDMARK` |

Response Builder already puts trusted components into `partialNormalized` for `UNRESOLVED`.

## Tests

- `VadsAddressNormalizerTest.landmarkOnlyBlocksNormalized`
- `VadsAddressNormalizerTest.landmarkOnlyRelativeAndJunctionAreUnresolved`
- `VadsResponseContractV121Test.landmarkOnlyIsUnresolvedWithPartial`
- Fixture `TC053` expects `UNRESOLVED`
