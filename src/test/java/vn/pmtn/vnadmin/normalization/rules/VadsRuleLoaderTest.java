package vn.pmtn.vnadmin.normalization.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import vn.pmtn.vnadmin.normalization.text.VadsText;

class VadsRuleLoaderTest {

    private static final String ABBREVIATIONS_OK = """
            { "standard": "VADS", "standardVersion": "1.0", "abbreviationsVersion": "t",
              "entries": [ { "abbr": "kđt", "senses": [ { "when": "ANY", "type": "URBAN_AREA", "label": "Khu đô thị" } ] } ] }
            """;

    @Test
    void loadsBundledRules() {
        VadsRules rules = VadsRuleLoader.loadDefault();

        assertEquals("VADS", rules.standard());
        assertEquals("1.0", rules.standardVersion());
        assertEquals(ComponentType.values().length, rules.components().size());
        assertTrue(rules.order(ComponentType.UNIT) < rules.order(ComponentType.BUILDING));
        assertTrue(rules.order(ComponentType.HOUSE_NUMBER) < rules.order(ComponentType.TOWNHOUSE));
        assertTrue(rules.order(ComponentType.TOWNHOUSE) < rules.order(ComponentType.BUILDING));
        assertTrue(rules.order(ComponentType.HOUSE_NUMBER) < rules.order(ComponentType.LANE));
        assertTrue(rules.order(ComponentType.LANE) < rules.order(ComponentType.ALLEY));
        assertTrue(rules.order(ComponentType.ALLEY) < rules.order(ComponentType.STREET));
        assertTrue(rules.order(ComponentType.URBAN_AREA) < rules.order(ComponentType.LANDMARK));
        assertFalse(rules.urbanAreaBrands().isEmpty());
        assertNotNull(rules.abbreviation(VadsText.form("KĐT")));
        assertNotNull(rules.abbreviation(VadsText.form("kdt")));
        assertEquals("79", rules.provinceCodeForAlias("tp hcm"));
        assertTrue(rules.isStopWord("tai"));
        assertTrue(rules.isStopWord("doi dien"));
        assertFalse(rules.isStopWord("toa"));
    }

    @Test
    void keywordsAreSortedLongestFirst() {
        VadsRules rules = VadsRuleLoader.loadDefault();
        int previous = Integer.MAX_VALUE;
        for (KeywordRule k : rules.keywords()) {
            assertTrue(k.tokens().size() <= previous);
            previous = k.tokens().size();
        }
    }

    @Test
    void rejectsMissingComponentType() {
        String rules = minimalRules(allComponentsExcept(ComponentType.LANDMARK), "");
        VadsRulesException ex = assertThrows(VadsRulesException.class,
                () -> VadsRuleLoader.load(res(rules), res(ABBREVIATIONS_OK)));
        assertTrue(ex.getMessage().contains("LANDMARK"), ex.getMessage());
    }

    @Test
    void rejectsDuplicateKeywordAcrossComponents() {
        String components = allComponentsExcept(null).replace(
                "{ \"text\": \"kw-STREET\" }", "{ \"text\": \"kw-UNIT\" }");
        VadsRulesException ex = assertThrows(VadsRulesException.class,
                () -> VadsRuleLoader.load(res(minimalRules(components, "")), res(ABBREVIATIONS_OK)));
        assertTrue(ex.getMessage().contains("kw-UNIT"), ex.getMessage());
    }

    @Test
    void rejectsUnknownProperty() {
        String rules = minimalRules(allComponentsExcept(null), ", \"unexpected\": true");
        assertThrows(VadsRulesException.class, () -> VadsRuleLoader.load(res(rules), res(ABBREVIATIONS_OK)));
    }

    @Test
    void rejectsWrongStandardVersion() {
        String rules = minimalRules(allComponentsExcept(null), "").replace("\"1.0\"", "\"2.0\"");
        assertThrows(VadsRulesException.class, () -> VadsRuleLoader.load(res(rules), res(ABBREVIATIONS_OK)));
    }

    @Test
    void rejectsMultiSenseAbbreviationNotMarkedAmbiguous() {
        String abbreviations = """
                { "standard": "VADS", "standardVersion": "1.0", "abbreviationsVersion": "t",
                  "entries": [ { "abbr": "p", "senses": [
                      { "when": "SEPARATED_CODE", "type": "ROOM", "label": "Phòng" },
                      { "when": "GLUED_CODE", "type": "UNIT", "label": "Căn hộ" } ] } ] }
                """;
        VadsRulesException ex = assertThrows(VadsRulesException.class,
                () -> VadsRuleLoader.load(res(minimalRules(allComponentsExcept(null), "")), res(abbreviations)));
        assertTrue(ex.getMessage().contains("ambiguousWith"), ex.getMessage());
    }

    @Test
    void rejectsDuplicateAbbreviation() {
        String abbreviations = """
                { "standard": "VADS", "standardVersion": "1.0", "abbreviationsVersion": "t",
                  "entries": [
                    { "abbr": "kcn", "senses": [ { "when": "ANY", "type": "INDUSTRIAL_ZONE", "label": "Khu công nghiệp" } ] },
                    { "abbr": "KCN", "senses": [ { "when": "ANY", "type": "INDUSTRIAL_ZONE", "label": "Khu chế xuất" } ] } ] }
                """;
        assertThrows(VadsRulesException.class,
                () -> VadsRuleLoader.load(res(minimalRules(allComponentsExcept(null), "")), res(abbreviations)));
    }

    @Test
    void rejectsAbbreviationCollidingWithKeyword() {
        String abbreviations = """
                { "standard": "VADS", "standardVersion": "1.0", "abbreviationsVersion": "t",
                  "entries": [ { "abbr": "kw-UNIT", "senses": [ { "when": "ANY", "type": "ROOM", "label": "Phòng" } ] } ] }
                """;
        assertThrows(VadsRulesException.class,
                () -> VadsRuleLoader.load(res(minimalRules(allComponentsExcept(null), "")), res(abbreviations)));
    }

    private static String allComponentsExcept(ComponentType missing) {
        StringBuilder sb = new StringBuilder();
        int order = 10;
        for (ComponentType type : ComponentType.values()) {
            if (type == missing) continue;
            if (!sb.isEmpty()) sb.append(',');
            sb.append("{ \"type\": \"").append(type).append("\", \"order\": ").append(order)
                    .append(", \"label\": \"L\", \"valueKind\": \"NAME\", \"keywords\": [ { \"text\": \"kw-")
                    .append(type).append("\" } ] }");
            order += 10;
        }
        return sb.toString();
    }

    private static String minimalRules(String components, String extra) {
        return """
                { "standard": "VADS", "standardVersion": "1.0", "rulesVersion": "t", "country": "Việt Nam",
                  "includeCountryInAddress": false,
                  "components": [ %s ],
                  "adminPrefixes": [ { "text": "phường", "level": "WARD" } ],
                  "provinceAliases": { "01": [ "hn" ] } %s }
                """.formatted(components, extra);
    }

    private static Resource res(String json) {
        return new ByteArrayResource(json.getBytes(StandardCharsets.UTF_8)) {
            @Override
            public String getDescription() {
                return "inline:" + Arrays.hashCode(getByteArray());
            }
        };
    }

    @Test
    void defaultResourcesExistOnClasspath() {
        assertTrue(new ClassPathResource(VadsRuleLoader.DEFAULT_RULES).exists());
        assertTrue(new ClassPathResource(VadsRuleLoader.DEFAULT_ABBREVIATIONS).exists());
    }
}
