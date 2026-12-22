# VADS Component Consistency + Slash Structure Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix silent misclassification of address components (unit/floor/flat/tower/stop-words) and expose optional `structureStatus=UNRESOLVED` for numbered components whose value contains `/`, without parsing slash hierarchy.

**Architecture:** Keep the existing segment → recognize → reclassify → validate → format pipeline. Add suffix anchors for typed units, stop-word filtering in free spans, broaden tower/unit reclassification, then attach additive `structureStatus` on slash-bearing house/alley/lane components while keeping `SLASH_STRUCTURE_UNRESOLVED` warnings.

**Tech Stack:** Java 21, Spring Boot 3.4, JUnit 5 / AssertJ, Jackson records, VADS JSON rules (`vads-1.0-rules.json`), Maven, eval script `doc/eval_data1.mjs`.

**Spec:** [`docs/superpowers/specs/2026-12-16-vads-component-consistency-and-slash-design.md`](../specs/2026-12-16-vads-component-consistency-and-slash-design.md)

## Global Constraints

- Rules version bump to `1.0.13` when shipping recognition/rules changes.
- API changes are additive only; omit null `structureStatus` in JSON.
- Do not parse slash hierarchy into multiple components.
- Do not implement group-3 taxonomy (ORGANIZATION/FACILITY/DEPARTMENT).
- Prefer preserving original address text over incorrect typed guesses (VADS D6).
- `FLAT` / `apartment` normalize to UNIT label `Căn hộ`.
- Stop-words include VI + EN folds: `tai`, `gan`, `doi dien`, `ke`, `cach`, `at`, `near`, `opposite`.
- Commits only when the user explicitly asks (skip commit steps unless requested).

---

## File map

| File | Responsibility |
|------|----------------|
| `src/main/resources/vads/vads-1.0-rules.json` | `rulesVersion`, suffix keywords, `stopWords` |
| `src/main/java/.../rules/VadsRules.java` + `VadsRuleLoader.java` | Load/expose `stopWords` |
| `src/main/java/.../parse/VadsAddressSegmenter.java` | Suffix anchors (`7 FLOOR`) |
| `src/main/java/.../parse/VadsComponentRecognizer.java` | Stop-words, tower merge, unit-before-tòa, consistency |
| `src/main/java/.../StructureStatus.java` | Enum `UNRESOLVED` |
| `src/main/java/.../RecognizedComponent.java` | Nullable `structureStatus` |
| `src/main/java/.../VadsAddressValidator.java` | Set slash `structureStatus` + keep warning |
| `src/main/java/.../api/dto/.../AddressNormalizeResponse.java` | `ComponentItem.structureStatus` |
| `src/main/java/.../service/AddressNormalizationService.java` | Map field to DTO |
| `src/test/java/.../VadsAddressNormalizerTest.java` | C1–C4 + slash acceptance |
| `src/test/java/.../rules/VadsRuleLoaderTest.java` | stopWords / suffix load |

---

### Task 1: Stop-words + suffix FLOOR/FLAT (C3, C4)

**Files:**
- Modify: `src/main/resources/vads/vads-1.0-rules.json`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/rules/VadsRules.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/rules/VadsRuleLoader.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsAddressSegmenter.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/parse/AnchorMatch.java` (if needed for suffix flag)
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java`
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/rules/VadsRuleLoaderTest.java`

**Interfaces:**
- Consumes: existing `KeywordRule.suffixAllowed()`, `ValueKind.CODE`
- Produces: `VadsRules.stopWord(String foldKey): boolean`; segmenter recognizes value-then-keyword when `suffixAllowed`; recognizer skips stop-word-only BUILDING values

- [ ] **Step 1: Write failing tests for C3 and C4**

In `VadsAddressNormalizerTest.java` (use existing `normalize` helper + `LANG` or suitable ward):

```java
@Test
void floorAndFlatSuffixAreNotHouseNumbers() {
    NormalizationResult r = normalize(
            "TÒA NHÀ D, 02 P. ĐẶNG THAI MAI, BUILDING A DL'E ROI SOLEIL, 7 FLOOR, 708 FLAT",
            LANG);
    assertThat(r.normalizedDetailAddress()).doesNotContain("Số nhà 7").doesNotContain("Số nhà 708");
    assertThat(types(r)).contains(ComponentType.FLOOR, ComponentType.UNIT);
    assertThat(r.components().stream().filter(c -> c.type() == ComponentType.FLOOR).map(RecognizedComponent::value))
            .contains("7");
    assertThat(r.components().stream().filter(c -> c.type() == ComponentType.UNIT).map(RecognizedComponent::value))
            .contains("708");
}

