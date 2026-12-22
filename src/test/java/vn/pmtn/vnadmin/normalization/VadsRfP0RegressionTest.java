package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/**
 * Plan v1.1 §6 — P0 semantic regression. These tests encode required meaning;
 * they must fail on the pre-fix code and pass after semantics/status fixes.
 */
class VadsRfP0RegressionTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    @Test
    void rf001_operationalNoteInParenIsNotHouseNumberOrClinic() {
        NormalizationResult r = n("PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)", FakeAdministrativeNameIndex.LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain("17H30");
        assertThat(r.normalizedDetailAddress()).doesNotContainIgnoringCase("Đóng Cửa");
        assertThat(r.components().stream().noneMatch(c -> c.type() == ComponentType.HOUSE_NUMBER
                && c.value() != null && c.value().toUpperCase(Locale.ROOT).contains("17H"))).isTrue();
        assertThat(sideTexts(r)).anyMatch(t -> t.toUpperCase(Locale.ROOT).contains("17H30"));
    }

    @Test
    void rf002_facilityCodesAreNotHouseNumbers() {
        NormalizationResult r = n(
                "TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KIDA SỐ TT021 -TT022 KHU ĐÔ THỊ PHÚ LƯƠNG",
                FakeAdministrativeNameIndex.LANG);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
                .map(c -> c.value().toUpperCase(Locale.ROOT)))
                .noneMatch(v -> v.contains("TT021") || v.contains("TT022"));
        assertThat(r.normalizedDetailAddress()).doesNotContain("Số nhà TT021");
    }

    @Test
    void rf004_alternateAddressNotFlattenedIntoPrimary() {
        NormalizationResult r = n("81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)", FakeAdministrativeNameIndex.LANG);
        long houseCount = r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER).count();
        assertThat(houseCount).isLessThanOrEqualTo(1);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Số nhà 81, Số nhà 81");
        assertThat(sideTexts(r)).anyMatch(t -> t.contains("323/83") || t.toUpperCase(Locale.ROOT).contains("XUÂN"));
    }

    @Test
    void rf005_lobbyIsAccessNotPrimaryStreet() {
        NormalizationResult r = n(
                "PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)", FakeAdministrativeNameIndex.LANG);
        assertThat(r.normalizedDetailAddress()).contains("83B");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Sảnh 33");
        assertThat(sideTexts(r)).anyMatch(t -> t.toUpperCase(Locale.ROOT).contains("SẢNH")
                || t.toUpperCase(Locale.ROOT).contains("SANH"));
    }

    @Test
    void rf006_formerMarkersNotLooseComponents() {
        NormalizationResult r = n("26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)", FakeAdministrativeNameIndex.LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain(", Mới,");
        assertThat(r.components().stream().noneMatch(c -> "Mới".equalsIgnoreCase(c.value())
                || "Cũ".equalsIgnoreCase(c.value()))).isTrue();
        assertThat(sideTexts(r).stream().anyMatch(t -> t.toUpperCase(Locale.ROOT).contains("379")
                || t.toUpperCase(Locale.ROOT).contains("MỚI")
                || t.toUpperCase(Locale.ROOT).contains("CŨ"))).isTrue();
    }

    @Test
    void rf007_gateNumbersAreNotHouseNumbers() {
        NormalizationResult r = n(
                "HƯỚNG DƯƠNG 1-19 VINHOME RIVER SIDE PHÚC ĐỒNG (VÀO CỔNG AN NINH 28,29,30)",
                FakeAdministrativeNameIndex.LANG);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
                .map(RecognizedComponent::value))
                .noneMatch(v -> v.equals("28") || v.equals("29") || v.equals("30"));
        assertThat(sideTexts(r)).anyMatch(t -> t.contains("28") || t.toUpperCase(Locale.ROOT).contains("CỔNG"));
    }

    @Test
    void rf008_companyAfterFloorIsOrganizationNotTower() {
        NormalizationResult r = n("SỐ 88 TRƯỜNG CHINH, TẦNG 3 CTY THUỐC THÚ Y TW1", FakeAdministrativeNameIndex.LANG);
        assertThat(r.components().stream().anyMatch(c -> c.type() == ComponentType.HOUSE_NUMBER
                && "88".equals(c.value()))).isTrue();
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.BUILDING || c.type() == ComponentType.TOWER)
                .map(c -> c.value().toUpperCase(Locale.ROOT)))
                .noneMatch(v -> v.contains("CTY") || v.contains("THUỐC") || v.contains("TW1"));
        assertThat(r.components().stream().anyMatch(c -> c.type() == ComponentType.ORGANIZATION
                || (c.type() == ComponentType.LANDMARK && c.value().toUpperCase(Locale.ROOT).contains("CTY"))
                || r.unresolved().stream().anyMatch(u -> u.text().toUpperCase(Locale.ROOT).contains("CTY"))
                || sideTexts(r).stream().anyMatch(t -> t.toUpperCase(Locale.ROOT).contains("CTY")))).isTrue();
    }

    @Test
    void rf009_apartmentCodeWithSoIsUnitNotHouseNumber() {
        NormalizationResult r = n(
                "CĂN HỘ SỐ S2403, TÒA CHUNG CƯ THE ONE, KĐT GAMUDA", FakeAdministrativeNameIndex.LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Số nhà S2403");
        assertThat(r.components().stream().anyMatch(c -> c.type() == ComponentType.UNIT
                && c.value().toUpperCase(Locale.ROOT).replace(" ", "").contains("S2403"))).isTrue();
    }

    @Test
    void rf012_compoundTowerProtected() {
        NormalizationResult r = n("TÒA N07 B2 KĐT DICH VỌNG", FakeAdministrativeNameIndex.LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Tòa N07 B2, Khu đô thị Dich Vọng");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Tòa N07, Tòa B2");
    }

    @Test
    void subdivisionPromotedBeforeHouseAndBrandIsNormalizedNotStaleUnresolved() {
        // Eval row 1: HOA PHƯỢNG 7 starts unresolved then promoteSubdivision → SUBDIVISION.
        // Stale COMPONENT_TYPE_UNRESOLVED must not block NORMALIZED.
        NormalizationResult r = n("HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE", FakeAdministrativeNameIndex.LANG);
        assertThat(r.components().stream().map(c -> c.type())).contains(
                ComponentType.HOUSE_NUMBER, ComponentType.SUBDIVISION, ComponentType.URBAN_AREA);
        assertThat(r.unresolved()).isEmpty();
        assertThat(r.warnings().stream().map(VadsWarning::code))
                .doesNotContain(WarningCode.COMPONENT_TYPE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Số nhà 22");
        assertThat(r.normalizedDetailAddress()).containsIgnoringCase("Hoa Phượng 7");
    }

    private static NormalizationResult n(String detail, SelectedAdministrativeUnit ward) {
        String full = detail + ", " + ward.wardFullName() + ", " + ward.provinceFullName();
        return normalizer.normalize(detail, full, ward);
    }

    private static List<String> sideTexts(NormalizationResult r) {
        return r.sideContents().stream().map(SideContent::text).toList();
    }
}
