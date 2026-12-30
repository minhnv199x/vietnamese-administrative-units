package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BACH_MAI;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class VadsStreetNameAfterCommaTest {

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
    void canonicalHouseAndLegacyWardStreetStayNormalized() {
        NormalizationResult first = normalize("SỐ 7 LÝ THÁI TỔ", HOAN_KIEM);
        assertThat(first.normalizedDetailAddress()).isEqualTo("Số 7, Lý Thái Tổ");

        NormalizationResult second = normalize(first.normalizedDetailAddress(), HOAN_KIEM);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo("Số 7, Lý Thái Tổ");
        assertThat(second.normalizedAddress()).isEqualTo(first.normalizedAddress());
    }

    @Test
    void canonicalAlleyThenCurrentWardStreetIsKept() {
        NormalizationResult first = normalize("SỐ 18 NGÕ 433 BẠCH MAI", BACH_MAI);
        assertThat(first.normalizedDetailAddress()).isEqualTo("Số 18, Ngõ 433, Bạch Mai");

        NormalizationResult second = normalize(first.normalizedDetailAddress(), BACH_MAI);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo("Số 18, Ngõ 433, Bạch Mai");
    }

    @Test
    void canonicalAlleyThenLegacyWardStreetIsKept() {
        NormalizationResult r = normalize("Ngõ 10, Láng Hạ", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Ngõ 10, Láng Hạ");
    }

    @Test
    void prefixedWardAfterStreetCoreIsStillRemoved() {
        NormalizationResult r = normalize("Số 18, Ngõ 433, Phường Bạch Mai", BACH_MAI);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 18, Ngõ 433");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Bạch Mai");
    }

    @Test
    void trailingDistrictAfterNamedStreetIsStillRemoved() {
        NormalizationResult r = normalize("Số 40, Ngõ 80, Lê Trọng Tấn, Thanh Xuân", BACH_MAI);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 40, Ngõ 80, Lê Trọng Tấn");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Thanh Xuân");
    }

    @Test
    void placeNameAfterResidentialGroupIsKept() {
        NormalizationResult r = normalize("Số 178, Tổ 3, Đa Sỹ", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 178, Tổ 3, Đa Sỹ");
    }

    @Test
    void streetAfterAlleyIsKeptWhenBuildingCodePrecedes() {
        NormalizationResult r = normalize("Dãy A4, Số 106C, Ngách 46, Ngõ 132, Cầu Giấy", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Dãy A4, Số 106C, Ngách 46, Ngõ 132, Cầu Giấy");
    }

    @Test
    void streetAfterAlleyIsKeptWhenBuildingNamePrecedes() {
        NormalizationResult r = normalize("Dãy Nhà Kinh Doanh, Ngõ 34/85, Cầu Giấy", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Dãy Nhà Kinh Doanh, Ngõ 34/85, Cầu Giấy");
    }

    @Test
    void areaAfterBuildingCodeIsKeptWhenNoStreetYet() {
        NormalizationResult r = normalize("Căn hộ 206, Toà D6, Láng Hạ", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Láng Hạ");
        assertThat(r.normalizedDetailAddress()).contains("Toà D6");
    }

    @Test
    void areaAfterNamedBuildingStaysNormalized() {
        NormalizationResult r = normalize("Căn hộ 204B, Toà 2, Chung cư Gemek, Láng Hạ", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Láng Hạ");
        assertThat(r.normalizedDetailAddress()).contains("Chung cư Gemek");
    }

    @Test
    void placeAfterLetteredResidentialGroupIsKept() {
        NormalizationResult r = normalize("Số 8D, Tổ dân phố D8, Láng Hạ", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 8D, Tổ dân phố D8, Láng Hạ");
    }

    @Test
    void trailingAdminAfterNamedStreetIsStillRemoved() {
        NormalizationResult r = normalize("Căn hộ 901, Toà B6, Đường Nam Cao, Láng Hạ", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 901, Toà B6, Đường Nam Cao");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Láng Hạ");
    }
}
