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
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

class BuildingLibraryPhase2ParentTest {

    private static final SelectedAdministrativeUnit AN_KHANH = FakeAdministrativeNameIndex.AN_KHANH;

    private InMemoryBuildingLibraryStore store;
    private BuildingLibraryService library;
    private VadsAddressNormalizer normalizer;

    @BeforeEach
    void setUp() {
        store = new InMemoryBuildingLibraryStore();
        library = new BuildingLibraryService(store);
        VadsRules rules = VadsRuleLoader.loadDefault();
        normalizer = new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex());
    }

    private NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", Xã An Khánh, Thành phố Hà Nội", AN_KHANH);
    }

    private Building byKey(String matchKey) {
        return store.buildings().values().stream()
                .filter(b -> matchKey.equals(b.getMatchKey()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing match_key " + matchKey
                        + " have " + store.buildings().values().stream().map(Building::getMatchKey).toList()));
    }

    private Building byKeyAndParent(String matchKey, Integer parentId) {
        return store.buildings().values().stream()
                .filter(b -> matchKey.equals(b.getMatchKey()))
                .filter(b -> parentId == null ? b.getParentBuildingId() == null
                        : parentId.equals(b.getParentBuildingId()))
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("P1 Toà CT2A + Chung cư HBI → CT2A.parent = HBI")
    void p1_towerUnderComplex() {
        NormalizationResult r = normalize("Căn hộ 502, Toà CT2A, Chung cư HBI");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        library.resolveAfterNormalize(r);

        Building hbi = byKey("hbi");
        Building ct2a = byKey("ct2a");
        assertThat(ct2a.getParentBuildingId()).isEqualTo(hbi.getId());
        assertThat(hbi.getParentBuildingId()).isNull();
        assertThat(hbi.getBuildingType()).isEqualTo("COMPLEX");
        assertThat(ct2a.getBuildingType()).isEqualTo("BUILDING");
    }

    @Test
    @DisplayName("P2 CT2A + HBI + KĐT → chuỗi 3 cấp")
    void p2_complexUnderUrban() {
        NormalizationResult r = normalize("Toà CT2A, Chung cư HBI, Khu đô thị Nam An Khánh");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        library.resolveAfterNormalize(r);

        Building kdt = byKey(BuildingLibraryService.buildingMatchKey("Nam An Khánh"));
        Building hbi = byKey("hbi");
        Building ct2a = byKey("ct2a");
        assertThat(hbi.getParentBuildingId()).isEqualTo(kdt.getId());
        assertThat(ct2a.getParentBuildingId()).isEqualTo(hbi.getId());
        assertThat(kdt.getBuildingType()).isEqualTo("PROJECT");
    }

    @Test
    @DisplayName("P3 Đơn nguyên 3 + Toà CT3 + KĐT")
    void p3_unitUnderTower() {
        NormalizationResult r = normalize("Đơn nguyên 3, Toà CT3, Khu đô thị Mới Trung Văn");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);

        Building kdt = store.buildings().values().stream()
                .filter(b -> "PROJECT".equals(b.getBuildingType()))
                .findFirst()
                .orElseThrow();
        Building ct3 = byKey("ct3");
        Building unit = store.buildings().values().stream()
                .filter(b -> "UNIT_BLOCK".equals(b.getBuildingType()))
                .findFirst()
                .orElseThrow();
        assertThat(ct3.getParentBuildingId()).isEqualTo(kdt.getId());
        assertThat(unit.getParentBuildingId()).isEqualTo(ct3.getId());
        assertThat(map.values()).isNotEmpty();
    }

    @Test
    @DisplayName("P4 Khối A + Toà tháp B")
    void p4_blockUnderTower() {
        NormalizationResult r = normalize("block a tower b");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        library.resolveAfterNormalize(r);

        Building tower = store.buildings().values().stream()
                .filter(b -> "BUILDING".equals(b.getBuildingType()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no tower; buildings="
                        + store.buildings().values() + " detail=" + r.normalizedDetailAddress()
                        + " types=" + r.components().stream().map(c -> c.type() + ":" + c.value()).toList()));
        Building block = store.buildings().values().stream()
                .filter(b -> "BLOCK".equals(b.getBuildingType()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("no block; buildings keys="
                        + store.buildings().values().stream().map(Building::getMatchKey).toList()
                        + " types=" + r.components().stream().map(c -> c.type() + ":" + c.value()).toList()));
        assertThat(block.getParentBuildingId()).isEqualTo(tower.getId());
    }

    @Test
    @DisplayName("P5 cùng CT1 khác KĐT → hai toà khác parent")
    void p5_sameCodeDifferentParent() {
        library.resolveAfterNormalize(normalize("Toà CT1, Khu đô thị Green"));
        library.resolveAfterNormalize(normalize("Toà CT1, Khu đô thị Blue"));

        Building green = byKey(BuildingLibraryService.buildingMatchKey("Green"));
        Building blue = byKey(BuildingLibraryService.buildingMatchKey("Blue"));
        Building ct1Green = byKeyAndParent("ct1", green.getId());
        Building ct1Blue = byKeyAndParent("ct1", blue.getId());
        assertThat(ct1Green.getId()).isNotEqualTo(ct1Blue.getId());
        assertThat(store.buildings().values().stream().filter(b -> "ct1".equals(b.getMatchKey())).count())
                .isEqualTo(2);
    }

    @Test
    @DisplayName("P6 gọi lại P1 → cùng id, parent không đổi")
    void p6_idempotentParent() {
        library.resolveAfterNormalize(normalize("Toà CT2A, Chung cư HBI"));
        Building ct2a = byKey("ct2a");
        Integer parent = ct2a.getParentBuildingId();
        Integer id = ct2a.getId();

        library.resolveAfterNormalize(normalize("Toà CT2A, Chung cư HBI"));
        assertThat(byKey("ct2a").getId()).isEqualTo(id);
        assertThat(byKey("ct2a").getParentBuildingId()).isEqualTo(parent);
        assertThat(store.buildings().values().stream().filter(b -> "ct2a".equals(b.getMatchKey())).count())
                .isEqualTo(1);
    }

    @Test
    @DisplayName("P7 chỉ Chung cư HBI → parent null")
    void p7_complexOnly() {
        library.resolveAfterNormalize(normalize("Chung cư HBI"));
        assertThat(byKey("hbi").getParentBuildingId()).isNull();
        assertThat(store.buildings()).hasSize(1);
    }

    @Test
    @DisplayName("P8 sảnh không tạo building_access")
    void p8_lobbySkipped() {
        NormalizationResult r = normalize("P1409 SẢNH A CC THE ZEI");
        library.resolveAfterNormalize(r);
        assertThat(store.buildings().values())
                .noneMatch(b -> "building_access".equals(b.getMatchRole()));
    }

    @Test
    @DisplayName("P11 CT2A + HBI → selectedBuilding là toà CT2A, không lấy HBI")
    void p11_selectedIsTower() {
        NormalizationResult r = normalize("Toà CT2A, Chung cư HBI, Khu đô thị Nam An Khánh");
        Map<RecognizedComponent, BuildingAttachment> map = library.resolveAfterNormalize(r);
        BuildingAttachment primary = library.selectPrimary(r, map);
        Building ct2a = byKey("ct2a");
        assertThat(primary).isNotNull();
        assertThat(primary.buildingId()).isEqualTo(ct2a.getId());
        assertThat(primary.buildingType()).isEqualTo("BUILDING");
        assertThat(primary.parentBuildingId()).isEqualTo(byKey("hbi").getId());
        assertThat(primary.latitude()).isNull();
    }

    @Test
    @DisplayName("P9 không đổi câu chuẩn hóa")
    void p9_normalizeUnchanged() {
        NormalizationResult r = normalize("Toà CT2A, Chung cư HBI, Khu đô thị Nam An Khánh");
        String detail = r.normalizedDetailAddress();
        library.resolveAfterNormalize(r);
        assertThat(r.normalizedDetailAddress()).isEqualTo(detail);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    @DisplayName("P11 KĐT không nhận cha dù lần sau bị khớp như chung cư")
    void p11_urbanNeverGetsParent() {
        library.resolveAfterNormalize(normalize("Khu đô thị Gemek 1"));
        library.resolveAfterNormalize(normalize("Chung cư Gemek 1, Khu đô thị An Khánh"));

        Building gemek = byKey("gemek1");
        assertThat(gemek.getBuildingType()).isEqualTo("PROJECT");
        assertThat(gemek.getParentBuildingId()).isNull();
    }

    @Test
    @DisplayName("P10 Gemek 2 + KĐT → gemek parent = KĐT")
    void p10_gemekUnderUrban() {
        library.resolveAfterNormalize(normalize("Toà Gemek 2, Khu đô thị Nam An Khánh"));
        Building gemek = byKey("gemek2");
        Building kdt = byKey(BuildingLibraryService.buildingMatchKey("Nam An Khánh"));
        assertThat(gemek.getParentBuildingId()).isEqualTo(kdt.getId());
        assertThat(store.buildings().values().stream().filter(b -> "gemek2".equals(b.getMatchKey())).count())
                .isEqualTo(1);
    }
}
