package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.AN_KHANH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.DAI_THANH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HAC_THANH;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.HOAN_KIEM;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.SAI_GON;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.TAN_SON_HOA;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.THANH_XUAN;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class VadsAddressNormalizerTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail, SelectedAdministrativeUnit selected) {
        return normalizer.normalize(detail, detail + ", " + selected.wardFullName() + ", " + selected.provinceFullName(),
                selected);
    }

    private static List<ComponentType> types(NormalizationResult r) {
        return r.components().stream().map(RecognizedComponent::type).toList();
    }

    private static List<WarningCode> codes(NormalizationResult r) {
        return r.warnings().stream().map(VadsWarning::code).toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "số 12 ngách 34 ngõ 95 Nguyễn Trãi",
            "Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi",
            "số 12 ,ngách 34, ngõ 95  Nguyễn Trãi",
            "SỐ 12 NGÁCH 34 NGÕ 95 NGUYỄN TRÃI"
    })
    void segmentsWithOrWithoutCommas(String detail) {
        NormalizationResult r = normalize(detail, LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi");
        assertThat(r.normalizedAddress())
                .isEqualTo("Số 12, Ngách 34, Ngõ 95, Nguyễn Trãi, Phường Láng, Thành phố Hà Nội");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(codes(r)).contains(WarningCode.STREET_UNVERIFIED).doesNotContain(WarningCode.FULL_ADDRESS_MISMATCH);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "số nhà 12 Nguyễn Trãi",
            "nhà số 12 Nguyễn Trãi",
            "SN 12 Nguyễn Trãi",
            "số 12 Nguyễn Trãi"
    })
    void houseNumberCanonicalLabelIsSo(String detail) {
        NormalizationResult r = normalize(detail, LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Nguyễn Trãi");
    }

    @Test
    void unaccentedInputUsesFoldedKeywords() {
        NormalizationResult r = normalize("so 12 ngach 34 ngo 95 nguyen trai", LANG);

        assertThat(types(r)).containsExactly(ComponentType.HOUSE_NUMBER, ComponentType.LANE, ComponentType.ALLEY,
                ComponentType.STREET);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Ngách 34, Ngõ 95, Nguyen Trai");
    }

    @Test
    void gluedApartmentCodeAndInferredBuilding() {
        NormalizationResult r = normalize("P2515A Gemek 2 KĐT Nam An Khánh", AN_KHANH);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(codes(r)).contains(WarningCode.BUILDING_UNVERIFIED);
        RecognizedComponent unit = r.components().get(0);
        assertThat(unit.source()).isEqualTo(ComponentSource.ABBREVIATION);
        assertThat(unit.raw()).isEqualTo("P2515A");
        assertThat(unit.rawStart()).isZero();
        assertThat(unit.rawEnd()).isEqualTo(6);
    }

    @Test
    void roomInCollectiveHousing() {
        NormalizationResult r = normalize("phòng 302 nhà B3 khu tập thể Thành Công", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Phòng 302, Nhà B3, Khu tập thể Thành Công");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.mentions()).isEmpty();
    }

    @Test
    void textWithoutAnchorsIsKeptVerbatim() {
        NormalizationResult r = normalize("nhà bà Tư bán nước", LANG);

        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("nhà bà Tư bán nước");
        assertThat(r.unresolved()).singleElement()
                .satisfies(u -> assertThat(u.reason()).isEqualTo(WarningCode.COMPONENT_TYPE_UNRESOLVED));
    }

    @Test
    void landmarkKeywordAtSegmentStart() {
        NormalizationResult r = normalize("cạnh cây xăng cũ", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Cạnh cây xăng cũ");
        assertThat(r.components()).singleElement()
                .satisfies(c -> assertThat(c.type()).isEqualTo(ComponentType.LANDMARK));
    }

    @Test
    void legacyAdministrativeUnitsAreRemovedAndReported() {
        NormalizationResult r = normalize("Số 5 Ngõ 10 Láng Hạ, Phường Láng Hạ, Quận Đống Đa, Hà Nội", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 5, Ngõ 10, Láng Hạ");
        assertThat(r.normalizedAddress()).endsWith("Ngõ 10, Láng Hạ, Phường Láng, Thành phố Hà Nội");
        assertThat(codes(r)).contains(WarningCode.LEGACY_ADMIN_DETECTED, WarningCode.REDUNDANT_ADMIN_REMOVED);
        assertThat(r.conversionStatus()).isEqualTo(NormalizationResult.CONVERTED_BY_WARD_CODE);
        assertThat(r.legacyAddress()).isEqualTo("Phường Láng Hạ, Quận Đống Đa");
    }

    @Test
    void legacyHoChiMinhAddress() {
        NormalizationResult r = normalize("12 Lê Lợi, Phường Bến Nghé, Quận 1, TP.HCM", SAI_GON);

        assertThat(r.normalizedAddress())
                .isEqualTo("Số 12, Lê Lợi, Phường Sài Gòn, Thành phố Hồ Chí Minh");
        assertThat(r.legacyAddress()).isEqualTo("Phường Bến Nghé, Quận 1");
    }

    @Test
    void conflictingProvinceIsRemovedWithWarning() {
        NormalizationResult r = normalize("12 Lê Lợi, TP HCM", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Lê Lợi");
        assertThat(codes(r)).contains(WarningCode.ADMIN_INPUT_CONFLICT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.selected().wardCode()).isEqualTo("00199");
    }

    @Test
    void streetNamedAfterProvinceIsKept() {
        NormalizationResult r = normalize("123 Đường Hà Nội", SAI_GON);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 123, Đường Hà Nội");
        assertThat(r.mentions()).isEmpty();
    }

    @Test
    void roomAbbreviationInsideBuilding() {
        NormalizationResult r = normalize("Tầng 5 P.302 Toà A", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Phòng 302, Tầng 5, Toà A");
        assertThat(r.mentions()).isEmpty();
    }

    @Test
    void ambiguousAbbreviationIsNotExpanded() {
        NormalizationResult r = normalize("Ng. Nguyễn Trãi số 5", LANG);

        assertThat(codes(r)).contains(WarningCode.ABBREVIATION_AMBIGUOUS);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.normalizedDetailAddress()).contains("Ng. Nguyễn Trãi");
    }

    @Test
    void componentsAreReordered() {
        NormalizationResult r = normalize("Đường Nguyễn Trãi, số 12", LANG);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Đường Nguyễn Trãi");
    }

    @Test
    void slashHouseNumberIsKeptVerbatim() {
        NormalizationResult r = normalize("192/12/223 Lê Lợi", SAI_GON);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 192/12/223, Lê Lợi");
        assertThat(codes(r)).contains(WarningCode.SLASH_STRUCTURE_UNRESOLVED);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void slashAlleyKeepsValueAndMarksStructureUnresolved() {
        NormalizationResult r = normalize("Ngõ 84/24", LANG);
        assertThat(r.components()).hasSize(1);
        RecognizedComponent alley = r.components().get(0);
        assertThat(alley.type()).isEqualTo(ComponentType.ALLEY);
        assertThat(alley.value()).isEqualTo("84/24");
        assertThat(alley.structureStatus()).isEqualTo(StructureStatus.UNRESOLVED);
        assertThat(codes(r)).contains(WarningCode.SLASH_STRUCTURE_UNRESOLVED);
    }

    @Test
    void slashHouseNumberWithStreetKeepsWholeValue() {
        NormalizationResult r = normalize("30/83/4 Đường An Phú Đông 12", LANG);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
                .map(RecognizedComponent::value)).containsExactly("30/83/4");
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.HOUSE_NUMBER)
                .map(RecognizedComponent::structureStatus)).containsExactly(StructureStatus.UNRESOLVED);
    }

    @Test
    void bisSuffixKeepsCase() {
        assertThat(normalize("20bis nguyễn trãi", SAI_GON).normalizedDetailAddress())
                .isEqualTo("Số 20Bis, Nguyễn Trãi");
    }

    @Test
    void gluedVillaCodeKeepsPrefix() {
        assertThat(normalize("BT4-12 KĐT Văn Phú", LANG).normalizedDetailAddress())
                .isEqualTo("Biệt thự BT4-12, Khu đô thị Văn Phú");
    }

    @Test
    void snAbbreviationIsHouseNumber() {
        assertThat(normalize("SN 20 đường Lê Phụng Hiểu", LANG).normalizedDetailAddress())
                .isEqualTo("Số 20, Đường Lê Phụng Hiểu");
    }

    @Test
    void gluedProvincialRoad() {
        assertThat(normalize("P1604 chung cư Trust City ĐT379", AN_KHANH).normalizedDetailAddress())
                .isEqualTo("Căn hộ 1604, Chung cư Trust City, Đường tỉnh 379");
    }

    @Test
    void medicalAbbreviationsBecomeOrganizations() {
        assertThat(normalize("Pk bs thùy", LANG).normalizedDetailAddress()).isEqualTo("Phòng khám Bs Thùy");
        assertThat(normalize("BVĐK Ba Vì", LANG).normalizedDetailAddress()).isEqualTo("Bệnh viện đa khoa Ba Vì");
        assertThat(normalize("TTYT Sông Lô", LANG).normalizedDetailAddress()).isEqualTo("Trung tâm y tế Sông Lô");
        assertThat(normalize("Bs Hương", LANG).normalizedDetailAddress()).isEqualTo("Bác sĩ Hương");
    }

    @Test
    void dayIsBlockNotStreet() {
        // BLOCK (dãy) đứng trước HOUSE_NUMBER.
        assertThat(normalize("Số 5 dãy 16b3 làng việt kiều châu âu", LANG).normalizedDetailAddress())
                .isEqualTo("Dãy 16B3, Số 5, Làng Việt Kiều Châu Âu");
    }

    @Test
    void houseNumberBeforeTownhouseAndUrbanArea() {
        // Product order: Số → loại hình (Liền kề) → KĐT.
        assertThat(normalize("Liền kề LK1, Số 33, KĐT Đại Thanh", LANG).normalizedDetailAddress())
                .isEqualTo("Số 33, Liền kề LK1, Khu đô thị Đại Thanh");
        assertThat(normalize("LK 23-26 KĐT Văn Khê", LANG).normalizedDetailAddress())
                .isEqualTo("Liền kề 23-26, Khu đô thị Văn Khê");
    }

    @Test
    void lienKeStaysWithHouseNumber() {
        assertThat(normalize("Số 25D liền kề, ngách 53, ngõ 54, đường Ngọc Hồi", LANG).normalizedDetailAddress())
                .isEqualTo("Số 25D Liền Kề, Ngách 53, Ngõ 54, Đường Ngọc Hồi");
    }

    @Test
    void ttBuildingCodeAndAreaName() {
        NormalizationResult r = normalize("27 TT 02 TÂY NAM LINH ĐÀM", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("TT 02, Tây Nam Linh Đàm, Số 27");
        assertThat(r.normalizedAddress())
                .isEqualTo("TT 02, Tây Nam Linh Đàm, Số 27, Phường Láng, Thành phố Hà Nội");
    }

    @Test
    void buildingCodePlusUrbanAreaName() {
        assertThat(normalize("L4 CIPUTRA", LANG).normalizedDetailAddress()).isEqualTo("Toà L4, Ciputra");
        assertThat(normalize("I1 VINHOME SMART CITY", LANG).normalizedDetailAddress())
                .isEqualTo("Toà I1, Vinhome Smart City");
        assertThat(normalize("HH1A LINH ĐÀM", LANG).normalizedDetailAddress()).isEqualTo("Toà HH1A, Linh Đàm");
        assertThat(normalize("K6 VIỆT HƯNG", LANG).normalizedDetailAddress()).isEqualTo("Toà K6, Việt Hưng");
        assertThat(normalize("B01 SPLENDORA", LANG).normalizedDetailAddress()).isEqualTo("Toà B01, Splendora");
    }

    @Test
    void buildingCodeAfterUnitOrVilla() {
        assertThat(normalize("CĂN 34 TẦNG 34 HH1A LINH ĐÀM", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 34, Tầng 34, Toà HH1A, Linh Đàm");
        assertThat(normalize("P426, K6 VIỆT HƯNG", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 426, Toà K6, Việt Hưng");
        // Product order: loại hình (Biệt thự) trước Toà.
        assertThat(normalize("BT1 B01 SPLENDORA", LANG).normalizedDetailAddress())
                .isEqualTo("Biệt thự BT1, Toà B01, Splendora");
    }

    @Test
    void trailingBareLegacyWardIsStripped() {
        NormalizationResult r = normalize("178 TỔ 3 ĐA SỸ", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 178, Tổ 3, Đa Sỹ");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
    }

    @Test
    void urbanBrandAfterTowerAndLeadingBrand() {
        assertThat(normalize("TÒA A2, VINHOMES GARDENIA", LANG).normalizedDetailAddress())
                .isEqualTo("Toà A2, Vinhomes Gardenia");
        assertThat(normalize("P812 VINHOMES TIMES CITY 54A NGUYỄN CHÍ THANH", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 812, Vinhomes Times City, Số 54A, Nguyễn Chí Thanh");
        // Typo thiếu S + brand sau số nhà (không nuốt thành Đường).
        assertThat(normalize("SN 22 VINHOME RIVERSIDE", LANG).normalizedDetailAddress())
                .isEqualTo("Số 22, Vinhome Riverside");
        assertThat(normalize("2615A VINHOME SMART CITY", LANG).normalizedDetailAddress())
                .isEqualTo("Số 2615A, Vinhome Smart City");
        // Proper-noun KĐT / toà: exact multi-token brand, ít đụng street thường.
        assertThat(normalize("AN BÌNH CITY", LANG).normalizedDetailAddress())
                .isEqualTo("An Bình City");
        assertThat(normalize("CIPUTRA 83B LÝ THƯỜNG KIỆT", LANG).normalizedDetailAddress())
                .isEqualTo("Số 83B, Lý Thường Kiệt, Ciputra");
        assertThat(normalize("P1216, PARK 11 TIME CITY", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 1216, Toà Park 11, Time City");
        // Typo/abbr CITY → CTY
        assertThat(normalize("P3105 PARK 12 TIME CTY", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 3105, Toà Park 12, Time City");
    }

    @Test
    void orgTypoAndTtCollectiveHousing() {
        assertThat(normalize("TRƯỜNG MẦN NON AIC, NGÕ 165 CẦU GIẤY", LANG).normalizedDetailAddress())
                .isEqualTo("Trường mầm non Aic, Ngõ 165, Cầu Giấy");
        assertThat(normalize("TT Nguyễn Ái Quốc", LANG).normalizedDetailAddress())
                .isEqualTo("Khu tập thể Nguyễn Ái Quốc");
    }

    @Test
    void khoaIsHospitalDepartmentOrganization() {
        // FLOOR order trước ORGANIZATION.
        assertThat(normalize("KHOA TAI MŨI HỌNG TẦNG 2 ĐƯỜNG VÕ NGUYÊN GIÁP", LANG).normalizedDetailAddress())
                .isEqualTo("Tầng 2, Khoa Tai Mũi Họng, Đường Võ Nguyên Giáp");
        // Longer "nha khoa" still wins over bare "khoa".
        assertThat(normalize("Nha khoa Hải Đăng", LANG).normalizedDetailAddress())
                .isEqualTo("Nha khoa Hải Đăng");
    }

    @Test
    void gluedPIsRoomInMedicalContextOtherwiseApartment() {
        // Chung cư: P dính → Căn hộ.
        assertThat(normalize("P2515A Gemek 2", AN_KHANH).normalizedDetailAddress())
                .isEqualTo("Căn hộ 2515A, Toà Gemek 2");
        // Bệnh viện / khoa: P dính → Phòng (không ai gọi Căn hộ).
        assertThat(normalize("P308 KHOA NỘI TỔNG HỢP 2 TẦNG 3", LANG).normalizedDetailAddress())
                .isEqualTo("Phòng 308, Tầng 3, Khoa Nội Tổng Hợp 2");
        assertThat(normalize("P101 BVĐK Ba Vì", LANG).normalizedDetailAddress())
                .isEqualTo("Phòng 101, Bệnh viện đa khoa Ba Vì");
        // P. tách vẫn là Phòng kể cả ngoài ngữ cảnh y tế.
        assertThat(normalize("P.302, Toà A", LANG).normalizedDetailAddress())
                .isEqualTo("Phòng 302, Toà A");
    }

    @Test
    void subdivisionUnitAndUrbanBrand() {
        NormalizationResult r = normalize("ANH ĐAO 9-03 VINHOMES TIMES CITY", LANG);
        // Input thiếu dấu (ĐAO); không tự suy diễn thành Đào.
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn 9-03, Phân khu Anh Đao, Vinhomes Times City");
        assertThat(types(r)).containsExactly(ComponentType.UNIT, ComponentType.SUBDIVISION, ComponentType.URBAN_AREA);
        assertThat(r.components().get(1).label()).isEqualTo("Phân khu");
        assertThat(r.components().get(1).value()).isEqualTo("Anh Đao");
    }

    @Test
    void khuCnIsIndustrialZone() {
        assertThat(normalize("Lô C7, KHU CN THĂNG LONG", LANG).normalizedDetailAddress())
                .isEqualTo("Lô C7, Khu công nghiệp Thăng Long");
    }

    @Test
    void parentheticalDistanceNoiseIsStrippedButAccessGoesToSideContent() {
        NormalizationResult r = normalize(
                "CĂN HỘ 302 KHU ĐÔ THỊ TROST CITY HƯNG YÊN ( CÁCH VINHOME OCEPAK 5KM)", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 302, Khu đô thị Trost City Hưng Yên");
        assertThat(codes(r)).contains(WarningCode.NON_ADDRESS_CONTENT);
        assertThat(r.removedContent()).isNotEmpty();
        assertThat(r.unresolved()).isEmpty();
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.warnings()).filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .allMatch(w -> !w.blocksNormalized());

        NormalizationResult access = normalize("SN 14 NGÕ 108/5/9 NGHI TÀM ( ĐỐI DIỆN SN 55)", LANG);
        assertThat(codes(access)).contains(WarningCode.NON_ADDRESS_CONTENT);
        assertThat(access.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(access.warnings()).filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .allMatch(w -> !w.blocksNormalized());
        assertThat(access.normalizedDetailAddress()).doesNotContainIgnoringCase("đối diện");
        assertThat(access.sideContents()).isNotEmpty();
        assertThat(access.sideContents().get(0).text()).containsIgnoringCase("đối diện");
        assertThat(access.sideContents().get(0).text()).contains("55");
    }

    @Test
    void sameNonAddressContentInDetailAndFullIsWarnedOnce() {
        NormalizationResult access = normalize(
                "NHÀ CÔNG VỤ SƯ ĐOÀN 372 38B NGUYỄN DỮ (VÀO CỔNG RẺ TRÁI CHẠY VÀO TÒA CC MÀU XANH SAU SÂN PIC)",
                LANG);
        assertThat(access.warnings())
                .filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .singleElement()
                .satisfies(w -> {
                    assertThat(w.field()).isEqualTo("detailAddress");
                    assertThat(w.text()).containsIgnoringCase("VÀO CỔNG");
                });

        NormalizationResult note = normalize("SỐ 1 PHỐ MAI DỊCH ( CỬA HOA TƯƠI KIM ANH)", LANG);
        assertThat(note.warnings())
                .filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .singleElement()
                .extracting(VadsWarning::field)
                .isEqualTo("detailAddress");

        NormalizationResult noise = normalize("Số 20 - ĐẾN LIÊN HỆ HC ĐIỀU DƯỠNG", LANG);
        assertThat(noise.warnings())
                .filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .singleElement()
                .extracting(VadsWarning::field)
                .isEqualTo("detailAddress");
    }

    @Test
    void nonAddressContentOnlyInFullAddressIsStillWarned() {
        NormalizationResult r = normalizer.normalize(
                "Số 12 Ngõ 5",
                "Số 12 Ngõ 5 (GỌI TRƯỚC KHI ĐẾN), Phường Láng, Thành phố Hà Nội",
                LANG);
        assertThat(r.warnings())
                .filteredOn(w -> w.code() == WarningCode.NON_ADDRESS_CONTENT)
                .singleElement()
                .satisfies(w -> {
                    assertThat(w.field()).isEqualTo("fullAddress");
                    assertThat(w.text()).containsIgnoringCase("GỌI TRƯỚC");
                });
    }

    @Test
    void keywordTowerCodeThenUrbanAreaName() {
        assertThat(normalize("TÒA P3, VINHOMES OCEAN PARK 1", LANG).normalizedDetailAddress())
                .isEqualTo("Toà P3, Vinhomes Ocean Park 1");
        assertThat(normalize("Toà S106, SMAT CITY", LANG).normalizedDetailAddress())
                .isEqualTo("Toà S106, Smat City");
    }

    @Test
    void hanoiOldQuarterStreetsUsePhoLabel() {
        assertThat(normalize("Số 85A Hàng Lược", LANG).normalizedDetailAddress())
                .isEqualTo("Số 85A, Phố Hàng Lược");
        assertThat(normalize("SỐ 29 HÀNG BÈ", LANG).normalizedDetailAddress())
                .isEqualTo("Số 29, Phố Hàng Bè");
        assertThat(normalize("đường Hàng Bạc", LANG).normalizedDetailAddress())
                .isEqualTo("Phố Hàng Bạc");
        // Outside the dictionary the street type is unknown: name kept, no guessed label.
        assertThat(normalize("Số 12 Nguyễn Trãi", LANG).normalizedDetailAddress())
                .isEqualTo("Số 12, Nguyễn Trãi");
    }

    @Test
    void bareLegacyWardSegmentIsRemoved() {
        NormalizationResult r = normalize("40 NGÕ 28 HƯƠNG VIÊN ,ĐỒNG NHÂN ,HÀ NỘI", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 40, Ngõ 28, Hương Viên");
        assertThat(codes(r)).contains(WarningCode.LEGACY_ADMIN_DETECTED);
        assertThat(r.legacyAddress()).containsIgnoringCase("Đồng Nhân");
    }

    @Test
    void landmarkOnlyBlocksNormalized() {
        NormalizationResult r = normalize("gần chợ Bến Thành", SAI_GON);

        assertThat(r.normalizedDetailAddress()).isEqualTo("Gần chợ Bến Thành");
        assertThat(codes(r)).contains(WarningCode.LANDMARK_ONLY);
        assertThat(r.warnings().stream().filter(w -> w.code() == WarningCode.LANDMARK_ONLY))
                .allMatch(VadsWarning::blocksNormalized);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.components()).allMatch(c -> c.type() == ComponentType.LANDMARK);
    }

    @Test
    void landmarkOnlyRelativeAndJunctionAreUnresolved() {
        // Representative of eval LANDMARK_ONLY+NORMALIZED false positives — general rule, not per-address.
        for (String detail : List.of(
                "ĐÌNH PHÚ VINH",
                "NGÃ BA CAO XÁ",
                "GẦN CÂY XĂNG THẠCH BÌNH",
                "ĐỐI DIỆN TRẠM Y TẾ PHƯỜNG ĐÔNG NGẠC")) {
            NormalizationResult r = normalize(detail, LANG);
            assertThat(r.status()).as(detail).isEqualTo(NormalizationStatus.UNRESOLVED);
            assertThat(codes(r)).as(detail).contains(WarningCode.LANDMARK_ONLY);
            assertThat(r.components()).as(detail).isNotEmpty()
                    .allMatch(c -> c.type() == ComponentType.LANDMARK);
        }
    }

    @Test
    void detailWithOnlyAdministrativeUnits() {
        NormalizationResult r = normalize("Xã An Khánh, Hà Nội", AN_KHANH);

        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.normalizedDetailAddress()).isEmpty();
        assertThat(r.normalizedAddress()).isEqualTo("Xã An Khánh, Thành phố Hà Nội");
        assertThat(codes(r)).contains(WarningCode.DETAIL_ADDRESS_EMPTY, WarningCode.REDUNDANT_ADMIN_REMOVED);
    }

    @Test
    void fullAddressMismatchIsReported() {
        NormalizationResult r = normalizer.normalize("Số 12 Ngõ 5", "Số 12 Ngõ 6, Phường Láng, Thành phố Hà Nội", LANG);

        assertThat(codes(r)).contains(WarningCode.FULL_ADDRESS_MISMATCH);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 12, Ngõ 5");
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void conflictOnlyInFullAddressIsReported() {
        NormalizationResult r = normalizer.normalize("Số 12 Ngõ 5", "Số 12 Ngõ 5, Phường Láng, Thành phố Hồ Chí Minh",
                LANG);

        assertThat(r.warnings()).anySatisfy(w -> {
            assertThat(w.code()).isEqualTo(WarningCode.ADMIN_INPUT_CONFLICT);
            assertThat(w.field()).isEqualTo("fullAddress");
        });
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void apartmentTowerAndComplexOrderWithStreetAddress() {
        assertThat(normalize("P1707 CC IRIS GARDEN CT3 30 TRẦN HỮU DỰC", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 1707, Toà CT3, Chung cư Iris Garden, Số 30, Trần Hữu Dực");
        assertThat(normalize("B0811, TOÀ B, CC THĂNG LONG NO.1, 287 KHUẤT DUY TIẾN.", LANG)
                .normalizedDetailAddress())
                .isEqualTo("Căn hộ B0811, Toà B, Chung cư Thăng Long No. 1, Số 287, Khuất Duy Tiến");
    }

    @Test
    void kilometerMarkerIsNotATower() {
        // Unknown/unmapped "Xã Phúc Thọ" stays in the detail stream (INV-02); selected ward still comes from wardCode.
        NormalizationResult r = normalize("KM35 QL32 CỤM CN PHÚC THỌ, XÃ PHÚC THỌ HÀ NỘI", LANG);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Km 35, Quốc lộ 32, Cụm công nghiệp Phúc Thọ, XÃ PHÚC THỌ");
        assertThat(types(r)).contains(ComponentType.KILOMETER_MARKER, ComponentType.STREET,
                ComponentType.INDUSTRIAL_ZONE);
        assertThat(codes(r)).contains(WarningCode.ADMIN_MAPPING_UNRESOLVED);
        assertThat(normalize("KM 12 ĐẠI LỘ THĂNG LONG", LANG).normalizedDetailAddress())
                .isEqualTo("Km 12, Đại lộ Thăng Long");
    }

    @Test
    void numberedWardBeforeDistrictIsAdministrativeEvenInsideBuilding() {
        NormalizationResult r = normalize(
                "TÒA NHÀ B3 CC SÀI GÒN AIRPORT PALAZA SỐ 1 BẠCH ĐẰNG, P.2 TÂN BÌNH", TAN_SON_HOA);
        assertThat(r.normalizedDetailAddress())
                .isEqualTo("Toà nhà B3, Chung cư Sài Gòn Airport Palaza, Số 1, Bạch Đằng");
        assertThat(types(r)).doesNotContain(ComponentType.ROOM);
        assertThat(codes(r)).contains(WarningCode.LEGACY_ADMIN_DETECTED);
        // Still a room when no district follows.
        assertThat(normalize("P.302, Toà A", LANG).normalizedDetailAddress()).isEqualTo("Phòng 302, Toà A");
    }

    @Test
    void khuCodeIsSubAreaNotStreet() {
        assertThat(normalize("NHÀ SỐ 7, KHU E, THE MANOR NGUYỄN XIỂN", THANH_XUAN).normalizedDetailAddress())
                .isEqualTo("Số 7, Nguyễn Xiển, Khu E, The Manor");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "KHU CC NAM TRUNG YÊN|Khu chung cư Nam Trung Yên",
            "SỐ 12 KHU 67A TRƯƠNG ĐỊNH|Số 12, Khu 67A, Trương Định",
            "TÒA T1 KHU SUN NCORA|Toà T1, Khu Sun Ncora",
            "KHU ECO PARK|Khu Eco Park",
            "LÔ 10 KHU D TT NHẠC VIỆN|Lô 10, Khu tập thể Nhạc Viện, Khu D",
            "SỐ 9 TIỂU KHU THE MANSON|Số 9, Tiểu khu The Manson"
    })
    void khuOnlyTakesShortCodesAndKeepsTheAreaName(String row) {
        String[] parts = row.split("\\|");
        NormalizationResult r = normalize(parts[0], LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo(parts[1]);
        assertThat(r.unresolved()).isEmpty();
    }

    @Test
    void hamletNameKeepsOneWordTailButDropsTrailingDistrict() {
        assertThat(normalize("THÔN LAM SƠN", HAC_THANH).normalizedDetailAddress()).isEqualTo("Thôn Lam Sơn");
        assertThat(normalize("THÔN NGỌC PHÚC THỌ", LANG).normalizedDetailAddress()).isEqualTo("Thôn Ngọc");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "107 THANH HOÁ|Số 107, Thanh Hoá",
            "124 XÃ ĐÀN|Số 124, Xã Đàn",
            "SỐ 1 QUAN HOA|Số 1, Quan Hoa"
    })
    void adminLikeStreetNameAfterHouseNumberIsKept(String row) {
        String[] parts = row.split("\\|");
        NormalizationResult r = normalize(parts[0], HOAN_KIEM);
        assertThat(r.normalizedDetailAddress()).isEqualTo(parts[1]);
        assertThat(types(r)).contains(ComponentType.STREET);
    }

    @Test
    void apartmentNumberBeforeTowerCodeAndUrbanAreaNameKept() {
        assertThat(normalize("SỐ 1101 CT12 KĐT HỒNG HÀ TỨ HIỆP", LANG).normalizedDetailAddress())
                .isEqualTo("Căn hộ 1101, Toà CT12, Khu đô thị Hồng Hà Tứ Hiệp");
    }

    @Test
    void apartmentNumberBeforeToaKeywordIsUnit() {
        NormalizationResult r = normalize("1301 TÒA 101 USILK VĂN KHÊ", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 1301, Toà 101, Usilk Văn Khê");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Số 1301");
        assertThat(types(r)).contains(ComponentType.UNIT, ComponentType.BUILDING, ComponentType.URBAN_AREA);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.BUILDING).map(RecognizedComponent::value))
                .containsExactly("101");
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.URBAN_AREA).map(RecognizedComponent::value))
                .containsExactly("Usilk Văn Khê");
    }

    @Test
    void towerCodeClusterCt1AIsNotSplit() {
        NormalizationResult r = normalize(
                "NHÀ CT1 A, P 811, ĐƠN NGUYÊN 2 ĐÔ THỊ ĐỊNH CÔNG", LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain(", A");
        // Accept "Nhà CT1 A" or "Nhà CT1A" as one building cluster
        assertThat(r.components().stream()
                .filter(c -> c.type() == ComponentType.BUILDING)
                .map(c -> c.value().replace(" ", ""))
                .anyMatch(v -> v.equalsIgnoreCase("CT1A"))).isTrue();
        assertThat(types(r)).contains(ComponentType.ROOM, ComponentType.STAIRCASE);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Toà Đô Thị");
    }

    @Test
    void houseNumberWithVillaLotCodeIsSplit() {
        NormalizationResult r = normalize("SỐ 52BT4 KĐT VĂN QUÁN", LANG);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 52, Biệt thự BT4, Khu đô thị Văn Quán");
        assertThat(r.components().get(1).raw()).isEqualTo("BT4");
        assertThat(r.mentions()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SỐ 7 LÝ THÁI TỔ, HOÀN KIẾM|Số 7, Lý Thái Tổ",
            "SỐ 1 KHÂM THIÊN|Số 1, Khâm Thiên",
            "SỐ 3 LIỄU GIAI|Số 3, Liễu Giai",
            "SỐ 25 PHỐ HUẾ|Số 25, Phố Huế"
    })
    void streetNamedLikeLegacyWardIsNeverDropped(String row) {
        String[] parts = row.split("\\|");
        NormalizationResult r = normalize(parts[0], HOAN_KIEM);
        assertThat(r.normalizedDetailAddress()).isEqualTo(parts[1]);
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(types(r)).contains(ComponentType.STREET);
    }

    @Test
    void urbanAreaAbbreviationKeepsItsName() {
        assertThat(normalize("SỐ 33 LK1 KĐT ĐẠI THANH", LANG).normalizedDetailAddress())
                .isEqualTo("Số 33, Liền kề LK1, Khu đô thị Đại Thanh");
        // Same name as the selected ward must still stay with KĐT.
        assertThat(normalize("3224 CT10B KĐT ĐẠI THANH", DAI_THANH).normalizedDetailAddress())
                .isEqualTo("Căn hộ 3224, Toà CT10B, Khu đô thị Đại Thanh");
        assertThat(normalize("ĐƠN NGUYÊN 3 CT3 KHU ĐT MỚI TRUNG VĂN", LANG).normalizedDetailAddress())
                .isEqualTo("Đơn nguyên 3, Toà CT3, Khu đô thị Mới Trung Văn");
        assertThat(normalize("SN 13 DÃY 8 KHU ĐT PACKCITY", LANG).normalizedDetailAddress())
                .isEqualTo("Dãy 8, Khu đô thị Packcity, Số 13");
    }

    @Test
    void streetTypeComesFromProvinceDictionaryOnly() {
        assertThat(normalize("13 HÀNG VÔI", HOAN_KIEM).normalizedDetailAddress()).isEqualTo("Số 13, Hàng Vôi");
        assertThat(normalize("15 HÀNG KHOAI HOÀN KIẾM", HOAN_KIEM).normalizedDetailAddress())
                .isEqualTo("Số 15, Phố Hàng Khoai");
        // Old Quarter list is Hà Nội only.
        assertThat(normalize("04/23 HÀNG NAN P LAM SƠN THANH HÓA", HAC_THANH).normalizedDetailAddress())
                .isEqualTo("Số 04/23, Hàng Nan");
        assertThat(normalize("Số 5 Hàng Bè", SAI_GON).normalizedDetailAddress()).isEqualTo("Số 5, Hàng Bè");
    }

    @Test
    void bareHouseNumberIsNotFullyNormalized() {
        NormalizationResult r = normalize("123", LANG);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(codes(r)).contains(WarningCode.HOUSE_NUMBER_AMBIGUOUS);
    }

    @Test
    void floorAndFlatSuffixAreNotHouseNumbers() {
        NormalizationResult r = normalize(
                "TÒA NHÀ D, 02 P. ĐẶNG THAI MAI, BUILDING A DL'E ROI SOLEIL, 7 FLOOR, 708 FLAT",
                LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Số 7").doesNotContain("Số 708");
        assertThat(types(r)).contains(ComponentType.FLOOR, ComponentType.UNIT);
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.FLOOR).map(RecognizedComponent::value))
                .contains("7");
        assertThat(r.components().stream().filter(c -> c.type() == ComponentType.UNIT).map(RecognizedComponent::value))
                .contains("708");
    }

    @Test
    void prepositionTaiIsNotATowerName() {
        NormalizationResult r = normalize("P2412 TẠI TÒA T5 KHU ĐÔ THỊ VINHOMES TIMES CITY", LANG);
        assertThat(r.normalizedDetailAddress()).doesNotContain("Toà Tại");
        assertThat(r.normalizedDetailAddress()).contains("Căn hộ 2412").contains("Toà T5");
    }

    @Test
    void ambiguousBoundaryAfterApartment() {
        NormalizationResult r = normalize("căn hộ 1203 Gemek 2 Nguyễn Trãi", LANG);

        assertThat(codes(r)).contains(WarningCode.COMPONENT_BOUNDARY_AMBIGUOUS);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 1203, Gemek 2 Nguyễn Trãi");
    }

    @Test
    void bothToaSpellingsNormalizeToCanonicalToa() {
        assertThat(normalize("Tòa Gemek 2", LANG).normalizedDetailAddress()).isEqualTo("Toà Gemek 2");
        assertThat(normalize("Toà Gemek 2", LANG).normalizedDetailAddress()).isEqualTo("Toà Gemek 2");
        assertThat(normalize("Tòa nhà MJC Tower", LANG).normalizedDetailAddress()).isEqualTo("Toà nhà MJC Tower");
        assertThat(normalize("Toà nhà MJC Tower", LANG).normalizedDetailAddress()).isEqualTo("Toà nhà MJC Tower");
    }

    @Test
    void organizationTonePlacementUsesCanonicalSpelling() {
        assertThat(normalize("nhà văn hóa Thôn 3", LANG).normalizedDetailAddress()).startsWith("Nhà văn hoá");
        assertThat(normalize("nhà văn hoá Thôn 3", LANG).normalizedDetailAddress()).startsWith("Nhà văn hoá");
        assertThat(normalize("ủy ban nhân dân Mỹ Đình", LANG).normalizedDetailAddress())
                .startsWith("Uỷ ban nhân dân");
        assertThat(normalize("uỷ ban nhân dân Mỹ Đình", LANG).normalizedDetailAddress())
                .startsWith("Uỷ ban nhân dân");
    }
}
