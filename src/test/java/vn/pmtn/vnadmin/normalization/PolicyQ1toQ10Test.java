package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class PolicyQ1toQ10Test {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", Phường Láng, Thành phố Hà Nội", LANG);
    }

    @Test
    void q10LienKeHudDoesNotCrash() {
        NormalizationResult r = normalize("182 LIỀN KỀ HUD TRẦU CAU, ĐƯỜNG LÝ ANH TÔNG");
        assertThat(r.normalizedDetailAddress()).contains("Số nhà 182");
        assertThat(r.normalizedDetailAddress()).containsIgnoringCase("Liền kề");
    }

    @Test
    void q1StripDenLienHe() {
        NormalizationResult r = normalize(
                "P308 KHOA NỘI TẦNG 3 NHÀ C BV GIAO THÔNG VẬN TẢI - ĐẾN LIÊN HỆ HC ĐIỀU DƯỠNG TRỰC");
        assertThat(r.normalizedDetailAddress()).doesNotContainIgnoringCase("Đến Liên Hệ");
        assertThat(r.warnings().stream().map(VadsWarning::code)).contains(WarningCode.NON_ADDRESS_CONTENT);
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
    }

    @Test
    void q2Bv500GiuongIsHospitalName() {
        assertThat(normalize("KHOA TMH TẦNG 2 BV 500 GIƯỜNG ĐƯỜNG VÕ NGUYÊN GIÁP").normalizedDetailAddress())
                .contains("Bệnh viện 500 Giường");
    }

    @Test
    void q3GiuongComponent() {
        assertThat(normalize("GIƯỜNG 55, P.507, KHOA NỘI").normalizedDetailAddress())
                .contains("Giường 55");
        assertThat(normalize("P515, GIƯỜNG SỐ 9, KHOA NỘI").normalizedDetailAddress())
                .contains("Giường 9");
    }

    @Test
    void q4SubdivisionSnBrand() {
        assertThat(normalize("HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE").normalizedDetailAddress())
                .isEqualTo("Số nhà 22, Phân khu Hoa Phượng 7, Vinhome Riverside");
    }

    @Test
    void q5ParkTimeCity() {
        assertThat(normalize("PARK 10 P0606 TIME CITY").normalizedDetailAddress())
                .isEqualTo("Căn hộ 0606, Tòa Park 10, Time City");
        assertThat(normalize("PARK 3 3401 TIME CITY").normalizedDetailAddress())
                .isEqualTo("Căn 3401, Tòa Park 3, Time City");
    }

    @Test
    void q7CuoiAndSanhAccessKept() {
        // Access phrases must stay (refactor plan §6.6); do not strip CUỐI before ngách.
        assertThat(normalize("CUỐI NGÁCH 23 NGÕ 128 ĐƯỜNG 422").normalizedDetailAddress())
                .containsIgnoringCase("Cuối");
        assertThat(normalize("SẢNH B, CHUNG CƯ BẮC HÀ").normalizedDetailAddress())
                .contains("Sảnh B");
    }

    @Test
    void q8PoiBrands() {
        assertThat(normalize("AN BÌNH CITY").normalizedDetailAddress()).isEqualTo("An Bình City");
        assertThat(normalize("VINMEC TIME CITY").normalizedDetailAddress()).containsIgnoringCase("Vinmec");
        assertThat(normalize("GOLDEN PALACE").normalizedDetailAddress()).isEqualTo("Golden Palace");
    }

    @Test
    void q9BvNumberHospital() {
        assertThat(normalize("P KHÁM, TẦNG 2, BV 103").normalizedDetailAddress())
                .contains("Bệnh viện 103");
    }
}