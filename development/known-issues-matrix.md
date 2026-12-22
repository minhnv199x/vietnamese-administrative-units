# Known issues matrix — baseline before v1.2.1

**Baseline eval:** `doc/eval-data6-v1.1-milestone/` (vs phase1)  
**Sources:** `VADS_v1.1_Eval_Acceptance_Report.md`, RF suite, plan §8

| ID / theme | Status after v1.1 | v1.2.1 expected | Notes |
|------------|-------------------|-----------------|-------|
| Paren operational note (RF-001) | SideContent, may still NORMALIZED/PARTIAL | `UNRESOLVED` + `NON_ADDRESS_CONTENT` | Partial may keep PK/street if recognized |
| Alternate paren address (RF-011) | Diverted to side | `UNRESOLVED` | No flatten |
| Access / gate numbers (RF-010) | SideContent | `UNRESOLVED` + NON_ADDRESS | 28/29/30 not HOUSE_NUMBER |
| CUỐI / relative direction | Often unresolved token | `UNRESOLVED` if typed as access | Avoid FP on place names |
| TT021 as HOUSE_NUMBER | Fixed | Keep; org may still fragment → UNRESOLVED if unsupported | RF-009 |
| UNIT S2403 | Fixed | `NORMALIZED` if rest clean | RF-007 |
| Compound towers N07 B2 | Fixed | Keep NORMALIZED when clear | RF-013..015 |
| DUPLICATE on NORMALIZED | Gated → PARTIAL | → `UNRESOLVED` + partial | |
| COMPONENT_TYPE_UNRESOLVED on NORMALIZED | 21 residual | Must not NORMALIZED | |
| SLASH hanging `34/` | Open | UNRESOLVED if unsafe | RF-016 |
| Org as BUILDING | Mostly fixed after floor | Keep; else UNRESOLVED | RF-008 |
| `normalized_clean` KPI | Misleading | Redefine via blocksNormalized | |
| PARTIALLY_NORMALIZED | 4307 rows | Merge into UNRESOLVED | Track partialNormalized rate |
| Latency +25% vs phase1 | Open | Do not trade correctness | Profile later |

## Mandatory RF suite (plan §8)

RF-001…024 — implement/update in `VadsRfContractV121Test` (or rename suite). Remove expectations that sideContents are “success”; assert status + warnings + partial shape.
