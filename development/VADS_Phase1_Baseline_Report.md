# VADS Phase 1 – Baseline & regression suite

**Date:** 2026-12-16  
**Branch:** `feature/vads-rule-engine-refactor-phase1`  
**Rules:** 1.0.13  

## Deliverables

| Item | Location |
|------|----------|
| Architecture assessment (Phase 0) | `development/VADS_Current_Architecture_Assessment.md` |
| P0 regression cases | `src/test/resources/vads/vads-p0-regression-cases.json` |
| P0 regression test | `src/test/java/.../VadsP0RegressionTest.java` |
| Minimal rule trace | `RuleTraceEvent`, `RuleIds`, `NormalizationResult.ruleTrace` |
| Frozen 20k eval baseline | `doc/eval-data6-v1.0.13/results.csv` (do not overwrite) |

## Modes

- **lock** — confirmed-good behaviour from plan §2.3 / existing unit tests; failure = regression.
- **baseline** — current (possibly wrong) output frozen; failure = unintentional drift. `target` fields document desired future behaviour for Phase 2–3; they are **not** asserted yet.

## Snapshot (ward = Phường Láng)

| ID | Mode | Current `normalizedDetail` | Issue |
|----|------|------------------------------|-------|
| P0A-KEEP-01 | lock | `Căn hộ 1301, Tòa 101, Usilk Văn Khê` | Keep |
| P0A-KEEP-02 | lock | `Căn hộ 2412, Tòa T5, Khu đô thị Vinhomes Times City` | Keep |
| P0A-KEEP-03 | lock | `… Nhà CT1 A …` | Keep compound code |
| P0A-KEEP-04 | lock | has `Tầng 7` / `Căn hộ 708` | Keep |
| P0A-FIX-01 | baseline | `Tòa N07, Tòa B2, …` | Split compound tower |
| P0A-FIX-02 | baseline | `Tòa N01, Tòa T2, …` | Split compound tower |
| P0A-FIX-03 | baseline | `Tòa CT3, Tòa X2, …` | Split compound tower |
| P0B-FIX-* | baseline | paren content removed | `PARENTHETICAL_NOTE_REMOVED` |
| P0C-LOCK-* | lock | slash kept + warning | Keep |
| P0E-FIX-* | baseline | `… Xã, GIÂY` | Admin name boundary |

## Rule trace (Phase 1 scope)

`NormalizationResult.ruleTrace` synthesizes events from sanitize strips, component sources, unresolved spans, and selected validate warnings. **Not** exposed on HTTP API (no contract change).

Stable IDs: `SAN.PAREN_STRIP`, `SAN.NOISE_STRIP`, `SAN.ADMIN_STRIP`, `REC.*`, `VAL.SLASH_UNRESOLVED`, `VAL.DUPLICATE_COMPONENT`, `VAL.STATUS`.

## Gate for later phases

1. All `lock` cases must stay green.
2. Any `baseline` drift must be classified as correction / regression / changed-unverified before merge.
3. Promote `target` → `lock` only after human confirmation of expected output.

## Next (Phase 2)

Preservation: stop default paren strip; unresolved/access spans; removed-content ledger; preservation validator on confirmed fixtures.
