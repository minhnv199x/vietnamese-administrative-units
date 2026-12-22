package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import java.util.List;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
import vn.pmtn.vnadmin.building.InMemoryBuildingLibraryStore;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

class ComponentValueGateTest {

    private static VadsRules rules;
    private static VadsAddressNormalizer normalizer;

    @BeforeAll
    static void setUp() {
        rules = VadsRuleLoader.loadDefault();
        normalizer = new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex());
    }

    private static RecognizedComponent component(ComponentType type, String value) {
        return new RecognizedComponent(type, "", value, value, value, value, 0, value.length(),
                ComponentSource.CONTEXT_INFERENCE, 0, null);
    }

    private static NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", Phường Láng, Thành phố Hà Nội", LANG);
    }

    @Test
    void v1LeadingOrTrailingPunctuationIsImpure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "- Timecity"), rules))
                .isPresent();
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "Time City-"), rules))
                .isPresent();
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "P5 -"), rules))
                .isPresent();
    }

    @Test
    void v1InternalHyphenInTowerCodeStaysPure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "T04-25-01"), rules))
                .isEmpty();
    }

    @Test
    void v2OperationalNoteInsideValueIsImpure() {
        assertThat(ComponentValueGate.inspect(
                component(ComponentType.URBAN_AREA, "Time City - Lấy Mẫu Ở Sảnh"), rules))
                .isPresent();
    }

    @Test
    void v3UrbanAreaStartingWithUnitCodeIsImpure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "1505 Time City"), rules))
                .isPresent();
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "0616 Times City"), rules))
                .isPresent();
    }

    @Test
    void v3OceanParkPhaseNumberAtEndStaysPure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "Vinhomes Ocean Park 1"), rules))
                .isEmpty();
    }

    @Test
    void v4BuildingEndingWithUrbanBrandIsImpure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "Park 10 Times City"), rules))
                .isPresent();
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "Park 3 Time City"), rules))
                .isPresent();
    }

    @Test
    void v4ParkTowerAloneStaysPure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "Park 10"), rules))
                .isEmpty();
        assertThat(ComponentValueGate.inspect(component(ComponentType.URBAN_AREA, "Times City"), rules))
                .isEmpty();
    }

    @Test
    void v5BuildingJoiningTowerAndProjectWithSpacedHyphenIsImpure() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.BUILDING, "T3 - Times City"), rules))
                .isPresent();
    }

    @Test
    void streetUnverifiedShapeIsOutOfScope() {
        assertThat(ComponentValueGate.inspect(component(ComponentType.STREET, "Nguyễn Trãi"), rules))
                .isEmpty();
    }

    @Test
    void cleanParkTimeCityStaysNormalized() {
        NormalizationResult r = normalize("PARK 10 P0606 TIME CITY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Căn hộ 0606, Tòa Park 10, Time City");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE);
    }

    @Test
    void streetAddressStaysNormalized() {
        NormalizationResult r = normalize("Số 12 ngách 34 ngõ 95 Nguyễn Trãi");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE);
    }

    @Test
    void unitCodeGluedIntoUrbanNameBecomesUnresolved() {
        NormalizationResult r = normalize("T5 1505 TIME CITY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.warnings()).anyMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE
                && w.blocksNormalized());
        assertThat(r.normalizedDetailAddress()).isNotBlank();
    }

    @Test
    void toaParkPlusBrandSplitsAndStaysNormalized() {
        NormalizationResult r = normalize("TÒA PARK 10 TIMES CITY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(r.normalizedDetailAddress()).isEqualTo("Tòa Park 10, Times City");
        assertThat(r.warnings()).noneMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE);
    }

    @Test
    void operationalNoteInUrbanNameBecomesUnresolved() {
        NormalizationResult r = normalize("T9 TIME CITY - LẤY MẪU Ở SẢNH");
        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED);
        assertThat(r.warnings()).anyMatch(w -> w.code() == WarningCode.COMPONENT_VALUE_IMPURE
                || w.code() == WarningCode.NON_ADDRESS_CONTENT);
    }

    @Test
    void libraryDoesNotCreateFromImpureNormalizedValue() {
        InMemoryBuildingLibraryStore store = new InMemoryBuildingLibraryStore();
        BuildingLibraryService library = new BuildingLibraryService(store);
        NormalizationResult dirty = normalize("T5 1505 TIME CITY");
        library.resolveAfterNormalize(dirty);
        assertThat(store.buildings()).isEmpty();
    }

    @Test
    void inspectAllReturnsWarningsForImpureLibraryComponents() {
        List<VadsWarning> warnings = ComponentValueGate.inspectAll(
                List.of(component(ComponentType.URBAN_AREA, "1505 Time City"),
                        component(ComponentType.STREET, "Minh Khai")),
                rules);
        assertThat(warnings).hasSize(1);
        assertThat(warnings.get(0).code()).isEqualTo(WarningCode.COMPONENT_VALUE_IMPURE);
        assertThat(warnings.get(0).blocksNormalized()).isTrue();
    }
}
