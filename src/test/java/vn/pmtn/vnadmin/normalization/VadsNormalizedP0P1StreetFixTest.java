package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.BACH_MAI;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.DAI_THANH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.TU_LIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.VAN_MIEU;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/** NORMALIZED P0/P1: admin tails after streets, delivery cues, leftover CŨ/X./P., truncated street names. */
class VadsNormalizedP0P1StreetFixTest {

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
    void trailingDistrictAfterStreetIsStrippedEvenWhenWardDiffers() {
        NormalizationResult r = normalize("SN 40 NGÕ 80 LÊ TRỌNG TẤN THANH XUÂN HN", BACH_MAI);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 40, Ngõ 80, Lê Trọng Tấn");
    }

    @Test
    void dashSeparatedDistrictAndWardTailsAreStripped() {
        NormalizationResult r = normalize("SỐ 6 NGÕ 221 PHÙNG KHOANG - ĐẠI MỖ - NAM TỪ LIÊM", TU_LIEM);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 6, Ngõ 221, Phùng Khoang");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Đại Mỗ").doesNotContain("Nam Từ Liêm");
    }

    @Test
    void trailingDistrictAbbreviationAfterStreetIsStripped() {
        NormalizationResult r = normalize("SN 25B HÀN THUYÊN HBT HN", BACH_MAI);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 25B, Hàn Thuyên");
        assertThat(r.normalizedDetailAddress()).doesNotContain("HBT").doesNotContain("HN");
    }

    @Test
    void streetNamedAfterAdminUnitStaysIntact() {
        assertThat(normalize("SỐ 7 LÝ THÁI TỔ, HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 7, Lý Thái Tổ");
        assertThat(normalize("SỐ 25 PHỐ HUẾ", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 25, Phố Huế");
        assertThat(normalize("10 NGÕ 1 P. BÙI HUY BÍCH", LANG).normalizedDetailAddress())
                .contains("Bùi Huy Bích");
        assertThat(normalize("SỐ 4 NGÕ 106 CẦU GIẤY", LANG).normalizedDetailAddress())
                .isEqualTo("Số 4, Ngõ 106, Cầu Giấy");
        NormalizationResult twoStreets = normalize("NHÀ SỐ 60 LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO", HOAN_KIEM);
        assertThat(twoStreets.normalizedDetailAddress()).contains("Lý Thường Kiệt").contains("Trần Hưng Đạo");
        assertThat(normalize("30 ĐOÀN THỊ ĐIỂM", VAN_MIEU).normalizedDetailAddress())
                .isEqualTo("Số 30, Đoàn Thị Điểm");
    }

    @Test
    void deliveryCueAfterCompleteCoreIsDropped() {
        NormalizationResult gan = normalize("SN 115 Ô ĐÔNG LẦM, GẦN BV ĐỨC PHÚC", VAN_MIEU);
        assertThat(gan.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(gan.normalizedDetailAddress()).isEqualTo("Số 115, Ô Đông Lầm");
        assertThat(gan.normalizedDetailAddress()).doesNotContainIgnoringCase("gần");

        NormalizationResult gui = normalize("65 TRỊNH CÔNG SƠN - GỬI CỔNG BẢO VỆ", BACH_MAI);
        assertThat(gui.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(gui.normalizedDetailAddress()).isEqualTo("Số 65, Trịnh Công Sơn");
        assertThat(gui.normalizedDetailAddress()).doesNotContainIgnoringCase("gửi");

        NormalizationResult doiDien = normalize("HẺM 268/100/8 NGỌC THUỴ, ĐỐI DIỆN SỐ 43", BACH_MAI);
        assertThat(doiDien.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(doiDien.normalizedDetailAddress()).contains("Hẻm 268/100/8");
        assertThat(doiDien.normalizedDetailAddress()).doesNotContainIgnoringCase("đối diện");
    }

    @Test
    void deliveryCueAloneStaysUnresolved() {
        assertThat(normalize("Đối diện chợ Đồng Xuân", HOAN_KIEM).status())
                .isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(normalize("GẦN CHỢ PHƯỚC SƠN", LANG).status())
                .isEqualTo(NormalizationStatus.UNRESOLVED);
        NormalizationResult leadingGan = normalize("GẦN VĂN MIẾU, SỐ 10 QUỐC TỬ GIÁM", VAN_MIEU);
        assertThat(leadingGan.normalizedDetailAddress()).containsIgnoringCase("Văn Miếu");
    }

    @Test
    void leftoverCuAfterAdminStripIsDropped() {
        NormalizationResult r = normalize("XÓM MÍT, XÃ CỔ LOA - CŨ, THÔN CỔ LOA", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Xóm Mít").contains("Thôn Cổ Loa");
        assertThat(r.normalizedDetailAddress()).doesNotContainIgnoringCase("cũ");
    }

    @Test
    void abbreviatedXaPrefixIsDroppedWhenNameIsAdministrative() {
        NormalizationResult r = normalize("THÔN TÂN LUẬN, X.PHÌ MÔ, H.LẠNG GIANG", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Thôn Tân Luận");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Phì Mô").doesNotContain("X.");
    }

    @Test
    void unaccentedCuInChungCuAndHospitalNameIsKept() {
        NormalizationResult chungCu = normalize("P1101 CHUNG CU SCITECH - NGÕ 304 HỒ TÙNG MẬU", TU_LIEM);
        assertThat(chungCu.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(chungCu.normalizedDetailAddress()).contains("Chung cư Scitech");
        assertThat(chungCu.normalizedDetailAddress()).doesNotContain("Toà Chung,");

        NormalizationResult hospital = normalize("BV HỮU NGHỊ VIÊT NAM CU BA 37 HAI BÀ TRƯNG", BACH_MAI);
        assertThat(hospital.normalizedDetailAddress()).containsIgnoringCase("Cu Ba");
    }

    @Test
    void accentedCuInsideOrganizationNameIsKept() {
        NormalizationResult r = normalize("NHÀ VĂN HOÁ CŨ THÔN ĐÀI BI", LANG);
        assertThat(r.normalizedDetailAddress()).containsIgnoringCase("Cũ");
        assertThat(r.normalizedDetailAddress()).contains("Đài Bi");
    }

    @Test
    void towerLetterHDotIsNotDroppedAsHuyen() {
        NormalizationResult r = normalize("PHÒNG 508 TÒA H. BỆNH VIỆN PHỤ SẢN TRUNG ƯƠNG", HOAN_KIEM);
        assertThat(r.normalizedDetailAddress()).contains("508");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Toà Toà");
        assertThat(r.warnings()).noneMatch(w -> "H. BỆNH VIỆN PHỤ SẢN".equals(w.text()));
    }

    @Test
    void realHamletNameCoLoaIsKept() {
        NormalizationResult r = normalize("THÔN CỔ LOA", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Thôn Cổ Loa");
    }

    @Test
    void streetNamedAfterProvinceIsKeptAfterDistrictTailStrip() {
        NormalizationResult r = normalize("SỐ 6 NGÕ 6/2 VĨNH PHÚC - BA ĐÌNH", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Vĩnh Phúc");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Ba Đình");
    }

    @Test
    void dashTailVinhPhucAfterStreetIsKept() {
        NormalizationResult r = normalize("54 NGÕ 6 ĐỘI NHÂN - VĨNH PHÚC", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Đội Nhân").contains("Vĩnh Phúc");
    }

    @Test
    void organizationNameEndingWithHoChiMinhIsKept() {
        NormalizationResult r = normalize(
                "P101 B3 TT HỌC VIỆN CHÍNH TRỊ QUỐC GIA HỒ CHÍ MINH - ĐỐI DIỆN 135 NGUYỄN PHONG SẮC", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Hồ Chí Minh");
        assertThat(r.normalizedDetailAddress()).doesNotContainIgnoringCase("đối diện");
    }

    @Test
    void leftoverDashAfterAbbreviationStripIsRemoved() {
        NormalizationResult r = normalize("P303- TÒA A1- CC RUBY CITY3- PHÚC LỢI- LB", LANG);
        assertThat(r.normalizedDetailAddress()).doesNotEndWith("-");
        assertThat(r.normalizedDetailAddress()).doesNotContain("LB");
    }

    @Test
    void numberedStreetStillDropsTrailingProvince() {
        NormalizationResult r = normalize("SỐ 10 ĐƯỜNG 19 HÀ NỘI", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Hà Nội");
    }

    @Test
    void schoolAddressStillDropsTrailingProvince() {
        NormalizationResult r = normalize("TRƯỜNG THCS ĐOÀN THỊ ĐIỂM NGÕ 64 LƯU HỮU PHƯỚC HÀ NỘI", TU_LIEM);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Hà Nội");
        assertThat(r.normalizedDetailAddress()).contains("Đoàn Thị Điểm");
    }

    @Test
    void truongChinhStreetStillDropsTrailingProvince() {
        NormalizationResult r = normalize("SN 5 NGÁCH 354/77 TRƯỜNG CHINH HÀ NỘI", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Trường Chinh");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Hà Nội");
    }

    @Test
    void hyphenatedLyThaiToIsNotSplitIntoResidentialGroup() {
        NormalizationResult r = normalize("25 LÝ THÁI TỔ- HOÀN KIẾM - HÀ NỘI", HOAN_KIEM);
        assertThat(r.normalizedDetailAddress()).contains("Lý Thái Tổ");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Tổ Hoàn Kiếm");
    }

    @Test
    void streetNameTaThanhOaiIsNotTruncated() {
        NormalizationResult r = normalize("NGÕ 12 TẢ THANH OAI, XÃ ĐẠI THANH", DAI_THANH);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Ngõ 12, Tả Thanh Oai");
    }

    @Test
    void streetNamePhamTuanTaiKeepsTai() {
        NormalizationResult r = normalize("SỐ 10 NGÕ 39 PHẠM TUẤN TÀI", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 10, Ngõ 39, Phạm Tuấn Tài");
    }

    @Test
    void phoRoiSocIsNotSplitByHamletKeywordSoc() {
        NormalizationResult r = normalize("PHỐ ROI SÓC. PHÙ CHẨN", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Roi Sóc");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Phố Roi,");
    }
}
