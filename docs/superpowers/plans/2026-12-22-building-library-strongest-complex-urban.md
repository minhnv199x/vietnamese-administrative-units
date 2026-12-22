# Building Library Strongest Complex/Urban Match Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** When a ward already has duplicate KĐT or chung cư records for the same alias/`match_key`, a request with no parent still attaches the strongest existing `buildingId` instead of returning none.

**Architecture:** Keep VADS unchanged. In `BuildingLibraryService.match`, pass node rank into parent filtering. For `RANK_URBAN` and `RANK_COMPLEX` with `parentId == null`, if no orphan exists and several parented hits share the key, pick one winner by `VERIFIED` > higher `usage_count` > lower `id`. Towers/blocks/units keep the old rule: several parented hits and no parent → no ID, no create. `JpaBuildingLibraryStore.createCandidate` reuses that same strongest COMPLEX/PROJECT instead of inserting another duplicate.

**Tech Stack:** Java 21, Spring Boot 3.4, JUnit 5, AssertJ, Maven, in-memory `InMemoryBuildingLibraryStore`.

**Spec:** [`development/building-library-strongest-complex-urban-spec.md`](../../../development/building-library-strongest-complex-urban-spec.md)

## Global Constraints

- Apply strongest-pick only to KĐT (`URBAN_AREA` / `PROJECT`, rank 10) and chung cư (`apartment_complex` / `COMPLEX`, rank 20).
- Do not apply strongest-pick to short tower codes (`CT1`, `T2B`, `A`), `BLOCK`, or `UNIT_BLOCK`.
- Request with a resolved parent still filters `parent_building_id = P` or `null` (Phase 2).
- Request with no parent still prefers orphan rows when any orphan exists.
- Winner order: `building_status=VERIFIED` beats `PENDING`; then higher `usage_count`; then lower `id`.
- Never create a new KĐT/chung cư when at least one same-key candidate already exists in the ward.
- Do not merge DB rows, do not change `match_key`, do not strip `Hà Đông` from urban names.
- Do not change VADS status, normalized address text, or warning codes.
- `INACTIVE` / `MERGED` stay excluded by the store lookups.
- Commits only when the user explicitly asks; skip commit steps unless requested.

## File map

| File | Responsibility |
|------|----------------|
| `src/main/java/vn/pmtn/vnadmin/building/BuildingLibraryService.java` | Rank-aware parent filter, `chooseStrongest`, match wiring |
| `src/main/java/vn/pmtn/vnadmin/building/JpaBuildingLibraryStore.java` | Reuse strongest COMPLEX/PROJECT on create race |
| `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryServiceTest.java` | Unit tests for filter + strongest comparator |
| `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryStrongestComplexUrbanTest.java` | Acceptance S1–S10 |
| `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryPhase1AcceptanceTest.java` | Keep F1/F2 tower expectations |
| `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryPhase2ParentTest.java` | Keep P5 two CT1 under different KĐT |

---

### Task 1: Rank-aware parent filter and strongest comparator

**Files:**
- Modify: `src/main/java/vn/pmtn/vnadmin/building/BuildingLibraryService.java`
- Modify: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryServiceTest.java`
- Test: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryServiceTest.java`

**Interfaces:**
- Consumes: existing `Building` getters `getId()`, `getParentBuildingId()`, `getBuildingStatus()`, `getUsageCount()`
- Produces:
  - `static List<Building> filterByParent(List<Building> hits, Integer parentId)` — unchanged 2-arg behavior for towers / `createCandidate` fallback
  - `static List<Building> filterByParent(List<Building> hits, Integer parentId, int rank)`
  - `static Building chooseStrongest(List<Building> hits)`
  - `static boolean picksStrongestWithoutParent(int rank)` → `rank == RANK_URBAN \|\| rank == RANK_COMPLEX`

- [ ] **Step 1: Write the failing unit tests**

Add to `BuildingLibraryServiceTest.java`:

