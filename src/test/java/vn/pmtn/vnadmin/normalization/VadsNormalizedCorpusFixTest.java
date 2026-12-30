package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BA_DINH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.SAI_GON;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.THANH_XUAN;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsTextPreprocessor;
import vn.pmtn.vnadmin.normalization.text.VadsTokenizer;

/** Corpus NORMALIZED defects: weak hyphen/underscore, glued admin tails, SỐ9/SN9, KIỆT in street names. */
class VadsNormalizedCorpusFixTest {

    private static VadsAddressNormalizer normalizer;
    private static VadsTextPreprocessor preprocessor;
    private static VadsTokenizer tokenizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
        preprocessor = new VadsTextPreprocessor();
        tokenizer = new VadsTokenizer();
    }

    private static NormalizationResult normalize(String detail, SelectedAdministrativeUnit selected) {
        return normalizer.normalize(detail, detail + ", " + selected.wardFullName() + ", " + selected.provinceFullName(),
                selected);
    }

    @Test
    void hyphenBesideAlleyKeywordSplitsBuildingFromAlley() {
        NormalizationResult r = normalize("TOÀ THÀNH ĐẠT GLOBAL-NGÕ 67-NGÁCH 61/67 NGUYỄN TRÃI", LANG);

        assertThat(r.normalizedDetailAddress()).doesNotContain("Global-ngõ").doesNotContain("GLOBAL-NGÕ");
        assertThat(r.normalizedDetailAddress()).contains("Ngõ 67").contains("Ngách 61/67");
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.BUILDING
                && c.value().toLowerCase().contains("thành đạt global"));
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.ALLEY && c.value().equals("67"));
    }

    @Test
    void hyphenAndUnderscoreBesideHamletKeywordsSplit() {
        assertThat(normalize("33-XÓM 6-THÔN PHƯƠNG VIÊN 2", LANG).normalizedDetailAddress())
                .isEqualTo("Số 33, Xóm 6, Thôn Phương Viên 2");
        assertThat(normalize("SỐ 1 NGÕ 4 HỒNG LIÊN_THÔN TỰ NHIÊN", LANG).normalizedDetailAddress())
                .isEqualTo("Số 1, Ngõ 4, Hồng Liên, Thôn Tự Nhiên");
        assertThat(normalize("55E-NGÕ 85 XUÂN THUỶ", LANG).normalizedDetailAddress())
                .isEqualTo("Số 55E, Ngõ 85, Xuân Thuỷ");
    }

    @Test
    void houseAndTowerHyphensStayIntact() {
        assertThat(normalize("20-1 nguyễn trãi", LANG).normalizedDetailAddress())
                .isEqualTo("Số 20-1, Nguyễn Trãi");
        assertThat(normalize("Số 12-5 Nguyễn Trãi", LANG).normalizedDetailAddress())
                .isEqualTo("Số 12-5, Nguyễn Trãi");
        assertThat(normalize("Toà N17-2 Linh Đàm", LANG).normalizedDetailAddress())
                .isEqualTo("Toà N17-2, Linh Đàm");
        assertThat(normalize("Toà 311-313 Trường Chinh", LANG).normalizedDetailAddress())
                .isEqualTo("Toà 311-313, Trường Chinh");
        assertThat(normalize("25/88 TRẦN QUANG KHẢI", LANG).normalizedDetailAddress())
                .isEqualTo("Số 25/88, Trần Quang Khải");
    }

    @Test
    void spacedDashBeforeUnknownAdminPrefixIsKept() {
        assertThat(normalize("84 TỔ 3 ẤP LỘ 25 - XÃ DẦU GIÂY", LANG).normalizedDetailAddress())
                .isEqualTo("Số 84, Tổ 3, Ấp Lộ 25, Xã Dầu Giây");
    }

    @Test
    void tokenizerKeepsCodeHyphensAndSplitsKeywordHyphens() {
        assertThat(tokenTexts("20-1 Nguyễn Trãi")).contains("20-1");
        assertThat(tokenTexts("N17-2")).contains("N17-2");
        assertThat(tokenTexts("GLOBAL-NGÕ 67")).contains("GLOBAL", "NGÕ", "67").doesNotContain("GLOBAL-NGÕ");
        assertThat(tokenTexts("HỒNG LIÊN_THÔN TỰ NHIÊN")).contains("HỒNG", "LIÊN", "THÔN");
    }

    @Test
    void trailingDistrictAndProvinceAfterStreetAreStripped() {
        NormalizationResult r = normalize("21 NGÕ 28 ÔNG ÍCH KHIÊM BA ĐÌNH HÀ NỘI", BA_DINH);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 21, Ngõ 28, Ông Ích Khiêm");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Ba Đình").doesNotContain("Hà Nội");
    }

    @Test
    void trailingLegacyDistrictAfterAlleyChainIsStripped() {
        assertThat(normalize("610H2 NGÕ 147/2 TÂN MAI HOÀNG MAI HÀ NỘI", THANH_XUAN).normalizedDetailAddress())
                .isEqualTo("Số 610H2, Ngõ 147/2, Tân Mai");
        assertThat(normalize("SỐ 6 NGÁCH 22 NGÕ 31 TRẦN QUỐC HOÀN HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 6, Ngách 22, Ngõ 31, Trần Quốc Hoàn");
        assertThat(normalize("15 HÀNG KHOAI HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 15, Phố Hàng Khoai");
    }

    @Test
    void streetNamesThatCollideWithAdminUnitsStay() {
        assertThat(normalize("SỐ 7 LÝ THÁI TỔ, HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 7, Lý Thái Tổ");
        assertThat(normalize("123 Đường Hà Nội", SAI_GON).normalizedDetailAddress())
                .isEqualTo("Số 123, Đường Hà Nội");
        assertThat(normalize("Số 5 Ngõ 10 Láng Hạ", LANG).normalizedDetailAddress())
                .isEqualTo("Số 5, Ngõ 10, Láng Hạ");
        assertThat(normalize("SỐ 52BT4 KĐT VĂN QUÁN", LANG).normalizedDetailAddress())
                .isEqualTo("Số 52, Biệt thự BT4, Khu đô thị Văn Quán");
    }

    @Test
    void gluedHouseNumberMarkersAreNotTowers() {
        assertThat(normalize("SỐ9 NGÕ17-17/2 TẠ QUANG BỬU", LANG).normalizedDetailAddress())
                .isEqualTo("Số 9, Ngõ 17-17/2, Tạ Quang Bửu");
        assertThat(normalize("SN9 NGÕ 201/18 TỔ 2", LANG).normalizedDetailAddress())
                .isEqualTo("Số 9, Ngõ 201/18, Tổ 2");
        assertThat(normalize("SỐ9 NGÕ 17 TẠ QUANG BỬU", LANG).normalizedDetailAddress())
                .isEqualTo("Số 9, Ngõ 17, Tạ Quang Bửu");
        assertThat(normalize("SỐ11NGÕ1194/136/3 ĐƯỜNG LANG", LANG).normalizedDetailAddress())
                .isEqualTo("Số 11, Ngõ 1194/136/3, Đường Lang");
    }

    @Test
    void separatedHouseMarkersAndTowerCodesStay() {
        assertThat(normalize("SN 34 NGÕ 26 VÕ VĂN DŨNG", LANG).normalizedDetailAddress())
                .isEqualTo("Số 34, Ngõ 26, Võ Văn Dũng");
        assertThat(normalize("SN 22 VINHOME RIVERSIDE", LANG).normalizedDetailAddress())
                .isEqualTo("Số 22, Vinhome Riverside");
        assertThat(normalize("S202 VINHOME SMART CITY", LANG).normalizedDetailAddress())
                .startsWith("Toà S202");
        assertThat(normalize("P2515A Gemek 2", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 2515A, Toà Gemek 2");
    }

    @Test
    void kietInsideStreetNameIsNotAnAlley() {
        assertThat(normalize("NHÀ SỐ 60 LÝ THƯỜNG KIỆT", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 60, Lý Thường Kiệt");
        assertThat(normalize("NHÀ SỐ 60 LÝ THƯỜNG KIỆT HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 60, Lý Thường Kiệt");
        NormalizationResult kietDash = normalize("NHÀ SỐ 60 LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO", HOAN_KIEM);
        assertThat(kietDash.normalizedDetailAddress()).contains("Lý Thường Kiệt").contains("Trần Hưng Đạo");
        assertThat(kietDash.components()).noneMatch(c -> c.type() == ComponentType.ALLEY);
        assertThat(kietDash.normalizedDetailAddress()).doesNotStartWith("Kiệt");
        assertThat(normalize("CIPUTRA 83B LÝ THƯỜNG KIỆT", LANG).normalizedDetailAddress())
                .isEqualTo("Số 83B, Lý Thường Kiệt, Ciputra");
        assertThat(normalize("LÝ THƯỜNG KIỆT 12", HOAN_KIEM).normalizedDetailAddress())
                .doesNotContain("Kiệt 12");
    }

    @Test
    void numberedKietAtSegmentStartStaysAlley() {
        assertThat(normalize("KIỆT 5 HÙNG VƯƠNG", LANG).normalizedDetailAddress())
                .isEqualTo("Kiệt 5, Hùng Vương");
        assertThat(normalize("kiệt 12 đường trần phú", SAI_GON).normalizedDetailAddress())
                .isEqualTo("Kiệt 12, Đường Trần Phú");
        assertThat(normalize("SỐ 5 KIỆT 3 HÙNG VƯƠNG", LANG).normalizedDetailAddress())
                .isEqualTo("Số 5, Kiệt 3, Hùng Vương");
    }

    private static java.util.List<String> tokenTexts(String raw) {
        return tokenizer.tokenize(preprocessor.process(raw)).stream().map(Token::text).toList();
    }
}
