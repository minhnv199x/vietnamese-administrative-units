package vn.pmtn.vnadmin.address;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class AutocompleteQueryParserTest {

    private AutocompleteQueryParser parser;

    @BeforeEach
    void setUp() {
        parser = new AutocompleteQueryParser(VadsRuleLoader.loadDefault());
    }

    @Test
    void houseThenUnlabeledNameIsStreet() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("số 125, Nguyễn Văn Linh");

        assertThat(parsed.prefix()).isEqualTo("Số 125");
        assertThat(parsed.fragment()).isEqualTo("Nguyễn Văn Linh");
        assertThat(parsed.fragmentType()).isEqualTo(ComponentType.STREET);
        assertThat(parsed.searchBuildings()).isFalse();
        assertThat(parsed.searchComponents()).isTrue();
    }

    @Test
    void apartmentThenTowerKeywordIsBuilding() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("Căn hộ 2515A, Toà Gem");

        assertThat(parsed.prefix()).isEqualTo("Căn hộ 2515A");
        assertThat(parsed.fragmentType()).isEqualTo(ComponentType.BUILDING);
        assertThat(parsed.searchBuildings()).isTrue();
    }

    @Test
    void unlabeledSingleFragmentSearchesStreetAndBuilding() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("Nguyễn Văn Linh");

        assertThat(parsed.unlabeled()).isTrue();
        assertThat(parsed.searchBuildings()).isTrue();
        assertThat(parsed.searchComponents()).isTrue();
    }

    @Test
    void alleyKeywordIsAlley() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("Số 12, Ngõ 8");

        assertThat(parsed.fragmentType()).isEqualTo(ComponentType.ALLEY);
        assertThat(parsed.searchComponents()).isTrue();
    }

    @Test
    void commaLessHouseThenStreetSplitsOnKeywordAndCode() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("số 12 Nguyễn trãi");

        assertThat(parsed.canonicalQuery()).isEqualTo("Số 12, Nguyễn trãi");
        assertThat(parsed.prefix()).isEqualTo("Số 12");
        assertThat(parsed.fragment()).isEqualTo("Nguyễn trãi");
        assertThat(parsed.fragmentType()).isEqualTo(ComponentType.STREET);
        assertThat(parsed.searchComponents()).isTrue();
        assertThat(parsed.searchBuildings()).isFalse();
    }

    @Test
    void commaLessApartmentThenTowerNameSplitsAfterUnitCode() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("Căn hộ 2515A gemek 2");

        assertThat(parsed.prefix()).isEqualTo("Căn hộ 2515A");
        assertThat(parsed.fragment()).isEqualTo("gemek 2");
        assertThat(parsed.fragmentType()).isEqualTo(ComponentType.BUILDING);
        assertThat(parsed.searchBuildings()).isTrue();
    }

    @Test
    void extraSpacesCollapseInsideFragment() {
        AutocompleteQueryParser.ParsedQuery parsed = parser.parse("Nguyễn  trãi");

        assertThat(parsed.fragment()).isEqualTo("Nguyễn trãi");
        assertThat(parsed.unlabeled()).isTrue();
    }
}
