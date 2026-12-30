package vn.pmtn.vnadmin.normalization.text;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SeparatorRewriteTest {

    @Test
    void threeOrFewerSeparatorsStayUnchanged() {
        String raw = "PHÒNG 912- TOÀ CT2- CHUNG CƯ BỘ TƯ LỆNH";
        assertThat(SeparatorRewrite.rewriteIfNeeded(raw)).isEqualTo(raw);
    }

    @Test
    void moreThanThreeHyphenSeparatorsBecomeCommas() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "PHÒNG 912- TOÀ CT2- CHUNG CƯ BỘ TƯ LỆNH THỦ ĐÔ- YÊN NGHĨA- HÀ ĐÔNG"))
                .isEqualTo("PHÒNG 912, TOÀ CT2, CHUNG CƯ BỘ TƯ LỆNH THỦ ĐÔ, YÊN NGHĨA, HÀ ĐÔNG");
    }

    @Test
    void moreThanThreeDotSeparatorsBecomeCommas() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "P803. TOÀ N2D. KĐT TRUNG HOÀ NHÂN CHÍNH. NHÂN CHÍNH. THANH XUÂN. HÀ NỘI"))
                .isEqualTo("P803, TOÀ N2D, KĐT TRUNG HOÀ NHÂN CHÍNH, NHÂN CHÍNH, THANH XUÂN, HÀ NỘI");
    }

    @Test
    void gluedHyphenSeparatorsBecomeCommas() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "SỐ 07-NGÕ 02- ĐƯỜNG 3- PHÙ LỖ- SÓC SƠN-HÀ NỘI"))
                .isEqualTo("SỐ 07, NGÕ 02, ĐƯỜNG 3, PHÙ LỖ, SÓC SƠN, HÀ NỘI");
    }

    @Test
    void underscoreSeparatorsBecomeCommas() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "SN 3_NGÕ 2_ĐƯỜNG LÝ THƯỜNG KIỆT_TDP ĐÔNG CƯỜNG _PHƯỜNG VĨNH YÊN_PHÚ THỌ"))
                .isEqualTo("SN 3, NGÕ 2, ĐƯỜNG LÝ THƯỜNG KIỆT, TDP ĐÔNG CƯỜNG , PHƯỜNG VĨNH YÊN, PHÚ THỌ");
    }

    @Test
    void codeHyphenAndAbbreviationDotAreKeptWhenRewriteRuns() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "B6-04- TOÀ B- CC RIVERSIDE- P. TÂN PHÚ- Q7- TP. HCM"))
                .isEqualTo("B6-04, TOÀ B, CC RIVERSIDE, P. TÂN PHÚ, Q7, TP. HCM");
    }

    @Test
    void houseRangeHyphenIsKeptWhenRewriteRuns() {
        assertThat(SeparatorRewrite.rewriteIfNeeded(
                "CC HUD3 SỐ 121-123- ĐƯỜNG TÔ HIỆU- PHƯỜNG HÀ ĐÔNG- HÀ NỘI- VIỆT NAM"))
                .isEqualTo("CC HUD3 SỐ 121-123, ĐƯỜNG TÔ HIỆU, PHƯỜNG HÀ ĐÔNG, HÀ NỘI, VIỆT NAM");
    }
}
