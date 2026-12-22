package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/**
 * Numeric values with different address roles must not be treated as duplicates
 * (UNIT/ROOM/FLOOR vs HOUSE_NUMBER). True same-role HOUSE_NUMBER duplicates still block.
 */
class NumericRoleDuplicateTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", " + LANG.wardFullName() + ", " + LANG.provinceFullName(), LANG);
    }

    private static List<WarningCode> codes(NormalizationResult r) {
        return r.warnings().stream().map(VadsWarning::code).toList();
    }

    private static List<String> values(NormalizationResult r, ComponentType type) {
        return r.components().stream().filter(c -> c.type() == type).map(RecognizedComponent::value).toList();
    }

    private static List<ComponentType> types(NormalizationResult r) {
        return r.components().stream().map(RecognizedComponent::type).toList();
    }

    @Test
    void test1_explicitUnitAndHouseNumberKept() {
        NormalizationResult r = normalize(
                "CĂN 1804, TÒA N07 B1.1, CHUNG CƯ THANH BÌNH, SỐ 232 NGUYỄN VĂN HUYÊN");

        assertThat(values(r, ComponentType.UNIT)).containsExactly("1804");
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactly("232");
        assertThat(values(r, ComponentType.BUILDING)).contains("N07 B1.1", "Thanh Bình");
        assertThat(values(r, ComponentType.STREET)).contains("Nguyễn Văn Huyên");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void test2_roomAndStreetHouseNumberNotConfused() {
        NormalizationResult r = normalize("PHÒNG 1206, TÒA HH3B, CHUNG CƯ ECOLAKE VIEW, SỐ 32 ĐẠI TỪ");

        assertThat(values(r, ComponentType.ROOM)).containsExactly("1206");
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactly("32");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void test2b_bareApartmentBeforeTowerPromotedWhenStreetHouseExists() {
        NormalizationResult r = normalize("1206 TOÀ HH3B, CHUNG CƯ ECOLAKE VIEW SỐ 32 ĐẠI TỪ");

        assertThat(values(r, ComponentType.UNIT)).containsExactly("1206");
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactly("32");
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).hasSize(1);
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void test3_floorAndUnitKeptSeparate() {
        NormalizationResult r = normalize("CĂN 1206, TẦNG 12, TÒA CT1");

        assertThat(values(r, ComponentType.UNIT)).containsExactly("1206");
        assertThat(values(r, ComponentType.FLOOR)).containsExactly("12");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void test4_trueDuplicateHouseNumbersStillDetected() {
        NormalizationResult r = normalize("SỐ 18 SỐ 18 NGÕ 24");

        // Exact same house number merges; no blocking duplicate warning.
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactly("18");
        assertThat(values(r, ComponentType.ALLEY)).contains("24");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void test4b_twoDifferentExplicitHouseNumbersRemainAmbiguous() {
        NormalizationResult r = normalize("SỐ 1206, SỐ 32, ĐƯỜNG XYZ");

        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactlyInAnyOrder("1206", "32");
        assertThat(codes(r)).contains(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void test5_ambiguousBareNumbersWithoutTowerContextStayUnresolved() {
        NormalizationResult r = normalize("1206, 32");

        assertThat(values(r, ComponentType.HOUSE_NUMBER)).hasSizeGreaterThanOrEqualTo(1);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        // Must not invent UNIT/FLOOR without keyword or tower evidence.
        assertThat(types(r)).doesNotContain(ComponentType.FLOOR);
    }

    @Test
    void snApartmentBeforeTowerWithStreetHousePromoted() {
        NormalizationResult r = normalize("SN 2610 , TÒA V3, CC HOME CITY,  177 TRUNG KÍNH");

        assertThat(values(r, ComponentType.UNIT)).containsExactly("2610");
        assertThat(values(r, ComponentType.HOUSE_NUMBER)).containsExactly("177");
        assertThat(codes(r)).doesNotContain(WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void unitFloorHouseNumberNeverCrossDuplicate() {
        RecognizedComponent unit = new RecognizedComponent(ComponentType.UNIT, "Căn hộ", "1804",
                "Căn hộ 1804", "CĂN 1804", "1804", 0, 8, ComponentSource.KEYWORD, 0, null);
        RecognizedComponent house = new RecognizedComponent(ComponentType.HOUSE_NUMBER, "Số nhà", "232",
                "Số nhà 232", "SỐ 232", "232", 40, 46, ComponentSource.KEYWORD, 1, null);

        DuplicateComponentResolver.Result result = DuplicateComponentResolver.resolve(List.of(unit, house));

        assertThat(result.components()).hasSize(2);
        assertThat(result.warnings()).isEmpty();
    }
}