```java
@Test
void strongestPrefersVerifiedThenUsageThenOldestId() {
    Building pendingHigh = building(1, "PENDING", 50, 2014);
    Building verifiedLow = building(2, "VERIFIED", 1, 4309);
    Building pendingHigherId = building(3, "PENDING", 50, 2014);

    assertThat(BuildingLibraryService.chooseStrongest(List.of(pendingHigh, verifiedLow)))
            .isSameAs(verifiedLow);
    assertThat(BuildingLibraryService.chooseStrongest(List.of(pendingHigh, pendingHigherId)))
            .isSameAs(pendingHigh);
}

@Test
void complexWithoutParentKeepsParentedDuplicates() {
    Building a = building(2116, "PENDING", 55, 2014);
    Building b = building(36486, "PENDING", 3, 4309);

    assertThat(BuildingLibraryService.filterByParent(List.of(a, b), null,
            BuildingLibraryService.RANK_COMPLEX))
            .containsExactly(a, b);
    assertThat(BuildingLibraryService.filterByParent(List.of(a, b), null,
            BuildingLibraryService.RANK_TOWER))
            .isEmpty();
}

@Test
void noParentStillPrefersOrphansForComplex() {
    Building orphan = building(10, "PENDING", 1, null);
    Building child = building(11, "PENDING", 99, 2014);

    assertThat(BuildingLibraryService.filterByParent(List.of(orphan, child), null,
            BuildingLibraryService.RANK_COMPLEX))
            .containsExactly(orphan);
}

private static Building building(int id, String status, long usage, Integer parentId) {
    Building b = new Building();
    b.setId(id);
    b.setBuildingStatus(status);
    b.setUsageCount(usage);
    b.setParentBuildingId(parentId);
    return b;
}
```

Add imports:

```java
import java.util.List;
import vn.pmtn.vnadmin.building.entity.Building;
```

- [ ] **Step 2: Run unit tests to verify they fail**

Run from `d:\SourceCode\WORKSPACE\PROJECT\PMTN\vietnamese_administrative_units`:

```bash
mvn -q -Dtest=BuildingLibraryServiceTest test
```

Expected: FAIL, `chooseStrongest` / 3-arg `filterByParent` not found.

- [ ] **Step 3: Implement the helpers**

In `BuildingLibraryService.java` replace the 2-arg filter with a delegate, and add the new methods. Keep the 2-arg method's current tower-safe behavior so `JpaBuildingLibraryStore.createCandidate` does not change until Task 3.

```java
static boolean picksStrongestWithoutParent(int rank) {
    return rank == RANK_URBAN || rank == RANK_COMPLEX;
}

static List<Building> filterByParent(List<Building> hits, Integer parentId) {
    return filterByParent(hits, parentId, RANK_TOWER);
}

static List<Building> filterByParent(List<Building> hits, Integer parentId, int rank) {
    if (hits == null || hits.isEmpty()) return List.of();
    if (parentId != null) {
        return hits.stream()
                .filter(b -> b.getParentBuildingId() == null || parentId.equals(b.getParentBuildingId()))
                .toList();
    }
    List<Building> orphans = hits.stream()
            .filter(b -> b.getParentBuildingId() == null)
            .toList();
    if (!orphans.isEmpty()) return orphans;
    if (hits.size() == 1) return hits;
    if (picksStrongestWithoutParent(rank)) return hits;
    return List.of();
}

static Building chooseStrongest(List<Building> hits) {
    if (hits == null || hits.isEmpty()) return null;
    return hits.stream()
            .min(Comparator
                    .comparing((Building b) -> "VERIFIED".equals(b.getBuildingStatus()) ? 0 : 1)
                    .thenComparing(Building::getUsageCount, Comparator.reverseOrder())
                    .thenComparing(Building::getId, Comparator.nullsLast(Integer::compareTo)))
            .orElse(null);
}
```

Do **not** change `match()` in this task.

- [ ] **Step 4: Run unit tests to verify they pass**

