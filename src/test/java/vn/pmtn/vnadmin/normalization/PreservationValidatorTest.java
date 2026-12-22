package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class PreservationValidatorTest {

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    @Test
    void p0bParentheticalsArePreservedInExplainedOutput() {
        SelectedAdministrativeUnit ward = FakeAdministrativeNameIndex.LANG;
        assertPreserved("81 ĐỖ CAO MẠI (81 NGÕ 323/83 XUÂN ĐỈNH)", ward,
                List.of("81 NGÕ 323/83 XUÂN ĐỈNH"));
        assertPreserved("PACIFIC PLACE 83B LÝ THƯỜNG KIỆT (SẢNH 33 PHAN BỘI CHÂU)", ward,
                List.of("SẢNH 33 PHAN BỘI CHÂU"));
        assertPreserved("26 NGÕ 349 (MỚI) MINH KHAI CŨ (379 CŨ)", ward,
                List.of("MỚI", "379 CŨ"));
    }

    private static void assertPreserved(String detail, SelectedAdministrativeUnit ward, List<String> spans) {
        String full = detail + ", " + ward.wardFullName() + ", " + ward.provinceFullName();
        NormalizationResult r = normalizer.normalize(detail, full, ward);
        assertThat(r.warnings().stream().map(w -> w.code())).contains(WarningCode.NON_ADDRESS_CONTENT);
        assertThat(r.sideContents()).isNotEmpty();
        assertThat(PreservationValidator.validate(r, spans)).isEmpty();
    }
}
