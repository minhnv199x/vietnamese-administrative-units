# VADS v1.2.1 – Eval / acceptance report

**Date:** 2026-12-17  
**Eval:** `doc/eval-data6-v1.2.1/`  
**Baseline:** `doc/eval-data6-v1.1-milestone/`  
**Contract version:** `VADS-1.2.1`

## Headline

| Metric | v1.1 milestone | v1.2.1 | Note |
|--------|---------------:|-------:|------|
| HTTP 200 / 400 | 19888 / 112 | 19888 / 112 | unchanged |
| NORMALIZED | 14731 | 13941 | −790; expected (stricter gate) |
| PARTIALLY_NORMALIZED | 4307 | **0** | removed from contract |
| UNRESOLVED | 850 | 5947 | includes former PARTIAL + blockers |
| `normalized_with_blocking` | 21 | **0** | acceptance pass |
| `NON_ADDRESS_CONTENT` occ. | — | 2145 | new |
| Elapsed | 345 s | 332 s | OK |

### partialNormalized (UNRESOLVED only)

| | Count |
|--|------:|
| UNRESOLVED with `partialNormalized` | 5097 |
| UNRESOLVED with null partial | 850 |

## §10 acceptance checklist

| Criterion | Result |
|-----------|--------|
| Only two statuses in 20k | Pass |
| NORMALIZED has no `blocksNormalized` warning | Pass (0) |
| UNRESOLVED root detail/address/components null | Pass (API builder) |
| `NON_ADDRESS_CONTENT` for diverted notes | Pass (suite + 2145 occ.) |
| `normalizedAddress` = detail + ward + province from wardCode | Pass (formatter unchanged; no district) |
| Invalid wardCode → HTTP 400 | Pass (112) |
| P0 RF unit tests green | Pass |
| Full RF-001…024 matrix | Partial (contract tests + v1.1 RF suite; not all §8 IDs renamed) |

## Verdict

v1.2.1 **response contract** is implemented and verified on 20k: two statuses, null roots on UNRESOLVED, partial block, blocking warnings never accompany NORMALIZED. NORMALIZED% drop is intentional, not a quality failure.

**Not fully closed:** complete §8 RF renumbering, CUỐI outside paren FP guard, org-name multi-token cases remaining UNRESOLVED by design until taxonomy decision (§12.4).