```bash
mvn -q -Dtest=BuildingLibraryServiceTest test
```

Expected: PASS.

- [ ] **Step 5: Commit**

Skip unless the user asks to commit.

---

### Task 2: Acceptance tests S1–S10

**Files:**
- Create: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryStrongestComplexUrbanTest.java`
- Test: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryStrongestComplexUrbanTest.java`

**Interfaces:**
- Consumes: `BuildingLibraryService.resolveAfterNormalize`, `selectPrimary`, `buildingMatchKey`, `aliasNormalized`; `InMemoryBuildingLibraryStore.seedPending` / `seedVerified`; `FakeAdministrativeNameIndex.AN_KHANH`
- Produces: failing acceptance suite that Task 3 must make pass

- [ ] **Step 1: Write the failing acceptance test class**

Create `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryStrongestComplexUrbanTest.java`:

```java
package vn.pmtn.vnadmin.building;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.NormalizationResult;
import vn.pmtn.vnadmin.normalization.NormalizationStatus;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class BuildingLibraryStrongestComplexUrbanTest {

    private static final SelectedAdministrativeUnit AN_KHANH = FakeAdministrativeNameIndex.AN_KHANH;

    private InMemoryBuildingLibraryStore store;
    private BuildingLibraryService library;
    private VadsAddressNormalizer normalizer;

    @BeforeEach
    void setUp() {
        store = new InMemoryBuildingLibraryStore();
        library = new BuildingLibraryService(store);
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    @Test
    @DisplayName("S1 hai Chung cư TSQ khác cha → gắn usage cao hơn, không tạo thêm")
    void s1_duplicateComplexPicksHigherUsage() {
        Building weak = seedComplex("TSQ", "Chung cư TSQ", 3, 100);
        Building strong = seedComplex("TSQ", "Chung cư TSQ", 55, 101);

        BuildingAttachment att = attachComplex(normalize("Chung cư TSQ"));

        assertThat(att.buildingId()).isEqualTo(strong.getId());
        assertThat(countKey("tsq")).isEqualTo(2);
        assertThat(weak.getId()).isNotEqualTo(strong.getId());
    }

    @Test
    @DisplayName("S2 T2B + TSQ → TSQ mạnh nhất, T2B là con của TSQ đó")
    void s2_towerUsesStrongestComplexParent() {
        Building weak = seedComplex("TSQ", "Chung cư TSQ", 3, 100);
        Building strong = seedComplex("TSQ", "Chung cư TSQ", 55, 101);
        seedTower("T2B", "Tòa T2B", 1, weak.getId());
        Building t2bStrong = seedTower("T2B", "Tòa T2B", 8, strong.getId());

        NormalizationResult r = normalize("Tòa T2B, Chung cư TSQ");
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        BuildingAttachment primary = library.selectPrimary(r, map);

        BuildingAttachment complex = attachmentOf(r, map, "TSQ");
        BuildingAttachment tower = attachmentOf(r, map, "T2B");
        assertThat(complex.buildingId()).isEqualTo(strong.getId());
        assertThat(tower.buildingId()).isEqualTo(t2bStrong.getId());
        assertThat(tower.parentBuildingId()).isEqualTo(strong.getId());
        assertThat(primary.buildingId()).isEqualTo(t2bStrong.getId());
    }

    @Test
    @DisplayName("S3 hai KĐT cùng match_key → gắn bản mạnh nhất")
    void s3_duplicateUrbanPicksStrongest() {
        seedUrban("Mỗ Lao", "Khu đô thị Mỗ Lao", 2, null);
        Building strong = seedUrban("Mỗ Lao", "Khu đô thị Mỗ Lao", 20, null);

        NormalizationResult r = normalize("Khu đô thị Mỗ Lao");
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        RecognizedComponent urban = r.components().stream()
                .filter(c -> c.type() == ComponentType.URBAN_AREA)
                .findFirst()
                .orElseThrow();

        assertThat(map.get(urban).buildingId()).isEqualTo(strong.getId());
        assertThat(countKey(BuildingLibraryService.buildingMatchKey("Mỗ Lao"))).isEqualTo(2);
    }

    @Test
    @DisplayName("S4 hai Tòa CT1 khác cha, gọi Tòa CT1 → không gắn, không tạo")
    void s4_shortTowerWithoutParentStaysUnresolved() {
        seedTower("CT1", "Tòa CT1", 9, 100);
        seedTower("CT1", "Tòa CT1", 4, 101);

        NormalizationResult r = normalize("Tòa CT1");
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);

        assertThat(map).isEmpty();
        assertThat(countKey("ct1")).isEqualTo(2);
    }

    @Test
    @DisplayName("S5 hai CT1 khác cha, gọi CT1 + KĐT Green → gắn CT1 của Green")
    void s5_shortTowerWithParentUsesThatParent() {
        Building green = seedUrban("Green", "Khu đô thị Green", 5, null);
        Building blue = seedUrban("Blue", "Khu đô thị Blue", 5, null);
        Building ct1Green = seedTower("CT1", "Tòa CT1", 1, green.getId());
        seedTower("CT1", "Tòa CT1", 9, blue.getId());

        BuildingAttachment att = attachBuilding(normalize("Tòa CT1, Khu đô thị Green"));

        assertThat(att.buildingId()).isEqualTo(ct1Green.getId());
        assertThat(att.parentBuildingId()).isEqualTo(green.getId());
    }

    @Test
    @DisplayName("S6 VERIFIED usage thấp thắng PENDING usage cao")
    void s6_verifiedBeatsHigherUsagePending() {
        Building pending = seedComplex("TSQ", "Chung cư TSQ", 80, 100);
        Building verified = seedVerifiedComplex("TSQ", "Chung cư TSQ", 1, 101);

        BuildingAttachment att = attachComplex(normalize("Chung cư TSQ"));

        assertThat(att.buildingId()).isEqualTo(verified.getId());
        assertThat(pending.getBuildingStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("S7 cùng usage cùng PENDING → id nhỏ hơn")
    void s7_tieBreaksToOldestId() {
        Building older = seedComplex("TSQ", "Chung cư TSQ", 7, 100);
        seedComplex("TSQ", "Chung cư TSQ", 7, 101);

        BuildingAttachment att = attachComplex(normalize("Chung cư TSQ"));

        assertThat(att.buildingId()).isEqualTo(older.getId());
    }

    @Test
    @DisplayName("S8 gọi lại S1 → cùng buildingId")
    void s8_repeatCallKeepsSameId() {
        seedComplex("TSQ", "Chung cư TSQ", 3, 100);
        Building strong = seedComplex("TSQ", "Chung cư TSQ", 55, 101);

        Integer first = attachComplex(normalize("Chung cư TSQ")).buildingId();
        Integer second = attachComplex(normalize("Chung cư TSQ")).buildingId();

        assertThat(first).isEqualTo(strong.getId());
        assertThat(second).isEqualTo(first);
        assertThat(countKey("tsq")).isEqualTo(2);
    }

    @Test
    @DisplayName("S10 NORMALIZED không đổi câu chuẩn")
    void s10_normalizeTextUnchanged() {
        seedComplex("TSQ", "Chung cư TSQ", 3, 100);
        seedComplex("TSQ", "Chung cư TSQ", 55, 101);

        NormalizationResult r = normalize("Chung cư TSQ");
        String detail = r.normalizedDetailAddress();
        library.resolveAfterNormalize(r);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo(detail);
        assertThat(detail).isEqualTo("Chung cư TSQ");
    }

    private NormalizationResult normalize(String detail) {
        NormalizationResult r = normalizer.normalize(
                detail, detail + ", Xã An Khánh, Thành phố Hà Nội", AN_KHANH);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        return r;
    }

    private Building seedComplex(String name, String alias, long usage, int parentId) {
        Building b = store.seedPending(name, "apartment_complex",
                BuildingLibraryService.buildingMatchKey(name),
                AN_KHANH.wardCode(), AN_KHANH.provinceCode(), alias);
        b.setBuildingType("COMPLEX");
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }

    private Building seedVerifiedComplex(String name, String alias, long usage, int parentId) {
        Building b = store.seedVerified(name, "apartment_complex",
                BuildingLibraryService.buildingMatchKey(name),
                AN_KHANH.wardCode(), AN_KHANH.provinceCode(), alias);
        b.setBuildingType("COMPLEX");
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }

    private Building seedUrban(String name, String alias, long usage, Integer parentId) {
        Building b = store.seedPending(name, "urban_area",
                BuildingLibraryService.buildingMatchKey(name),
                AN_KHANH.wardCode(), AN_KHANH.provinceCode(), alias);
        b.setBuildingType("PROJECT");
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }

    private Building seedTower(String name, String alias, long usage, int parentId) {
        Building b = store.seedPending(name, "tower",
                BuildingLibraryService.buildingMatchKey(name),
                AN_KHANH.wardCode(), AN_KHANH.provinceCode(), alias);
        b.setBuildingType("BUILDING");
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }

    private BuildingAttachment attachComplex(NormalizationResult r) {
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        return attachmentOf(r, map, "TSQ");
    }

    private BuildingAttachment attachBuilding(NormalizationResult r) {
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        return r.components().stream()
                .filter(c -> c.type() == ComponentType.BUILDING || c.type() == ComponentType.TOWER)
                .map(map::get)
                .filter(a -> a != null)
                .findFirst()
                .orElseThrow();
    }

    private static BuildingAttachment attachmentOf(NormalizationResult r,
                                                   Map<RecognizedComponent, BuildingAttachment> map,
                                                   String value) {
        return r.components().stream()
                .filter(c -> value.equalsIgnoreCase(c.value()))
                .map(map::get)
                .filter(a -> a != null)
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing attachment for " + value
                        + " components=" + r.components().stream()
                        .map(c -> c.type() + ":" + c.value()).toList()));
    }

    private long countKey(String matchKey) {
        return store.buildings().values().stream()
                .filter(b -> matchKey.equals(b.getMatchKey()))
                .count();
    }
}
```

