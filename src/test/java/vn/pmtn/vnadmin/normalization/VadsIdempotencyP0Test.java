package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BA_DINH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BACH_MAI;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.SAI_GON;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/** P0 idempotency: canonical comma forms must survive a second normalize. */
class VadsIdempotencyP0Test {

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
    void provinceNamedStreetAfterCommaStaysNormalized() {
        NormalizationResult first = normalize("311 ĐÀ NẴNG", LANG);
        assertThat(first.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(first.normalizedDetailAddress()).isEqualTo("Số 311, Đà Nẵng");

        NormalizationResult second = normalize(first.normalizedDetailAddress(), LANG);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo("Số 311, Đà Nẵng");
    }

    @Test
    void provinceNamedStreetAfterAlleyCommaStaysNormalized() {
        NormalizationResult first = normalize("SỐ 35 NGÕ 75 VĨNH PHÚC", BA_DINH);
        assertThat(first.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(first.normalizedDetailAddress()).contains("Vĩnh Phúc");

        NormalizationResult second = normalize("Số 35, Ngõ 75, Vĩnh Phúc", BA_DINH);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).contains("Vĩnh Phúc");
        assertThat(second.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void trailingProvinceAfterNumberedStreetIsStillRemoved() {
        NormalizationResult r = normalize("Số 10, Đường 19, Hà Nội", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Hà Nội");
    }

    @Test
    void xaDanStreetAfterCommaStaysNormalized() {
        NormalizationResult first = normalize("124 XÃ ĐÀN", HOAN_KIEM);
        assertThat(first.normalizedDetailAddress()).isEqualTo("Số 124, Xã Đàn");

        NormalizationResult second = normalize(first.normalizedDetailAddress(), HOAN_KIEM);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo("Số 124, Xã Đàn");
        assertThat(second.components().stream().map(RecognizedComponent::type)).contains(ComponentType.STREET);
        assertThat(second.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_MAPPING_UNRESOLVED);
    }

    @Test
    void unknownXaAfterHamletStaysInDetail() {
        NormalizationResult r = normalize("Thôn An Lãng Xã Hồng Phúc", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("An Lãng").contains("Hồng Phúc");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_MAPPING_UNRESOLVED);
    }

    @Test
    void letterStartHouseNumberAfterSoNhaIsRecognized() {
        NormalizationResult r = normalize("Số nhà E22, Láng Hạ", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).startsWith("Số E22");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.COMPONENT_TYPE_UNRESOLVED);
    }

    @Test
    void snLetterStartHouseNumberRoundTripStaysNormalized() {
        NormalizationResult first = normalize("SN E22 LÁNG HẠ", LANG);
        assertThat(first.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(first.normalizedDetailAddress()).contains("E22");

        NormalizationResult second = normalize(first.normalizedDetailAddress(), LANG);
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo(first.normalizedDetailAddress());
    }

    @Test
    void bareSoFacilityCodeIsStillNotAHouseNumber() {
        NormalizationResult r = normalize(
                "TRUNG TÂM CHĂM SÓC NGƯỜI CAO TUỔI KIDA SỐ TT021 -TT022 KHU ĐÔ THỊ PHÚ LƯƠNG", LANG);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)).isEmpty();
        assertThat(r.normalizedDetailAddress()).contains("TT021");
    }

    @Test
    void streetNameEndingWithDauIsKept() {
        NormalizationResult r = normalize("Số 48, Nguyễn Văn Đậu", SAI_GON);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Đậu");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT);
    }

    @Test
    void alleyNameDauIsKept() {
        NormalizationResult r = normalize("Số 12, Ngõ Dâu", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Dâu");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT);
    }

    @Test
    void dauGiayPlaceNameIsStillKept() {
        NormalizationResult r = normalize("Xã Dầu Giây", LANG);
        assertThat(r.normalizedDetailAddress()).contains("Dầu Giây");
    }

    @Test
    void cuoiNgachAccessPhraseIsStillKept() {
        NormalizationResult r = normalize("CUỐI NGÁCH 23 NGÕ 128 ĐƯỜNG 422", LANG);
        assertThat(r.normalizedDetailAddress()).containsIgnoringCase("Cuối");
    }

    @Test
    void provinceNamedStreetAfterHouseNumberIsKeptWhenEarlierSegmentsExist() {
        NormalizationResult r = normalize("Phòng 406, Khu H, Số 7.2, Vĩnh Phúc", BACH_MAI);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Vĩnh Phúc");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void provinceNamedStreetAfterAlleyIsKeptWhenAreaNamePrecedes() {
        NormalizationResult r = normalize(
                "Nhà K, Tập thể Quân, Khu Thủ Đô, Số 10, Ngõ 376, Vĩnh Phúc", BA_DINH);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Vĩnh Phúc");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void provinceNamedStreetAfterKmMarkerIsKept() {
        NormalizationResult r = normalize("Số 794, Km 4, Đà Nẵng", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Đà Nẵng");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void marketNameEndingWithDauIsKept() {
        NormalizationResult r = normalize("Chợ Dầu", LANG);
        assertThat(r.normalizedDetailAddress()).contains("Dầu");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT);
    }
}
