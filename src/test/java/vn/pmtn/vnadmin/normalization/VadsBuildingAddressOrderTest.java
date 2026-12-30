package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BACH_MAI;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.THANH_XUAN;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.TU_LIEM;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class VadsBuildingAddressOrderTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail, SelectedAdministrativeUnit selected) {
        return normalizer.normalize(detail, detail + ", " + selected.wardFullName() + ", " + selected.provinceFullName(),
                selected);
    }

    @Test
    void apartmentAndUrbanBrandComeBeforeHouseAndStreet() {
        NormalizationResult r = normalize("Căn hộ 1203, Times City, 458 Minh Khai", BACH_MAI);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Căn hộ 1203, Times City, Số 458, Minh Khai");
    }

    @Test
    void apartmentTowerAndComplexComeBeforeHouseAndStreet() {
        NormalizationResult r = normalize("P503, Toà N02 Berriver, Số 390 Nguyễn Văn Cừ", TU_LIEM);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Căn hộ 503, Toà N02, Berriver, Số 390, Nguyễn Văn Cừ");
    }

    @Test
    void labeledApartmentComplexKeepsBuildingThenStreetOrder() {
        NormalizationResult r = normalize("P1707 CC IRIS GARDEN CT3 30 TRẦN HỮU DỰC", LANG);

        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Căn hộ 1707, Toà CT3, Chung cư Iris Garden, Số 30, Trần Hữu Dực");
    }

    @Test
    void streetAddressWithoutBuildingKeepsHouseStreetThenUrbanArea() {
        NormalizationResult r = normalize("Số 12 KĐT Văn Quán", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Khu đô thị Văn Quán");
    }

    @Test
    void houseStreetWithoutBuildingIsUnchanged() {
        NormalizationResult r = normalize("54 Lê Văn Lương", THANH_XUAN);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 54, Lê Văn Lương");
    }

    @Test
    void blockAndUrbanAreaComeBeforeHouseNumberWithoutStreet() {
        NormalizationResult r = normalize("SN 13 DÃY 8 KHU ĐT PACKCITY", LANG);

        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Dãy 8, Khu đô thị Packcity, Số 13");
    }
}