S9 is the existing Phase 2 `p5_sameCodeDifferentParent` test; do not duplicate it here. Task 4 reruns that class.

If `Khu đô thị Mỗ Lao` does not parse as `URBAN_AREA` with value `Mỗ Lao`, fix the test input to the form VADS already recognizes (`KĐT Mỗ Lao`) before changing production code. Confirm with a one-off assertion on `r.components()`.

- [ ] **Step 2: Run acceptance tests to verify they fail**

```bash
mvn -q -Dtest=BuildingLibraryStrongestComplexUrbanTest test
```

Expected: FAIL on S1/S2/S3/S6/S7/S8 because `Chung cư TSQ` currently gets no attachment. S4/S5/S10 may already pass.

- [ ] **Step 3: Commit**

Skip unless the user asks to commit.

---

### Task 3: Wire strongest-pick into match and createCandidate

**Files:**
- Modify: `src/main/java/vn/pmtn/vnadmin/building/BuildingLibraryService.java:90-147`
- Modify: `src/main/java/vn/pmtn/vnadmin/building/JpaBuildingLibraryStore.java:47-63`
- Test: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryStrongestComplexUrbanTest.java`

**Interfaces:**
- Consumes: `filterByParent(hits, parentId, rank)`, `chooseStrongest`, `picksStrongestWithoutParent`, `chooseHit`
- Produces: `match(wardCode, node, parentId)` returns a hit for duplicate KĐT/chung cư with no parent; `createCandidate` reuses that winner for `buildingType` `COMPLEX` or `PROJECT`

- [ ] **Step 1: Change `resolveAfterNormalize` to pass the node into match**

Replace:

```java
MatchOutcome outcome = match(wardCode, n, parentId);
```

with the same call; update `match` to use `n.rank`.

- [ ] **Step 2: Replace `match`**

```java
private MatchOutcome match(String wardCode, Node n, Integer parentId) {
    List<Building> rawAlias = store.findByAliasNormalized(wardCode, n.aliasNorm);
    List<Building> aliasHits = filterByParent(rawAlias, parentId, n.rank);
    MatchOutcome aliasOutcome = decide(aliasHits, parentId, n.rank);
    if (aliasOutcome != null) return aliasOutcome;
    if (!rawAlias.isEmpty() && parentId == null && !picksStrongestWithoutParent(n.rank)) {
        return MatchOutcome.conflict();
    }

    List<Building> rawKey = store.findByMatchKey(wardCode, n.matchKey);
    List<Building> keyHits = filterByParent(rawKey, parentId, n.rank);
    if (keyHits.isEmpty()) {
        if (!rawKey.isEmpty() && parentId == null && !picksStrongestWithoutParent(n.rank)) {
            return MatchOutcome.conflict();
        }
        return MatchOutcome.none();
    }
    MatchOutcome keyOutcome = decide(keyHits, parentId, n.rank);
    return keyOutcome != null ? keyOutcome : MatchOutcome.conflict();
}

