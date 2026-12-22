package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/** P3.1 — safer recognition for common COMPONENT_TYPE_UNRESOLVED cases (no new component types). */
class ComponentTypeUnresolvedP31Test {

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

    private static List<ComponentType> types(NormalizationResult r) {
        return r.components().stream().map(RecognizedComponent::type).toList();
    }

    private static List<String> texts(NormalizationResult r, ComponentType type) {
        return r.components().stream().filter(c -> c.type() == type).map(RecognizedComponent::text).toList();
    }

    @Test
    void nursingCenterRecognizedAsOrganization() {
        NormalizationResult r = normalize("TRUNG TÂM DƯỠNG LÃO TÂM AN");

        assertThat(types(r)).containsExactly(ComponentType.ORGANIZATION);
        assertThat(r.normalizedDetailAddress()).containsIgnoringCase("Tâm An");
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void respiratoryCenterWithHospitalKeepsBothOrganizations() {
        NormalizationResult r = normalize("TRUNG TÂM HÔ HẤP BV BẠCH MAI TẦNG 17 P1710");

        assertThat(types(r)).contains(ComponentType.ORGANIZATION, ComponentType.FLOOR, ComponentType.ROOM);
        assertThat(texts(r, ComponentType.ORGANIZATION)).anyMatch(t -> t.toLowerCase().contains("hô hấp"));
        assertThat(texts(r, ComponentType.ORGANIZATION)).anyMatch(t -> t.toLowerCase().contains("bạch mai"));
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.unresolved()).isEmpty();
    }

    @Test
    void standaloneRespiratoryCenterIsOrganizationNotGuessedStreet() {
        NormalizationResult r = normalize("TRUNG TÂM HÔ HẤP");

        assertThat(types(r)).containsExactly(ComponentType.ORGANIZATION);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
    }

    @Test
    void vanMieuAloneIsLandmarkOnly() {
        NormalizationResult r = normalize("VĂN MIẾU");

        assertThat(types(r)).containsExactly(ComponentType.LANDMARK);
        assertThat(codes(r)).contains(WarningCode.LANDMARK_ONLY)
                .doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void vanMieuWithStreetIsLandmarkAlongsideAddress() {
        NormalizationResult r = normalize("SỐ 9 NGÕ 115 NGUYỄN KHUYẾN,VĂN MIẾU");

        assertThat(types(r)).contains(ComponentType.HOUSE_NUMBER, ComponentType.ALLEY, ComponentType.STREET,
                ComponentType.LANDMARK);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void nearVanMieuStillLandmarkCue() {
        NormalizationResult r = normalize("GẦN VĂN MIẾU, SỐ 10 QUỐC TỬ GIÁM");

        assertThat(types(r)).contains(ComponentType.LANDMARK, ComponentType.HOUSE_NUMBER, ComponentType.STREET);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void collectiveHousingNotPostOfficeOrganization() {
        NormalizationResult r = normalize("TẬP THỂ BƯU ĐIỆN");

        assertThat(types(r)).containsExactly(ComponentType.RESIDENTIAL_AREA);
        assertThat(texts(r, ComponentType.RESIDENTIAL_AREA)).anyMatch(t -> t.toLowerCase().contains("bưu điện"));
        assertThat(types(r)).doesNotContain(ComponentType.ORGANIZATION);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void collectiveHousingWithBuildingAndAlley() {
        NormalizationResult r = normalize("PHÒNG 104, NHÀ A2 TẬP THỂ BƯU ĐIỆN, NGÁCH 27/24 NGÕ THỔ QUAN");

        assertThat(types(r)).contains(ComponentType.ROOM, ComponentType.BUILDING, ComponentType.RESIDENTIAL_AREA,
                ComponentType.LANE, ComponentType.ALLEY);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
    }

    @Test
    void rehabPhraseAloneStaysUnresolved() {
        NormalizationResult r = normalize("PHỤC HỒI CHỨC NĂNG");

        assertThat(r.unresolved()).isNotEmpty();
        assertThat(codes(r)).contains(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void rehabPhraseAfterDepartmentWithHospitalBecomesOrganization() {
        NormalizationResult r = normalize(
                "KHOA NỘI TỔNG HỢP, PHỤC HỒI CHỨC NĂNG TÒA 10 BV CHẤN THƯƠNG CHỈNH HÌNH");

        assertThat(types(r)).contains(ComponentType.ORGANIZATION, ComponentType.BUILDING);
        assertThat(texts(r, ComponentType.ORGANIZATION))
                .anyMatch(t -> t.toLowerCase().contains("phục hồi"));
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.unresolved()).isEmpty();
    }

    @Test
    void khoaPhucHoiChucNangStillWorks() {
        NormalizationResult r = normalize("BỆNH VIỆN A, KHOA PHỤC HỒI CHỨC NĂNG");

        assertThat(types(r)).containsExactly(ComponentType.ORGANIZATION, ComponentType.ORGANIZATION);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
    }

    @Test
    void roomInBuildingNotConfusedWithRehab() {
        NormalizationResult r = normalize("PHÒNG 203, TÒA NHÀ B");

        assertThat(types(r)).containsExactly(ComponentType.ROOM, ComponentType.BUILDING);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void clinicAloneStillOrganization() {
        NormalizationResult r = normalize("PHÒNG KHÁM A");

        assertThat(types(r)).containsExactly(ComponentType.ORGANIZATION);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void chuaPagodaAfterCollectiveHousingIsLandmarkNotUnresolved() {
        NormalizationResult r = normalize("PHÒNG 112 G2 TẬP THỂ HỌC VIỆN NGÂN HÀNG, CHÙA BỘC");

        assertThat(types(r)).contains(ComponentType.ROOM, ComponentType.RESIDENTIAL_AREA, ComponentType.LANDMARK);
        assertThat(codes(r)).doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }
}
