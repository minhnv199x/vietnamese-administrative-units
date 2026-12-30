package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.TAN_SON_HOA;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/** Regression A–L for semantic/span-based duplicate resolution (not type-count). */
class DuplicateComponentResolverTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail, SelectedAdministrativeUnit selected) {
        return normalizer.normalize(detail, detail + ", " + selected.wardFullName() + ", " + selected.provinceFullName(),
                selected);
    }

    private static List<WarningCode> codes(NormalizationResult r) {
        return r.warnings().stream().map(VadsWarning::code).toList();
    }

    private static List<ComponentType> types(NormalizationResult r) {
        return r.components().stream().map(RecognizedComponent::type).toList();
    }

    private static List<String> valuesOf(NormalizationResult r, ComponentType type) {
        return r.components().stream().filter(c -> c.type() == type).map(RecognizedComponent::value).toList();
    }

    private static List<String> textsOf(NormalizationResult r, ComponentType type) {
        return r.components().stream().filter(c -> c.type() == type).map(RecognizedComponent::text).toList();
    }

    @Test
    void testA_towerAndApartmentComplexAreNotDuplicates() {
        NormalizationResult r = normalize("TÒA B CHUNG CƯ SÔNG NHUỆ, KIẾN HƯNG, HÀ ĐÔNG", LANG);

        assertThat(textsOf(r, ComponentType.BUILDING)).anyMatch(t -> t.contains("Toà") && t.contains("B"));
        assertThat(textsOf(r, ComponentType.BUILDING)).anyMatch(t -> t.contains("Chung cư") && t.contains("Sông Nhuệ"));
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.normalizedDetailAddress()).contains("Toà").contains("Chung cư");
    }

    @Test
    void testB_towerComplexAndStreetKept() {
        NormalizationResult r = normalize("TÒA N07 B1.1, CHUNG CƯ THANH BÌNH, ĐƯỜNG NGUYỄN VĂN HUYÊN", LANG);

        assertThat(valuesOf(r, ComponentType.BUILDING)).contains("N07 B1.1", "Thanh Bình");
        assertThat(valuesOf(r, ComponentType.STREET)).contains("Nguyễn Văn Huyên");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void testC_roomHouseComplexHouseNumberStreet() {
        NormalizationResult r = normalize("NHÀ A6 P 2207 CHUNG CƯ AN BÌNH SỐ 232 PHẠM VĂN ĐỒNG", LANG);

        assertThat(types(r)).contains(ComponentType.ROOM, ComponentType.BUILDING, ComponentType.HOUSE_NUMBER,
                ComponentType.STREET);
        assertThat(valuesOf(r, ComponentType.BUILDING)).anyMatch(v -> v.contains("A6"));
        assertThat(valuesOf(r, ComponentType.BUILDING)).contains("An Bình");
        assertThat(valuesOf(r, ComponentType.HOUSE_NUMBER)).contains("232");
        assertThat(valuesOf(r, ComponentType.STREET)).contains("Phạm Văn Đồng");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void testD_unitLobbyAndComplex() {
        NormalizationResult r = normalize("P1409 SẢNH A CC THE ZEI", LANG);

        assertThat(valuesOf(r, ComponentType.UNIT)).contains("1409");
        assertThat(textsOf(r, ComponentType.BUILDING)).anyMatch(t -> t.contains("Sảnh"));
        assertThat(textsOf(r, ComponentType.BUILDING)).anyMatch(t -> t.contains("Chung cư") && t.toLowerCase().contains("zei"));
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void testE_towerComplexHouseNumberStreet() {
        NormalizationResult r = normalize("TÒA NHÀ B3 CC SÀI GÒN AIRPORT PALAZA SỐ 1 BẠCH ĐẰNG", TAN_SON_HOA);

        assertThat(valuesOf(r, ComponentType.BUILDING)).contains("B3");
        assertThat(valuesOf(r, ComponentType.BUILDING)).anyMatch(v -> v.toLowerCase().contains("airport")
                || v.toLowerCase().contains("palaza") || v.toLowerCase().contains("sài gòn"));
        assertThat(valuesOf(r, ComponentType.HOUSE_NUMBER)).contains("1");
        assertThat(valuesOf(r, ComponentType.STREET)).contains("Bạch Đằng");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void testF_exactDuplicateHouseNumberMerged() {
        NormalizationResult r = normalize("SỐ 18 SỐ 18 NGÕ 24", LANG);

        assertThat(valuesOf(r, ComponentType.HOUSE_NUMBER)).containsExactly("18");
        assertThat(valuesOf(r, ComponentType.ALLEY)).contains("24");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void testG_exactDuplicateApartmentComplexMerged() {
        NormalizationResult r = normalize("CHUNG CƯ ABC, CHUNG CƯ ABC, ĐƯỜNG XYZ", LANG);

        assertThat(valuesOf(r, ComponentType.BUILDING)).hasSize(1);
        assertThat(valuesOf(r, ComponentType.BUILDING).get(0)).isEqualToIgnoringCase("ABC");
        assertThat(valuesOf(r, ComponentType.STREET)).contains("XYZ");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void testH_twoDifferentHouseNumbersRemainAmbiguous() {
        NormalizationResult r = normalize("SỐ 1206, SỐ 32, ĐƯỜNG XYZ", LANG);

        assertThat(valuesOf(r, ComponentType.HOUSE_NUMBER)).containsExactlyInAnyOrder("1206", "32");
        assertThat(codes(r)).contains(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void testI_laneAlleyHierarchyNotDuplicate() {
        NormalizationResult r = normalize("SỐ 12, NGÁCH 23, NGÕ 128, ĐƯỜNG 422", LANG);

        assertThat(valuesOf(r, ComponentType.HOUSE_NUMBER)).contains("12");
        assertThat(valuesOf(r, ComponentType.LANE)).contains("23");
        assertThat(valuesOf(r, ComponentType.ALLEY)).contains("128");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void testJ_similarTokenADoesNotMergeDifferentRoles() {
        NormalizationResult r = normalize("TÒA A KHU A, CHUNG CƯ A", LANG);

        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        // Tower A and complex A keep distinct components; do not collapse on shared token "A".
        long buildingCount = r.components().stream().filter(c -> c.type() == ComponentType.BUILDING).count();
        assertThat(buildingCount).isGreaterThanOrEqualTo(2);
    }

    @Test
    void testK_sameSpanSameRoleMergedByPriority() {
        RecognizedComponent keyword = new RecognizedComponent(ComponentType.BUILDING, "Chung cư", "ABC",
                "Chung cư ABC", "CHUNG CƯ ABC", "ABC", 0, 12, ComponentSource.KEYWORD, 0, null);
        RecognizedComponent inferred = new RecognizedComponent(ComponentType.BUILDING, "Chung cư", "ABC",
                "Chung cư ABC", "CHUNG CƯ ABC", "ABC", 0, 12, ComponentSource.CONTEXT_INFERENCE, 1, null);

        DuplicateComponentResolver.Result result = DuplicateComponentResolver.resolve(List.of(keyword, inferred));

        assertThat(result.components()).hasSize(1);
        assertThat(result.components().get(0).source()).isEqualTo(ComponentSource.KEYWORD);
        assertThat(result.warnings()).isEmpty();
    }

    @Test
    void testL_twoTowersSameRoleRemainAmbiguous() {
        NormalizationResult r = normalize("TÒA A1, TÒA A2, CHUNG CƯ ABC", LANG);

        assertThat(valuesOf(r, ComponentType.BUILDING)).filteredOn(v -> v.equalsIgnoreCase("A1")
                || v.equalsIgnoreCase("A2") || v.equalsIgnoreCase("ABC")).hasSize(3);
        assertThat(codes(r)).contains(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void hamletThonAndXomAreDistinctRoles() {
        NormalizationResult r = normalize("THÔN ĐẶNG GIANG, XÓM THỐNG NHẤT", LANG);

        assertThat(valuesOf(r, ComponentType.HAMLET)).contains("Đặng Giang", "Thống Nhất");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void compareKeyKeepsTowerCodePunctuation() {
        assertThat(DuplicateComponentResolver.compareKey("B1.1"))
                .isNotEqualTo(DuplicateComponentResolver.compareKey("B11"));
        assertThat(DuplicateComponentResolver.compareKey("18/24"))
                .isNotEqualTo(DuplicateComponentResolver.compareKey("1824"));
    }

    @Test
    void spanRelationClassifiesOverlapAndContainment() {
        RecognizedComponent outer = new RecognizedComponent(ComponentType.BUILDING, "Toà", "F15A16",
                "Toà F15A16", "TÒA F15A16", "F15A16", 0, 10, ComponentSource.KEYWORD, 0, null);
        RecognizedComponent inner = new RecognizedComponent(ComponentType.BUILDING, "Toà", "F",
                "Toà F", "TÒA F", "F", 0, 5, ComponentSource.KEYWORD, 1, null);
        RecognizedComponent disjoint = new RecognizedComponent(ComponentType.BUILDING, "Chung cư", "ABC",
                "Chung cư ABC", "CC ABC", "ABC", 20, 26, ComponentSource.ABBREVIATION, 2, null);

        assertThat(DuplicateComponentResolver.spanRelation(outer, inner))
                .isEqualTo(DuplicateComponentResolver.SpanRelation.CONTAINS);
        assertThat(DuplicateComponentResolver.spanRelation(inner, outer))
                .isEqualTo(DuplicateComponentResolver.SpanRelation.CONTAINED);
        assertThat(DuplicateComponentResolver.spanRelation(outer, disjoint))
                .isEqualTo(DuplicateComponentResolver.SpanRelation.DISJOINT);
        assertThat(DuplicateComponentResolver.spanRelation(outer, outer))
                .isEqualTo(DuplicateComponentResolver.SpanRelation.SAME);
    }
}