private static MatchOutcome decide(List<Building> hits, Integer parentId, int rank) {
    if (hits == null || hits.isEmpty()) return null;
    if (distinctIds(hits) == 1) return MatchOutcome.hit(hits.get(0));
    if (parentId == null && picksStrongestWithoutParent(rank)) {
        Building strongest = chooseStrongest(hits);
        return strongest == null ? MatchOutcome.conflict() : MatchOutcome.hit(strongest);
    }
    Building chosen = chooseHit(hits);
    if (chosen != null) return MatchOutcome.hit(chosen);
    return MatchOutcome.conflict();
}
```

Keep `chooseHit` unchanged for towers: one VERIFIED wins; two VERIFIED stay unresolved; several PENDING take the oldest id.

- [ ] **Step 3: Reuse strongest COMPLEX/PROJECT in `createCandidate`**

In `JpaBuildingLibraryStore.createCandidate`, replace the opening lookup with:

```java
int rank = rankForCreate(buildingType);
List<Building> existing = BuildingLibraryService.filterByParent(
        buildingRepository.findByWardKey(wardCode, matchKey, ACTIVE), parentBuildingId, rank);
if (!existing.isEmpty()) {
    Building chosen = BuildingLibraryService.picksStrongestWithoutParent(rank) && parentBuildingId == null
            ? BuildingLibraryService.chooseStrongest(existing)
            : existing.stream()
                    .filter(b -> "VERIFIED".equals(b.getBuildingStatus()))
                    .min(Comparator.comparing(Building::getId))
                    .orElseGet(() -> existing.stream()
                            .min(Comparator.comparing(Building::getId))
                            .orElseThrow());
    if (chosen == null) {
        chosen = existing.stream().min(Comparator.comparing(Building::getId)).orElseThrow();
    }
    ensureAlias(chosen, aliasRaw, aliasNormalized, matchRole);
    if (parentBuildingId != null) {
        assignParentIfEmpty(chosen, parentBuildingId);
    }
    chosen.setUsageCount(chosen.getUsageCount() + 1);
    chosen.setUpdatedAt(Instant.now());
    return buildingRepository.save(chosen);
}
```

Add:

```java
private static int rankForCreate(String buildingType) {
    if ("PROJECT".equals(buildingType)) return BuildingLibraryService.RANK_URBAN;
    if ("COMPLEX".equals(buildingType)) return BuildingLibraryService.RANK_COMPLEX;
    if ("BLOCK".equals(buildingType)) return BuildingLibraryService.RANK_BLOCK;
    if ("UNIT_BLOCK".equals(buildingType)) return BuildingLibraryService.RANK_UNIT;
    return BuildingLibraryService.RANK_TOWER;
}
```

`RANK_*` fields are package-visible `static final int` on `BuildingLibraryService`, same package as the store.

- [ ] **Step 4: Run acceptance tests**

```bash
mvn -q -Dtest=BuildingLibraryStrongestComplexUrbanTest,BuildingLibraryServiceTest test
```

Expected: PASS.

If S3 fails because VADS did not emit `URBAN_AREA`, change only the test input, not production match keys.

- [ ] **Step 5: Commit**

Skip unless the user asks to commit.

---

### Task 4: Keep Phase 1 / Phase 2 tower rules and verify live TSQ

**Files:**
- Test: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryPhase1AcceptanceTest.java`
- Test: `src/test/java/vn/pmtn/vnadmin/building/BuildingLibraryPhase2ParentTest.java`
- Modify: `development/building-library-strongest-complex-urban-spec.md` status line after verification

