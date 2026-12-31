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
    void wrongTypeAliasCannotHideCorrectKey() {
        var wrong = seedTower("Gemek 2", "Chung cư Gemek 2", 55, 100);
        wrong.setBuildingType("BLOCK");
        var correct = seedComplex("Gemek 2", "Gemek", 1, 101);
        var match = attachBuilding(normalize("Chung cư Gemek 2"));
        assertThat(match.buildingId()).isEqualTo(correct.getId());
        assertThat(countKey("gemek2")).isEqualTo(2);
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
        seedTower("T2B", "Toà T2B", 1, weak.getId());
        Building t2bStrong = seedTower("T2B", "Toà T2B", 8, strong.getId());

        NormalizationResult r = normalize("Toà T2B, Chung cư TSQ");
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
    @DisplayName("S4/T4 hai Toà CT1 khác cha, gọi Toà CT1 → gắn bản usage cao hơn, không tạo")
    void s4_shortTowerWithoutParentPicksStrongest() {
        Building strong = seedTower("CT1", "Toà CT1", 9, 100);
        seedTower("CT1", "Toà CT1", 4, 101);

        BuildingAttachment att = attachBuilding(normalize("Toà CT1"));

        assertThat(att.buildingId()).isEqualTo(strong.getId());
        assertThat(countKey("ct1")).isEqualTo(2);
    }

    @Test
    @DisplayName("T1 hai Toà Gemek 2 khác cha → gắn usage cao hơn")
    void t1_duplicateTowerPicksHigherUsage() {
        seedTower("Gemek 2", "Toà Gemek 2", 3, 100);
        Building strong = seedTower("Gemek 2", "Toà Gemek 2", 55, 101);

        BuildingAttachment att = attachBuilding(normalize("Toà Gemek 2"));

        assertThat(att.buildingId()).isEqualTo(strong.getId());
        assertThat(countKey("gemek2")).isEqualTo(2);
    }

    @Test
    @DisplayName("T2 Chung cư Gemek 2 cùng tập match_key → không nhận ID của Toà")
    void t2_complexIgnoresStrongestTower() {
        seedTower("Gemek 2", "Toà Gemek 2", 3, 100);
        Building strong = seedTower("Gemek 2", "Toà Gemek 2", 55, 101);

        BuildingAttachment tower = attachBuilding(normalize("Toà Gemek 2"));
        BuildingAttachment complex = attachBuilding(normalize("Chung cư Gemek 2"));

        assertThat(tower.buildingId()).isEqualTo(strong.getId());
        assertThat(complex.buildingId()).isNotEqualTo(tower.buildingId());
        assertThat(countKey("gemek2")).isEqualTo(3);
    }

    @Test
    @DisplayName("T3 gọi lại T1 → cùng buildingId")
    void t3_repeatTowerCallKeepsSameId() {
        seedTower("Gemek 2", "Toà Gemek 2", 3, 100);
        Building strong = seedTower("Gemek 2", "Toà Gemek 2", 55, 101);

        Integer first = attachBuilding(normalize("Toà Gemek 2")).buildingId();
        Integer second = attachBuilding(normalize("Toà Gemek 2")).buildingId();

        assertThat(first).isEqualTo(strong.getId());
        assertThat(second).isEqualTo(first);
    }

    @Test
    @DisplayName("T6 VERIFIED usage thấp thắng PENDING usage cao cho toà không cha")
    void t6_verifiedTowerBeatsHigherUsagePending() {
        Building pending = seedTower("Gemek 2", "Toà Gemek 2", 80, 100);
        Building verified = seedVerifiedTower("Gemek 2", "Toà Gemek 2", 1, 101);

        BuildingAttachment att = attachBuilding(normalize("Toà Gemek 2"));

        assertThat(att.buildingId()).isEqualTo(verified.getId());
        assertThat(pending.getBuildingStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("T7 cùng usage cùng PENDING → id nhỏ hơn")
    void t7_towerTieBreaksToOldestId() {
        Building older = seedTower("Gemek 2", "Toà Gemek 2", 7, 100);
        seedTower("Gemek 2", "Toà Gemek 2", 7, 101);

        BuildingAttachment att = attachBuilding(normalize("Toà Gemek 2"));

        assertThat(att.buildingId()).isEqualTo(older.getId());
    }

    @Test
    @DisplayName("T8 còn bản mồ côi → chọn mồ côi, không chọn bản đã có cha")
    void t8_orphanTowerWinsOverParented() {
        Building orphan = seedTower("Gemek 2", "Toà Gemek 2", 1, null);
        seedTower("Gemek 2", "Toà Gemek 2", 99, 101);

        BuildingAttachment att = attachBuilding(normalize("Toà Gemek 2"));

        assertThat(att.buildingId()).isEqualTo(orphan.getId());
    }

    @Test
    @DisplayName("T9 CT1 + KĐT Green không lấy CT1 của Blue")
    void t9_towerWithParentDoesNotTakeOtherParent() {
        Building green = seedUrban("Green", "Khu đô thị Green", 5, null);
        Building blue = seedUrban("Blue", "Khu đô thị Blue", 5, null);
        Building ct1Green = seedTower("CT1", "Toà CT1", 1, green.getId());
        seedTower("CT1", "Toà CT1", 9, blue.getId());

        BuildingAttachment att = attachBuilding(normalize("Toà CT1, Khu đô thị Green"));

        assertThat(att.buildingId()).isEqualTo(ct1Green.getId());
        assertThat(att.parentBuildingId()).isEqualTo(green.getId());
    }

    @Test
    @DisplayName("T10 NORMALIZED không đổi câu chuẩn khi chọn toà mạnh nhất")
    void t10_normalizeTextUnchangedForTower() {
        seedTower("Gemek 2", "Toà Gemek 2", 3, 100);
        seedTower("Gemek 2", "Toà Gemek 2", 55, 101);

        NormalizationResult r = normalize("Toà Gemek 2");
        String detail = r.normalizedDetailAddress();
        library.resolveAfterNormalize(r);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo(detail);
        assertThat(detail).isEqualTo("Toà Gemek 2");
    }

    @Test
    @DisplayName("S5 hai CT1 khác cha, gọi CT1 + KĐT Green → gắn CT1 của Green")
    void s5_shortTowerWithParentUsesThatParent() {
        Building green = seedUrban("Green", "Khu đô thị Green", 5, null);
        Building blue = seedUrban("Blue", "Khu đô thị Blue", 5, null);
        Building ct1Green = seedTower("CT1", "Toà CT1", 1, green.getId());
        seedTower("CT1", "Toà CT1", 9, blue.getId());

        BuildingAttachment att = attachBuilding(normalize("Toà CT1, Khu đô thị Green"));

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

    private Building seedTower(String name, String alias, long usage, Integer parentId) {
        Building b = store.seedPending(name, "tower",
                BuildingLibraryService.buildingMatchKey(name),
                AN_KHANH.wardCode(), AN_KHANH.provinceCode(), alias);
        b.setBuildingType("BUILDING");
        b.setUsageCount(usage);
        b.setParentBuildingId(parentId);
        return b;
    }

    private Building seedVerifiedTower(String name, String alias, long usage, int parentId) {
        Building b = store.seedVerified(name, "tower",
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
