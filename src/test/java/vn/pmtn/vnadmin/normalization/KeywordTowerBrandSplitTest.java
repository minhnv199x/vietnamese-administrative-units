package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class KeywordTowerBrandSplitTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", Phường Láng, Thành phố Hà Nội", LANG);
    }

    private static String buildingValue(NormalizationResult r) {
        return r.components().stream()
                .filter(c -> c.type() == ComponentType.BUILDING)
                .map(RecognizedComponent::value)
                .findFirst()
                .orElse(null);
    }

    private static String urbanValue(NormalizationResult r) {
        return r.components().stream()
                .filter(c -> c.type() == ComponentType.URBAN_AREA)
                .map(RecognizedComponent::value)
                .findFirst()
                .orElse(null);
    }

    @Test
    void toaParkTowerThenBrandWithoutCommaSplits() {
        NormalizationResult r = normalize("Toà Park 10 Times City");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Toà Park 10, Times City");
        assertThat(buildingValue(r)).isEqualTo("Park 10");
        assertThat(urbanValue(r)).isEqualTo("Times City");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE);
    }

    @Test
    void unitKeywordToaParkBrandWithoutCommaSplits() {
        NormalizationResult r = normalize("Căn hộ 1804 Toà Park 10 Times City");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 1804, Toà Park 10, Times City");
        assertThat(buildingValue(r)).isEqualTo("Park 10");
        assertThat(urbanValue(r)).isEqualTo("Times City");
    }

    @Test
    void chungCuAndSanhParkTowerThenBrandSplit() {
        NormalizationResult cc = normalize("Chung cư Park 10 Times City");
        assertThat(cc.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(cc.normalizedDetailAddress()).isEqualTo("Chung cư Park 10, Times City");

        NormalizationResult sanh = normalize("Sảnh Park 10 Times City");
        assertThat(sanh.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(sanh.normalizedDetailAddress()).isEqualTo("Sảnh Park 10, Times City");
    }

    @Test
    void gluedParkCodeThenBrandSplits() {
        NormalizationResult r = normalize("Toà Park5 Times City");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(urbanValue(r)).isEqualTo("Times City");
        assertThat(buildingValue(r)).isIn("Park 5", "Park5");
    }

    @Test
    void chungCuTowerCodeThenBrandSplits() {
        NormalizationResult r = normalize("Chung cư A2 Times City");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(buildingValue(r)).isEqualTo("A2");
        assertThat(urbanValue(r)).isEqualTo("Times City");
    }

    @Test
    void canonicalCommaFormStaysNormalized() {
        NormalizationResult r = normalize("Căn hộ 1804, Toà Park 10, Times City");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 1804, Toà Park 10, Times City");
    }

    @Test
    void unlabeledParkBrandStillSplits() {
        NormalizationResult r = normalize("P1804 PARK 10 TIMES CITY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 1804, Toà Park 10, Times City");
    }

    @Test
    void splitOutputIsIdempotent() {
        NormalizationResult first = normalize("Căn hộ 1804 Toà Park 10 Times City");
        NormalizationResult second = normalize(first.normalizedDetailAddress());
        assertThat(second.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(second.normalizedDetailAddress()).isEqualTo(first.normalizedDetailAddress());
    }

    @Test
    void complexNameEndingWithBrandIsNotSplit() {
        NormalizationResult r = normalize("Chung cư Phú Thịnh Green Park");
        assertThat(buildingValue(r)).isEqualTo("Phú Thịnh Green Park");
        assertThat(urbanValue(r)).isNull();
    }

    @Test
    void brandAloneAfterToaIsNotSplit() {
        NormalizationResult r = normalize("Toà Times City");
        assertThat(buildingValue(r)).isEqualTo("Times City");
        assertThat(urbanValue(r)).isNull();
    }
}