**Interfaces:**
- Consumes: Task 3 match behavior
- Produces: green building-library tests; live API evidence for ward `09556`

- [ ] **Step 1: Run existing building-library tests**

```bash
mvn -q -Dtest=BuildingLibraryPhase1AcceptanceTest,BuildingLibraryPhase2ParentTest,BuildingLibraryServiceTest,BuildingLibraryStrongestComplexUrbanTest test
```

Expected: PASS. F1 still attaches nothing for two VERIFIED `Tòa CT1`. F2 still picks the older PENDING CT9. P5 still creates two CT1 under Green and Blue.

- [ ] **Step 2: Run the module test suite that does not need MariaDB**

```bash
mvn -q -Dtest=BuildingLibrary* test
```

Expected: PASS.

- [ ] **Step 3: Restart the local API, then call the live cases**

The process in the terminal is still the old binary until restart. After restart on port 8080:

```powershell
function Call-Normalize($detail, $full, $ward) {
  $body = @{ detailAddress = $detail; fullAddress = $full; wardCode = $ward } | ConvertTo-Json -Compress
  Invoke-RestMethod -Uri 'http://localhost:8080/api/v1/addresses/normalize' -Method Post -ContentType 'application/json; charset=utf-8' -Body ([System.Text.Encoding]::UTF8.GetBytes($body))
}
Call-Normalize 'Chung cư TSQ' 'Chung cư TSQ, Phường Hà Đông, Hà Nội' '09556'
Call-Normalize 'Căn hộ 1805, Toà T2B, CHUNG CƯ TSQ' 'Căn hộ 1805, Toà T2B, CHUNG CƯ TSQ, Phường Hà Đông, Hà Nội' '09556'
Call-Normalize 'Tòa CT1' 'Tòa CT1, Phường Hà Đông, Hà Nội' '09556'
```

