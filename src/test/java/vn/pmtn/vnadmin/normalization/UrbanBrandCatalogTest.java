package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.VadsText;

class UrbanBrandCatalogTest {

    private static VadsAddressNormalizer normalizer;
    private static VadsRules rules;

    @BeforeAll
    static void setUp() {
        rules = VadsRuleLoader.loadDefault();
        normalizer = new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex());
    }

    private static NormalizationResult normalize(String detail) {
        return normalizer.normalize(detail, detail + ", Phường Láng, Thành phố Hà Nội", LANG);
    }

    private static String valueOf(NormalizationResult r, ComponentType type) {
        return r.components().stream()
                .filter(c -> c.type() == type)
                .map(RecognizedComponent::value)
                .findFirst()
                .orElse(null);
    }

    @Test
    void catalogContainsLongVinhomesPhrasesAndAliases() {
        assertThat(rules.urbanAreaBrands()).contains(
                VadsText.foldKey("vinhomes times city"),
                VadsText.foldKey("vinhomes central park"),
                VadsText.foldKey("vinhomes wonder city"),
                VadsText.foldKey("vinhomes royal island"),
                VadsText.foldKey("starlake"),
                VadsText.foldKey("starlake tay ho tay"),
                VadsText.foldKey("parkcity"),
                VadsText.foldKey("park city"),
                VadsText.foldKey("gamuda gardens"),
                VadsText.foldKey("phu my hung"),
                VadsText.foldKey("celadon city"),
                VadsText.foldKey("van phuc city"),
                VadsText.foldKey("the global city"),
                VadsText.foldKey("nam hoa xuan"));
    }

    @Test
    void starlakeAliasIsUrbanArea() {
        NormalizationResult r = normalize("P1208 STARLAKE TAY HO TAY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(valueOf(r, ComponentType.URBAN_AREA)).isEqualTo("Starlake Tay Ho Tay");
        assertThat(valueOf(r, ComponentType.BUILDING)).isNull();
    }

    @Test
    void parkcityIsUrbanAreaNotBuilding() {
        NormalizationResult r = normalize("P0901 PARKCITY");
        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(valueOf(r, ComponentType.URBAN_AREA)).isEqualTo("Parkcity");
        assertThat(valueOf(r, ComponentType.BUILDING)).isNull();
    }

    @Test
    void gamudaGardensIsUrbanArea() {
        NormalizationResult r = normalize("P1102 GAMUDA GARDENS");
        assertThat(valueOf(r, ComponentType.URBAN_AREA)).isEqualTo("Gamuda Gardens");
        assertThat(valueOf(r, ComponentType.BUILDING)).isNull();
    }

    @Test
    void vinhomesTimesCityKeepsFullBrandAndSplitsParkTower() {
        NormalizationResult unit = normalize("P1804 VINHOMES TIMES CITY");
        assertThat(unit.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(valueOf(unit, ComponentType.URBAN_AREA)).isEqualTo("Vinhomes Times City");
        assertThat(valueOf(unit, ComponentType.STREET)).isNull();

        NormalizationResult tower = normalize("Tòa Park 10 VINHOMES TIMES CITY");
        assertThat(tower.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(tower.normalizedDetailAddress()).isEqualTo("Tòa Park 10, Vinhomes Times City");
    }

    @Test
    void vinhomesCentralParkAndWonderCityAreUrbanAreas() {
        NormalizationResult central = normalize("Tòa S3 VINHOMES CENTRAL PARK");
        assertThat(central.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(valueOf(central, ComponentType.BUILDING)).isEqualTo("S3");
        assertThat(valueOf(central, ComponentType.URBAN_AREA)).isEqualTo("Vinhomes Central Park");

        NormalizationResult wonder = normalize("P0806 VINHOMES WONDER CITY");
        assertThat(wonder.status()).isEqualTo(NormalizationStatus.NORMALIZED);
        assertThat(valueOf(wonder, ComponentType.URBAN_AREA)).isEqualTo("Vinhomes Wonder City");
        assertThat(valueOf(wonder, ComponentType.STREET)).isNull();
    }

    @Test
    void southernAndOtherCityBrandsAreUrbanAreas() {
        assertThat(valueOf(normalize("P2201 PHÚ MỸ HƯNG"), ComponentType.URBAN_AREA)).isEqualTo("Phú Mỹ Hưng");
        assertThat(valueOf(normalize("P2201 PHU MY HUNG"), ComponentType.URBAN_AREA)).isNotNull();
        assertThat(valueOf(normalize("P1012 CELADON CITY"), ComponentType.URBAN_AREA)).isEqualTo("Celadon City");
        assertThat(valueOf(normalize("P707 VAN PHUC CITY"), ComponentType.URBAN_AREA)).isEqualTo("Van Phuc City");
        assertThat(valueOf(normalize("P606 THE GLOBAL CITY"), ComponentType.URBAN_AREA)).isEqualTo("The Global City");
        assertThat(valueOf(normalize("P909 NAM HOA XUAN"), ComponentType.URBAN_AREA)).isEqualTo("Nam Hoa Xuan");
        assertThat(valueOf(normalize("P1111 VINHOMES ROYAL ISLAND"), ComponentType.URBAN_AREA))
                .isEqualTo("Vinhomes Royal Island");
    }
}
