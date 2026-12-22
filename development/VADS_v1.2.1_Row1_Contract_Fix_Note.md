# Fix note — eval row 1 contract confusion (v1.2.1)

**Input:** `HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE` (ward `00136`)

## Findings

| Claim from JSONL | Actual cause |
|------------------|--------------|
| UNRESOLVED but root `normalizedDetail` filled | **Eval mapper bug** — `eval_data1.mjs` fell back to `partialNormalized.*` into root fields. Live API already had root null + `partialNormalized` populated. |
| `hasPartialNormalized: true` without `partialNormalized` | Eval stored only the boolean, not the object. |
| `COMPONENT_TYPE_UNRESOLVED` with empty `unresolved` + typed components | **Stale warning** — free span `HOA PHƯỢNG 7` first emitted unresolved warning, then `promoteSubdivisionBeforeHouseAndBrand` promoted it to `SUBDIVISION` without removing the warning. StatusEvaluator correctly blocked on that leftover ERROR. |

## Fixes

1. `VadsComponentRecognizer.scrubStaleUnresolvedTypeWarnings` — drop `COMPONENT_TYPE_UNRESOLVED` when span is no longer in `unresolved`.
2. `doc/eval_data1.mjs` — never flatten partial into root; persist `partialNormalized` object.
3. Regression tests: `VadsRfP0RegressionTest.subdivisionPromotedBeforeHouseAndBrandIsNormalizedNotStaleUnresolved`, contract test on API shape.

## After fix (live API)

- `status`: `NORMALIZED`
- Root detail/address filled; `partialNormalized`: null
- No `COMPONENT_TYPE_UNRESOLVED`

Did **not** remove `COMPONENT_TYPE_UNRESOLVED` from blocking list — fixed the source of the false positive instead.
