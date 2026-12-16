package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/** VADS appendix test cases (TC001–TC065) adapted to the three-input API, plus combined cases. */
class VadsFixtureCasesTest {

    record Expected(String normalizedDetailAddress, String normalizedAddress, String status,
                    List<String> componentTypes, List<String> warnings, List<String> absentWarnings,
                    List<String> unresolved, String conversionStatus, String legacyAddress, Integer mentions) {}

    record Case(String id, String note, String ward, String detailAddress, String fullAddress, Expected expected) {}

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    static Stream<Arguments> cases() throws IOException {
        try (InputStream in = VadsFixtureCasesTest.class.getResourceAsStream("/vads/vads-test-cases.json")) {
            List<Case> cases = new ObjectMapper().readValue(in, new TypeReference<>() {});
            return cases.stream().map(c -> Arguments.of(c.id(), c));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void fixtureCase(String id, Case c) {
        SelectedAdministrativeUnit selected = FakeAdministrativeNameIndex.SELECTED.get(c.ward());
        assertThat(selected).as("ward %s", c.ward()).isNotNull();
        String full = c.fullAddress() != null ? c.fullAddress()
                : c.detailAddress() + ", " + selected.wardFullName() + ", " + selected.provinceFullName();
        NormalizationResult r = normalizer.normalize(c.detailAddress(), full, selected);
        Expected e = c.expected();
        List<String> warnings = r.warnings().stream().map(w -> w.code().name()).toList();

        SoftAssertions soft = new SoftAssertions();
        if (e.normalizedDetailAddress() != null) {
            soft.assertThat(r.normalizedDetailAddress()).as("normalizedDetailAddress").isEqualTo(e.normalizedDetailAddress());
        }
        if (e.normalizedAddress() != null) {
            soft.assertThat(r.normalizedAddress()).as("normalizedAddress").isEqualTo(e.normalizedAddress());
        }
        if (e.status() != null) soft.assertThat(r.status().name()).as("status").isEqualTo(e.status());
        if (e.componentTypes() != null) {
            soft.assertThat(r.components().stream().map(x -> x.type().name()).toList()).as("componentTypes")
                    .isEqualTo(e.componentTypes());
        }
        if (e.warnings() != null) soft.assertThat(warnings).as("warnings").containsAll(e.warnings());
        if (e.absentWarnings() != null) {
            soft.assertThat(warnings).as("absentWarnings").doesNotContainAnyElementsOf(e.absentWarnings());
        }
        if (e.unresolved() != null) {
            soft.assertThat(r.unresolved().stream().map(UnresolvedComponent::text).toList()).as("unresolved")
                    .isEqualTo(e.unresolved());
        }
        if (e.conversionStatus() != null) {
            soft.assertThat(r.conversionStatus()).as("conversionStatus").isEqualTo(e.conversionStatus());
        }
        if (e.legacyAddress() != null) soft.assertThat(r.legacyAddress()).as("legacyAddress").isEqualTo(e.legacyAddress());
        if (e.mentions() != null) soft.assertThat(r.mentions()).as("mentions").hasSize(e.mentions());
        soft.assertAll();
    }
}
