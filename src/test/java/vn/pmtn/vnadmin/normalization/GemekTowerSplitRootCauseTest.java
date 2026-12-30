package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/**
 * Root cause: keyword {@code tower}/{@code tháp} defaults to prefixAllowed=true, so it
 * interrupts a brand name ("Gemek tower 2") or a Toà NAME value ("TOÀ GEMEK TOWER 2").
 * Legitimate case TC013 "block a tower b" must keep working (tower after a finished component).
 */
class GemekTowerSplitRootCauseTest {

    private final VadsAddressNormalizer normalizer =
            new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());

    @Test
    void gemekTower2StaysOneBuildingName() {
        NormalizationResult r = normalizer.normalize(
                "Căn hộ 2515A, Gemek tower 2",
                "Căn hộ 2515A, Gemek tower 2, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Căn hộ 2515A, Toà Gemek Tower 2");
    }

    @Test
    void toaGemekTower2StaysOneBuildingName() {
        NormalizationResult r = normalizer.normalize(
                "TOÀ GEMEK TOWER 2",
                "TOÀ GEMEK TOWER 2, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Toà Gemek Tower 2");
    }

    @Test
    void ccGemekTower2StaysOneBuildingName() {
        NormalizationResult r = normalizer.normalize(
                "Căn hộ 2515A, cc Gemek tower 2",
                "Căn hộ 2515A, cc Gemek tower 2, Xã An Khánh, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.AN_KHANH);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Căn hộ 2515A, Chung cư Gemek Tower 2");
    }

    @Test
    void legitimateTowerKeywordAfterOtherComponent_tc013() {
        NormalizationResult r = normalizer.normalize(
                "block a tower b",
                "block a tower b, Phường Láng, Thành phố Hà Nội",
                FakeAdministrativeNameIndex.LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Khối A, Toà tháp B");
    }
}
