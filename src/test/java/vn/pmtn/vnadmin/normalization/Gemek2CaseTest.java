package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.parse.VadsComponentRecognizer;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class Gemek2CaseTest {

    private final VadsAddressNormalizer normalizer =
            new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());

    @Test
    void gluedBrandNumberIsTitleCasedNotAllCaps() {
        assertThat(VadsComponentRecognizer.formatCodeOrBrandToken("Gemek2")).isEqualTo("Gemek2");
        assertThat(VadsComponentRecognizer.formatCodeOrBrandToken("GEMEK2")).isEqualTo("Gemek2");
        assertThat(VadsComponentRecognizer.formatCodeOrBrandToken("CT12")).isEqualTo("CT12");
        assertThat(VadsComponentRecognizer.formatCodeOrBrandToken("HH1A")).isEqualTo("HH1A");
        assertThat(VadsComponentRecognizer.formatCodeOrBrandToken("N07")).isEqualTo("N07");
    }

    @Test
    void toaGemek2NormalizedDetailUsesTitleCase() {
        NormalizationResult r = normalizer.normalize(
                "Căn hộ 2515A, Toà Gemek2",
                "Căn hộ 2515A, Toà Gemek2, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 2515A, Tòa Gemek2");
    }

    @Test
    void toaAllCapsGemek2AlsoTitleCased() {
        NormalizationResult r = normalizer.normalize(
                "Căn hộ 2515A, Toà GEMEK2",
                "Căn hộ 2515A, Toà GEMEK2, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 2515A, Tòa Gemek2");
    }

    @Test
    void towerCodesStayUppercase() {
        NormalizationResult r = normalizer.normalize(
                "Căn hộ 2515A, Tòa CT12",
                "Căn hộ 2515A, Tòa CT12, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 2515A, Tòa CT12");
    }
}
