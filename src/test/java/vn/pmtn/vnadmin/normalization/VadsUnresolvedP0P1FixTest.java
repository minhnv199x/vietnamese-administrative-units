package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.THANH_XUAN;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.VAN_MIEU;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.XUAN_HUONG;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.text.Token;
import vn.pmtn.vnadmin.normalization.text.VadsTextPreprocessor;
import vn.pmtn.vnadmin.normalization.text.VadsTokenizer;

/** UNRESOLVED P0/P1: notes, hamlet names, trailing hyphen, NGHÁCH, leftover places, false admin, fake towers. */
class VadsUnresolvedP0P1FixTest {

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
    void parentheticalNoteDoesNotBlockWhenCoreAddressIsComplete() {
        NormalizationResult shop = normalize("SỐ 1 PHỐ MAI DỊCH ( CỬA HOA TƯƠI KIM ANH)", LANG);
        assertThat(shop.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(shop.normalizedDetailAddress()).isEqualTo("Số 1, Phố Mai Dịch");
        assertThat(shop.normalizedDetailAddress()).doesNotContainIgnoringCase("hoa tươi");

        NormalizationResult landmark = normalize("XÓM 4 THÔN HẠ LÔI (GẦN TRƯỜNG C2 MÊ LINH)", LANG);
        assertThat(landmark.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(landmark.normalizedDetailAddress()).contains("Xóm 4").contains("Thôn Hạ Lôi");
        assertThat(landmark.normalizedDetailAddress()).doesNotContainIgnoringCase("trường");
    }

    @Test
    void parentheticalStillBlocksWhenCoreAddressIsIncomplete() {
        NormalizationResult onlyHouse = normalize("SỐ 20 (GỌI TRƯỚC KHI ĐẾN)", LANG);
        assertThat(onlyHouse.status()).isEqualTo(NormalizationStatus.UNRESOLVED);

        NormalizationResult empty = normalize("Phường Láng, Hà Nội", LANG);
        assertThat(empty.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void numberedHamletKeepsFollowingPlaceNameAsSeparateValue() {
        NormalizationResult thon = normalize("THÔN 7 NGỌC ĐƯỜNG", LANG);
        assertThat(thon.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(thon.normalizedDetailAddress()).contains("Thôn 7").contains("Ngọc Đường");
        assertThat(thon.unresolved()).isEmpty();

        NormalizationResult xom = normalize("SN 33 NGÕ NAM XÓM 3 VĂN GIÁP", LANG);
        assertThat(xom.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(xom.normalizedDetailAddress()).contains("Số 33").contains("Ngõ Nam")
                .contains("Xóm 3").contains("Văn Giáp");
        assertThat(xom.unresolved()).isEmpty();
    }

    @Test
    void namedHamletWithoutNumberStillKeepsAdminTailOut() {
        NormalizationResult r = normalize("THÔN ĐỒI ME", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Thôn Đồi Me");
    }

    @Test
    void trailingHyphenOnHouseAlleyAndFloorIsDropped() {
        assertThat(normalize("SỐ 19- NGÁCH 41- NGÕ 195 TRẦN CUNG", LANG).normalizedDetailAddress())
                .isEqualTo("Số 19, Ngách 41, Ngõ 195, Trần Cung");
        assertThat(normalize("SN 14- TẦNG 33- TOÀ B VINACONEX 2", LANG).normalizedDetailAddress())
                .isEqualTo("Tầng 33, Toà B Vinaconex 2, Số 14");
        assertThat(normalize("SN 10 NGÁCH 98-NGÕ 72- ĐƯỜNG TÔN THẤT TÙNG", LANG).status())
                .isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void spacedDashAndUnderscoreSplitComponents() {
        assertThat(tokenTexts("SỐ 14B - NGÕ 803 NGUYỄN VĂN LINH")).contains("-");
        assertThat(tokenizer.tokenize(preprocessor.process("SỐ 14B - NGÕ 803")).stream()
                .anyMatch(t -> t.separator() && "-".equals(t.text()))).isTrue();
        assertThat(normalize("SỐ 14B - NGÕ 803 NGUYỄN VĂN LINH", LANG).normalizedDetailAddress())
                .isEqualTo("Số 14B, Ngõ 803, Nguyễn Văn Linh");
        assertThat(normalize("TỔ 13 - ĐƯỜNG VÕ NGUYÊN GIÁP", LANG).normalizedDetailAddress())
                .isEqualTo("Đường Võ Nguyên Giáp, Tổ 13");
        assertThat(normalize("SỐ 1 NGÕ 4 HỒNG LIÊN _ THÔN TỰ NHIÊN", LANG).normalizedDetailAddress())
                .isEqualTo("Số 1, Ngõ 4, Hồng Liên, Thôn Tự Nhiên");
    }

    @Test
    void nghachTypoIsRecognizedAsLane() {
        NormalizationResult r = normalize("SN 42 NGHÁCH 15 NGÕ 32 AN DƯƠNG", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 42, Ngách 15, Ngõ 32, An Dương");
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.LANE && c.value().equals("15"));
    }

    @Test
    void leftoverPlaceAfterToIsKeptAndTrailingLegacyWardIsStripped() {
        NormalizationResult r = normalize("SỐ 8 TỔ 3 ĐA SỸ KIẾN HƯNG", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Số 8").contains("Tổ 3").contains("Đa Sỹ");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Kiến Hưng");
    }

    @Test
    void leftoverPlaceAfterLangIsKept() {
        NormalizationResult r = normalize("SỐ 15 NGÁCH 218/5 LÀNG SỦI PHÚ THỊ", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Làng Sủi").contains("Phú Thị");
    }

    @Test
    void provinceNameInsideStreetIsNotAConflict() {
        NormalizationResult r = normalize("82 NGỤY NHƯ KON TUM", THANH_XUAN);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 82, Ngụy Như Kon Tum");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void phoAbbreviationBeforeStreetNameIsNotAWard() {
        NormalizationResult r = normalize("P1706 CHUNG CƯ PANDORA, 53 P. TRIỀU KHÚC", THANH_XUAN);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Căn hộ 1706").contains("Pandora")
                .contains("Số 53").contains("Triều Khúc");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Khúc,");
    }

    @Test
    void quanHoaAfterAlleyIsStreetNotAdminConflict() {
        NormalizationResult r = normalize("NGÕ 21 QUAN HOA, NGÁCH 2 SN 3", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).contains("Ngõ 21").contains("Quan Hoa");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
    }

    @Test
    void apartmentCodeBesideNamedTowerIsUnit() {
        NormalizationResult r = normalize("B6-04 TOÀ B CC RIVERSIDE RESIDENCE, ĐƯỜNG NGUYỄN LƯƠNG BẰNG", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.UNIT && c.value().equalsIgnoreCase("B6-04"));
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.BUILDING
                && c.value().equalsIgnoreCase("B"));
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.DUPLICATE_COMPONENT);
    }

    @Test
    void thangCodeIsStaircaseNotSecondTower() {
        NormalizationResult r = normalize("P208, THANG T1, TOÀ D5, KĐT ĐẶNG XÁ", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.components()).anyMatch(c -> c.type() == ComponentType.STAIRCASE);
        assertThat(r.components()).filteredOn(c -> c.type() == ComponentType.BUILDING).hasSize(1);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Toà Thang");
    }

    @Test
    void toaChungCuIsOneBuilding() {
        NormalizationResult r = normalize("TÒA CHUNG CƯ CT4, CẦU THANG 5, ĐƠN NGUYÊN 3, PHÒNG 710", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.DUPLICATE_COMPONENT);
        assertThat(r.normalizedDetailAddress()).contains("CT4").contains("Cầu thang 5");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Toà Chung Cư");
    }

    @Test
    void currentWardNameWithDashIsNotSplit() {
        NormalizationResult detailOnly = normalize("30 ĐOÀN THỊ ĐIỂM", VAN_MIEU);
        assertThat(detailOnly.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(detailOnly.normalizedDetailAddress()).isEqualTo("Số 30, Đoàn Thị Điểm");
        assertThat(detailOnly.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
        assertThat(detailOnly.warnings()).noneMatch(w -> w.code() == WarningCode.FULL_ADDRESS_MISMATCH);

        NormalizationResult withWardInDetail = normalize(
                "SỐ 2 NGÁCH 99 NGÕ 88 TRẦN QUÝ CÁP, PHƯỜNG VĂN MIẾU - QUỐC TỬ GIÁM, HÀ NỘI", VAN_MIEU);
        assertThat(withWardInDetail.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(withWardInDetail.normalizedDetailAddress()).isEqualTo("Số 2, Ngách 99, Ngõ 88, Trần Quý Cáp");
        assertThat(withWardInDetail.normalizedDetailAddress()).doesNotContain("Quốc Tử Giám");
        assertThat(withWardInDetail.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);

        NormalizationResult daLat = normalize("12 ĐƯỜNG HOA HỒNG", XUAN_HUONG);
        assertThat(daLat.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(daLat.normalizedDetailAddress()).isEqualTo("Số 12, Đường Hoa Hồng");
        assertThat(daLat.warnings()).noneMatch(w -> w.code() == WarningCode.ADMIN_INPUT_CONFLICT);
        assertThat(daLat.warnings()).noneMatch(w -> w.code() == WarningCode.FULL_ADDRESS_MISMATCH);
    }

    @Test
    void keepCorrectCasesStayUnchanged() {
        assertThat(normalize("19 NGUYỄN QUANG BÍCH", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 19, Nguyễn Quang Bích");
        assertThat(normalize("Số 12-15 Nguyễn Trãi", LANG).normalizedDetailAddress())
                .isEqualTo("Số 12-15, Nguyễn Trãi");
        assertThat(normalize("Toà BT-1A", LANG).normalizedDetailAddress()).isEqualTo("Toà BT-1A");
        assertThat(normalize("BT14-15", LANG).normalizedDetailAddress()).isEqualTo("Biệt thự BT14-15");
        assertThat(normalize("SỐ9 NGÕ17-17/2 TẠ QUANG BỬU", LANG).normalizedDetailAddress())
                .isEqualTo("Số 9, Ngõ 17-17/2, Tạ Quang Bửu");
        NormalizationResult kiet = normalize("NHÀ SỐ 60 LÝ THƯỜNG KIỆT - TRẦN HƯNG ĐẠO", HOAN_KIEM);
        assertThat(kiet.normalizedDetailAddress()).contains("Lý Thường Kiệt").contains("Trần Hưng Đạo");
        assertThat(kiet.components()).noneMatch(c -> c.type() == ComponentType.ALLEY);
        assertThat(kiet.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(kiet.warnings()).noneMatch(w -> w.code() == WarningCode.LEGACY_ADMIN_DETECTED
                && w.text() != null && w.text().toUpperCase().contains("TRẦN HƯNG ĐẠO"));
        assertThat(normalize("KIỆT 5 HÙNG VƯƠNG", LANG).normalizedDetailAddress())
                .isEqualTo("Kiệt 5, Hùng Vương");
        assertThat(normalize("SỐ 7 LÝ THÁI TỔ, HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 7, Lý Thái Tổ");
        assertThat(normalize("B0811, TOÀ B, CC THĂNG LONG NO.1, 287 KHUẤT DUY TIẾN.", LANG)
                .normalizedDetailAddress())
                .isEqualTo("Căn hộ B0811, Toà B, Chung cư Thăng Long No. 1, Số 287, Khuất Duy Tiến");
        assertThat(normalize("Đối diện chợ Đồng Xuân", HOAN_KIEM).status())
                .isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    private static java.util.List<String> tokenTexts(String raw) {
        return tokenizer.tokenize(preprocessor.process(raw)).stream().map(Token::text).toList();
    }
}
