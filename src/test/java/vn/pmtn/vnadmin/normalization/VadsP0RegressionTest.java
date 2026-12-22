package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

/**
 * Phase-1 P0 regression suite from {@code VADS_Java_Rule_Engine_Refactoring_Plan_v1.0.md}.
 *
 * <ul>
 *   <li>{@code lock} — confirmed-good behaviour that must not regress</li>
 *   <li>{@code baseline} — frozen current output (may be wrong); any drift requires review</li>
 * </ul>
 */
class VadsP0RegressionTest {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Expectation(
            String normalizedDetailAddress,
            String status,
            List<String> componentTypes,
            List<String> componentTypesContains,
            List<String> warnings,
            List<String> warningsContains,
            List<String> absentWarnings,
            List<String> unresolved,
            List<String> requiredSubstrings,
            List<String> absentSubstrings,
            List<String> buildingValuesFolded) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Case(
            String id,
            String mode,
            String group,
            String note,
            String ward,
            String detailAddress,
            Expectation expected,
            Expectation baseline,
            Map<String, Object> target) {}

    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        normalizer = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex());
    }

    static Stream<Arguments> cases() throws IOException {
        try (InputStream in = VadsP0RegressionTest.class.getResourceAsStream("/vads/vads-p0-regression-cases.json")) {
            List<Case> cases = new ObjectMapper().readValue(in, new TypeReference<>() {});
            return cases.stream().map(c -> Arguments.of(c.id(), c));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void p0Case(String id, Case c) {
        SelectedAdministrativeUnit selected = FakeAdministrativeNameIndex.SELECTED.get(c.ward());
        assertThat(selected).as("ward %s", c.ward()).isNotNull();
        String full = c.detailAddress() + ", " + selected.wardFullName() + ", " + selected.provinceFullName();
        NormalizationResult r = normalizer.normalize(c.detailAddress(), full, selected);

        assertThat(r.ruleTrace()).as("ruleTrace present").isNotEmpty();
        assertThat(r.ruleTrace().stream().map(RuleTraceEvent::ruleId)).as("status trace")
                .contains(RuleIds.VAL_STATUS);

        Expectation e = "baseline".equalsIgnoreCase(c.mode()) ? c.baseline() : c.expected();
        assertThat(e).as("expectation for mode %s", c.mode()).isNotNull();

        SoftAssertions soft = new SoftAssertions();
        assertExpectation(soft, r, e);
        soft.assertAll();
    }

    private static void assertExpectation(SoftAssertions soft, NormalizationResult r, Expectation e) {
        List<String> warnings = r.warnings().stream().map(w -> w.code().name()).toList();
        List<String> types = r.components().stream().map(c -> c.type().name()).toList();

        if (e.normalizedDetailAddress() != null) {
            soft.assertThat(r.normalizedDetailAddress()).as("normalizedDetailAddress")
                    .isEqualTo(e.normalizedDetailAddress());
        }
        if (e.status() != null) {
            soft.assertThat(r.status().name()).as("status").isEqualTo(e.status());
        }
        if (e.componentTypes() != null) {
            soft.assertThat(types).as("componentTypes").isEqualTo(e.componentTypes());
        }
        if (e.componentTypesContains() != null) {
            soft.assertThat(types).as("componentTypesContains").containsAll(e.componentTypesContains());
        }
        if (e.warnings() != null) {
            soft.assertThat(warnings).as("warnings").containsAll(e.warnings());
        }
        if (e.warningsContains() != null) {
            soft.assertThat(warnings).as("warningsContains").containsAll(e.warningsContains());
        }
        if (e.absentWarnings() != null && !e.absentWarnings().isEmpty()) {
            soft.assertThat(warnings).as("absentWarnings").doesNotContainAnyElementsOf(e.absentWarnings());
        }
        if (e.unresolved() != null) {
            soft.assertThat(r.unresolved().stream().map(UnresolvedComponent::text).toList())
                    .as("unresolved").isEqualTo(e.unresolved());
        }
        if (e.requiredSubstrings() != null) {
            for (String s : e.requiredSubstrings()) {
                soft.assertThat(r.normalizedDetailAddress()).as("requiredSubstring %s", s).contains(s);
            }
        }
        if (e.absentSubstrings() != null) {
            for (String s : e.absentSubstrings()) {
                soft.assertThat(r.normalizedDetailAddress()).as("absentSubstring %s", s).doesNotContain(s);
            }
        }
        if (e.buildingValuesFolded() != null) {
            List<String> buildings = r.components().stream()
                    .filter(c -> c.type() == ComponentType.BUILDING)
                    .map(c -> c.value().replace(" ", "").toUpperCase(Locale.ROOT))
                    .toList();
            soft.assertThat(buildings).as("buildingValuesFolded").containsAll(e.buildingValuesFolded());
        }
    }
}