@Test
void prepositionTaiIsNotATowerName() {
    NormalizationResult r = normalize("P2412 TẠI TÒA T5 KHU ĐÔ THỊ VINHOMES TIMES CITY", LANG);
    assertThat(r.normalizedDetailAddress()).doesNotContain("Tòa Tại");
    assertThat(r.normalizedDetailAddress()).contains("Căn hộ 2412").contains("Tòa T5");
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run:

```bash
mvn -q test "-Dtest=VadsAddressNormalizerTest#floorAndFlatSuffixAreNotHouseNumbers,VadsAddressNormalizerTest#prepositionTaiIsNotATowerName" "-Dsurefire.failIfNoSpecifiedTests=false"
```

Expected: FAIL (still `Số nhà 7` / `Tòa Tại`).

- [ ] **Step 3: Bump rules + add stopWords and suffix keywords**

In `vads-1.0-rules.json`:

1. Set `"rulesVersion": "1.0.13"`.
2. Add top-level array (after `includeCountryInAddress` or before `components`):

```json
"stopWords": ["tại", "gần", "đối diện", "kề", "cách", "at", "near", "opposite"],
```

3. Update FLOOR keywords:

```json
{ "text": "tầng", "suffixAllowed": true },
{ "text": "lầu", "label": "Lầu", "suffixAllowed": true },
{ "text": "floor", "label": "Tầng", "suffixAllowed": true }
```

4. Update UNIT keywords — add flat; allow suffix on apartment/flat/căn hộ:

```json
{ "text": "căn hộ", "suffixAllowed": true },
{ "text": "apartment", "label": "Căn hộ", "suffixAllowed": true },
{ "text": "flat", "label": "Căn hộ", "suffixAllowed": true }
```

- [ ] **Step 4: Load stopWords in VadsRuleLoader / VadsRules**

Add field `Set<String> stopWords` (fold keys via `VadsText.foldKey`) to `VadsRules`, constructor, and:

```java
public boolean isStopWord(String foldKey) {
    return stopWords.contains(foldKey);
}
```

In `VadsRuleLoader`, read `List<String> stopWords` from raw JSON (default empty), fold each entry, reject blanks. Update any constructor call sites / tests that build `VadsRules` manually.

Add assertion in `VadsRuleLoaderTest` that `rules.isStopWord("tai")` is true after load.

- [ ] **Step 5: Suffix anchors in VadsAddressSegmenter**

Extend `anchorAt` (or add `suffixAnchorAt` checked before treating a digit token as free span):

When token `i` is value-like (`VadsPatterns.isHouseNumberLike` or code-like digit) **and** not removed, try each `KeywordRule` with `suffixAllowed==true` matched at `i+1`. If match:

- Build `AnchorMatch` with keyword start at `i+1`, value at `i` (single token), mark as suffix so `valueEnd` returns `i+1` (keyword exclusive end is keyword end; segment value is the preceding token).

Concrete shape (adapt to existing `AnchorMatch` fields — add `boolean valueBeforeKeyword` if missing):

```java
// segment: start=i (value), anchor points at keyword, valueStart=i, valueEnd=i+1, end=keywordEnd
```

Ensure prefix anchors still win when keyword comes first (`FLOOR 7`).

- [ ] **Step 6: Wire recognizer for suffix segments + stop-words**

In `fromKeyword` / segment handling: if suffix anchor, value token is before keyword; label from keyword; type from keyword (FLOOR/UNIT).

In `fromFreeSpan` / building inference: if a candidate BUILDING/TOWER/STREET value (after format) folds to a stop-word **or** the only token(s) in the span are stop-words, do not emit typed BUILDING — skip those tokens and continue (or leave unresolved only if leftover non-stop text remains).

Also strip lone stop-word tokens between typed neighbors so `TẠI` between unit and `TÒA T5` disappears.

- [ ] **Step 7: Re-run C3/C4 tests**

Run same Maven command as Step 2.

Expected: PASS.

- [ ] **Step 8: Commit (only if user requested)**

```bash
git add src/main/resources/vads/vads-1.0-rules.json \
  src/main/java/vn/pmtn/vnadmin/normalization/rules/VadsRules.java \
  src/main/java/vn/pmtn/vnadmin/normalization/rules/VadsRuleLoader.java \
  src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsAddressSegmenter.java \
  src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java \
  src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java \
  src/test/java/vn/pmtn/vnadmin/normalization/rules/VadsRuleLoaderTest.java
git commit -m "$(cat <<'EOF'
fix(vads): treat FLOOR/FLAT suffixes and strip address prepositions

EOF
)"
```

---

### Task 2: Unit before TÒA / tower keyword (C1)

**Files:**
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java`
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java`

**Interfaces:**
- Consumes: existing `reclassifyHouseNumberBeforeTowerCode`, `APARTMENT_NUMBER`, `asUnit`
- Produces: broader reclassify covering keyword `Tòa 101` (BUILDING with code-like value), not only patterned `CT12`

- [ ] **Step 1: Write failing test C1**

```java
@Test
void apartmentNumberBeforeToaKeywordIsUnit() {
    NormalizationResult r = normalize("1301 TÒA 101 USILK VĂN KHÊ", LANG);
    assertThat(r.normalizedDetailAddress()).startsWith("Căn hộ 1301");
    assertThat(r.normalizedDetailAddress()).contains("Tòa 101");
    assertThat(r.normalizedDetailAddress()).doesNotContain("Số nhà 1301");
    assertThat(types(r)).contains(ComponentType.UNIT, ComponentType.BUILDING);
}
```

- [ ] **Step 2: Run test — expect FAIL**

```bash
mvn -q test "-Dtest=VadsAddressNormalizerTest#apartmentNumberBeforeToaKeywordIsUnit" "-Dsurefire.failIfNoSpecifiedTests=false"
```

Expected: FAIL (`Số nhà 1301`).

- [ ] **Step 3: Extend reclassifyHouseNumberBeforeTowerCode**

Current logic requires next component `BUILDING` with digit in value. Extend so next component qualifies when:

```java
boolean towerLike = next.type() == ComponentType.BUILDING || next.type() == ComponentType.TOWER;
boolean codeValue = VadsPatterns.isCodeLike(next.value()) && VadsText.containsDigit(next.value());
// OR keyword label is Tòa / Tòa nhà even if value is short code like "101"
boolean toaKeyword = "Tòa".equalsIgnoreCase(next.label()) || "Tòa nhà".equalsIgnoreCase(next.label());
if (!towerLike || !(codeValue || toaKeyword)) continue;
```

Keep guard: abort early if any UNIT or street-chain already present **only when** that would make apartment inference wrong — prefer: skip reclassify if a STREET/ALLEY/LANE exists; still allow when only BUILDING/URBAN_AREA follow.

Also ensure remaining name after `Tòa 101` becomes urban/complex name (existing free-span / `isAreaNameAfterTowerCode` path), e.g. `Usilk Văn Khê`.

- [ ] **Step 4: Run test — expect PASS**

Same Maven command as Step 2.

- [ ] **Step 5: Commit (only if user requested)**

```bash
git add src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java \
  src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java
git commit -m "$(cat <<'EOF'
fix(vads): classify apartment number before Tòa as UNIT

EOF
)"
```

---

### Task 3: Keep tower code clusters (C2)

**Files:**
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java`
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java`

**Interfaces:**
- Consumes: BUILDING keyword `nhà` CODE, free-span leftovers
- Produces: single BUILDING value for `CT1 A` / `CT1A` instead of splitting trailing `A`

- [ ] **Step 1: Write failing test C2**

```java
@Test
void towerCodeClusterCt1AIsNotSplit() {
    NormalizationResult r = normalize(
            "NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG", LANG);
    assertThat(r.normalizedDetailAddress()).doesNotContain(", A");
    // Accept "Nhà CT1 A" or "Nhà CT1A" as one building cluster
    assertThat(r.components().stream()
            .filter(c -> c.type() == ComponentType.BUILDING)
            .map(c -> c.value().replace(" ", ""))
            .anyMatch(v -> v.equalsIgnoreCase("CT1A"))).isTrue();
    assertThat(types(r)).contains(ComponentType.ROOM, ComponentType.STAIRCASE);
    assertThat(r.normalizedDetailAddress()).doesNotContain("Tòa Đô Thị");
}
```

- [ ] **Step 2: Run test — expect FAIL**

```bash
mvn -q test "-Dtest=VadsAddressNormalizerTest#towerCodeClusterCt1AIsNotSplit" "-Dsurefire.failIfNoSpecifiedTests=false"
```

- [ ] **Step 3: Merge trailing single-letter into building code**

After keyword BUILDING with code-like value `CT1`, if the next free token is a single Latin letter `A`–`Z` with no separator between (same comma segment), append to building value (`CT1 A` or `CT1A` — prefer preserving input spacing from raw slice).

Implement as post-pass `mergeBuildingCodeLetterTail(components, tokens)`:

- Find BUILDING whose value matches `[A-Z]{1,3}\d+[A-Z]?` without trailing letter already.
- Next component or unresolved single letter immediately after `inputIndex` → merge into BUILDING; remove the stray component.

Also: do not infer a new BUILDING from leftover `ĐÔ THỊ ĐỊNH CÔNG` as `Tòa …` — if context is STAIRCASE/ROOM/BUILDING already satisfied, prefer URBAN_AREA / unresolved name without BUILDING label `Tòa`.

- [ ] **Step 4: Run test — expect PASS**

- [ ] **Step 5: Commit (only if user requested)**

```bash
git add src/main/java/vn/pmtn/vnadmin/normalization/parse/VadsComponentRecognizer.java \
  src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java
git commit -m "$(cat <<'EOF'
fix(vads): keep CT1 A tower clusters as one building component

EOF
)"
```

---

### Task 4: `structureStatus` for slash components (nhóm 2)

**Files:**
- Create: `src/main/java/vn/pmtn/vnadmin/normalization/StructureStatus.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/RecognizedComponent.java`
- Modify: all `new RecognizedComponent(...)` call sites to pass `null` (or add `withStructureStatus`)
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/VadsAddressValidator.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/api/dto/normalization/AddressNormalizeResponse.java`
- Modify: `src/main/java/vn/pmtn/vnadmin/normalization/service/AddressNormalizationService.java`
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizerTest.java`
- Test: `src/test/java/vn/pmtn/vnadmin/normalization/service/AddressNormalizationServiceTest.java` (if present)
- Test: `src/test/java/vn/pmtn/vnadmin/api/AddressNormalizationControllerTest.java` (JSON omit)

**Interfaces:**
- Consumes: validator slash detection (`value.contains("/")`)
- Produces: `RecognizedComponent.structureStatus()`; DTO field `structureStatus` serialized only when non-null

- [ ] **Step 1: Write failing tests**

```java
@Test
void slashAlleyKeepsValueAndMarksStructureUnresolved() {
    NormalizationResult r = normalize("Ngõ 84/24", LANG);
    assertThat(r.components()).hasSize(1);
    RecognizedComponent alley = r.components().get(0);
    assertThat(alley.type()).isEqualTo(ComponentType.ALLEY);
    assertThat(alley.value()).isEqualTo("84/24");
    assertThat(alley.structureStatus()).isEqualTo(StructureStatus.UNRESOLVED);
    assertThat(codes(r)).contains(WarningCode.SLASH_STRUCTURE_UNRESOLVED);
}

@Test
void slashHouseNumberWithStreetKeepsWholeValue() {
    NormalizationResult r = normalize("30/83/4 Đường An Phú Đông 12", LANG);
    assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
            .map(RecognizedComponent::value)).containsExactly("30/83/4");
    assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
            .map(RecognizedComponent::structureStatus)).containsExactly(StructureStatus.UNRESOLVED);
}
```

Add controller/service assertion that JSON for a non-slash component does **not** contain `"structureStatus"` (omit), and slash alley response contains `"structureStatus":"UNRESOLVED"`.

- [ ] **Step 2: Run tests — expect FAIL** (no `structureStatus` on record)

```bash
mvn -q test "-Dtest=VadsAddressNormalizerTest#slashAlleyKeepsValueAndMarksStructureUnresolved,VadsAddressNormalizerTest#slashHouseNumberWithStreetKeepsWholeValue" "-Dsurefire.failIfNoSpecifiedTests=false"
```

- [ ] **Step 3: Add enum + field**

```java
package vn.pmtn.vnadmin.normalization;

public enum StructureStatus {
    UNRESOLVED
}
```

Update `RecognizedComponent` record — add last component:

```java
StructureStatus structureStatus
```

Add helper:

```java
public RecognizedComponent withStructureStatus(StructureStatus status) {
    return new RecognizedComponent(type, label, value, text, raw, rawValue, rawStart, rawEnd, source, inputIndex, status);
}
```

Update every `new RecognizedComponent(...)` to pass `null` initially (IDE/compiler will list them). Prefer updating the private `component(...)` helpers first so most call sites compile via helpers.

- [ ] **Step 4: Validator sets status**

In `VadsAddressValidator`, when emitting slash warning, also replace component in a mutable copy **or** have validator return enriched components. Cleanest: enrich inside validator by mapping:

```java
List<RecognizedComponent> enriched = new ArrayList<>();
for (RecognizedComponent c : components) {
    if ((c.type() == HOUSE_NUMBER || c.type() == ALLEY || c.type() == LANE)
            && c.value() != null && c.value().contains("/")) {
        enriched.add(c.withStructureStatus(StructureStatus.UNRESOLVED));
        warnings.add(VadsWarning.of(WarningCode.SLASH_STRUCTURE_UNRESOLVED, FIELD, c.raw()));
    } else {
        enriched.add(c);
    }
}
```

Adjust `Validation` record / caller (`VadsAddressNormalizer`) so enriched components flow to formatter/response (today validator only returns status+warnings — **extend** `Validation` to `List<RecognizedComponent> components` or set status on components before validate). Preferred minimal change: set `structureStatus` in recognizer end **or** in normalizer after validate by re-walking components. Spec ties status to slash rule already in validator — extend:

```java
public record Validation(NormalizationStatus status, List<VadsWarning> warnings,
                         List<RecognizedComponent> components) {}
```

and update `VadsAddressNormalizer` to use `validation.components()`.

- [ ] **Step 5: DTO + service mapping**

```java
import com.fasterxml.jackson.annotation.JsonInclude;

public record ComponentItem(
        String type, String label, String value, String text, String raw, int start, int end,
        String source,
        @JsonInclude(JsonInclude.Include.NON_NULL) String structureStatus) {}
```

```java
private static ComponentItem item(RecognizedComponent c) {
    return new ComponentItem(
            c.type().name(), c.label(), c.value(), c.text(), c.raw(), c.rawStart(), c.rawEnd(),
            c.source().name(),
            c.structureStatus() == null ? null : c.structureStatus().name());
}
```

Update all `new ComponentItem(...)` test/fixtures.

- [ ] **Step 6: Run Task 4 tests + full suite subset**

```bash
mvn -q test "-Dtest=VadsAddressNormalizerTest,AddressNormalizationServiceTest,AddressNormalizationControllerTest" "-Dsurefire.failIfNoSpecifiedTests=false"
```

Expected: PASS.

- [ ] **Step 7: Commit (only if user requested)**

```bash
git add src/main/java/vn/pmtn/vnadmin/normalization/StructureStatus.java \
  src/main/java/vn/pmtn/vnadmin/normalization/RecognizedComponent.java \
  src/main/java/vn/pmtn/vnadmin/normalization/VadsAddressValidator.java \
  src/main/java/vn/pmtn/vnadmin/normalization/VadsAddressNormalizer.java \
  src/main/java/vn/pmtn/vnadmin/api/dto/normalization/AddressNormalizeResponse.java \
  src/main/java/vn/pmtn/vnadmin/normalization/service/AddressNormalizationService.java \
  src/test/java/vn/pmtn/vnadmin/normalization/
git commit -m "$(cat <<'EOF'
feat(vads): add optional structureStatus for unresolved slash numbers

EOF
)"
```

---

### Task 5: Regression suite + eval gate

**Files:**
- Modify: tests/fixtures only if Task 1–4 caused legitimate expectation drift
- Create: `doc/eval-data6-v1.0.13/` via eval script (generated)

**Interfaces:**
- Consumes: API on `:8080` with rules `1.0.13`
- Produces: eval summary comparable to `doc/eval-data6-v1.0.12`

- [ ] **Step 1: Full unit tests**

```bash
mvn -q test
```

Expected: all tests PASS (fix any fixture drift caused by intentional behavior changes).

- [ ] **Step 2: Restart API and smoke C1–C4 + slash**

```bash
# stop old process on 8080, then:
mvn -q spring-boot:run
```

Smoke with `curl`/`node fetch` for:

- `1301 TÒA 101 USILK VĂN KHÊ`
- `7 FLOOR, 708 FLAT` fragment
- `P2412 TẠI TÒA T5 …`
- `Ngõ 84/24` → body contains `"structureStatus":"UNRESOLVED"`

- [ ] **Step 3: Run eval**

```bash
cd doc
node eval_data1.mjs data-6.csv eval-data6-v1.0.13
```

- [ ] **Step 4: Compare vs 1.0.12**

Check:

- C1–C4 rows match acceptance.
- No new pattern of splitting one slash value into two ALLEY/LANE.
- Prefer correct semantics over raw NORMALIZED count.

- [ ] **Step 5: Commit eval artifacts only if user requested** (usually gitignore — do not force-add large outputs).

---

## Spec coverage self-check

| Spec item | Task |
|-----------|------|
| C3 FLOOR/FLAT suffix | Task 1 |
| C4 stop-word `TẠI` | Task 1 |
| C1 unit before TÒA | Task 2 |
| C2 CT1 A cluster | Task 3 |
| `structureStatus` + keep slash warning | Task 4 |
| No slash hierarchy parse | Task 4–5 (explicit non-goals) |
| rulesVersion 1.0.13 | Task 1 |
| Eval gate | Task 5 |
| Group 3 taxonomy | Out of scope (no task) |

## Placeholder scan

No TBD/TODO left in task steps; open points O1–O3 resolved via Global Constraints.