Expected:

- `Chung cư TSQ` → `selectedBuilding.buildingId = 2116`
- `Căn hộ 1805, Toà T2B, CHUNG CƯ TSQ` → `selectedBuilding.buildingId = 5489`, parent `2116`
- `Tòa CT1` → `selectedBuilding` absent

If live IDs differ because usage changed, the winner must still be the strongest COMPLEX `tsq` / its child T2B, and CT1 must still be empty.

- [ ] **Step 4: Mark the spec implemented**

In `development/building-library-strongest-complex-urban-spec.md` change:

```markdown
**Trạng thái:** Chờ duyệt spec
```

to:

```markdown
**Trạng thái:** Đã triển khai
```

- [ ] **Step 5: Commit**

Skip unless the user asks to commit.

---

## Self-review

1. Spec coverage: S1–S8 and S10 are Task 2/3; S9 is Task 4 via existing P5; tower no-parent rule is S4; parent-scoped tower is S5; no DB merge / no match_key change is a global constraint.
2. Placeholder scan: no TBD/TODO; test and production snippets are complete.
3. Type consistency: `filterByParent(..., rank)`, `chooseStrongest`, `picksStrongestWithoutParent`, `RANK_URBAN=10`, `RANK_COMPLEX=20` are the names Task 3 and `JpaBuildingLibraryStore` use.
