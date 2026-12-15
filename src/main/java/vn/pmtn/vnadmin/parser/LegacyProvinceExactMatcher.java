package vn.pmtn.vnadmin.parser;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Iterator;
import java.util.Map;
import org.springframework.stereotype.Component;
import vn.pmtn.vnadmin.config.CodeNormalizer;

/**
 * Resolve legacy province code by exact province/city keyword only.
 * Does not use district/ward names or substring/fuzzy matching.
 */
@Component
public class LegacyProvinceExactMatcher {

    private final ParserDataStore store;

    public LegacyProvinceExactMatcher(ParserDataStore store) {
        this.store = store;
    }

    /**
     * @return padded province code, or null if address is not an exact legacy province name
     */
    public String findProvinceCode(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        String normalized = TextNormalizer.unicodeNormalize(address);
        String key = TextNormalizer.keyNormalizeKeepComma(normalized, true);
        if (key == null || key.isBlank()) {
            return null;
        }

        JsonNode dictProvince = store.legacyRoot().path("DICT_PROVINCE");
        Iterator<Map.Entry<String, JsonNode>> fields = dictProvince.fields();
        while (fields.hasNext()) {
            JsonNode node = fields.next().getValue();
            JsonNode keywords = node.path("provinceKeywords");
            if (!keywords.isArray()) {
                continue;
            }
            for (JsonNode kw : keywords) {
                String keyword = kw.asText("");
                if (!keyword.isBlank() && key.equalsIgnoreCase(keyword)) {
                    return provinceCode(node);
                }
            }
        }
        return null;
    }

    private static String provinceCode(JsonNode node) {
        JsonNode v = node.path("provinceCode");
        if (v.isMissingNode() || v.isNull()) {
            return null;
        }
        String raw = v.isNumber() ? String.valueOf(v.asLong()) : v.asText();
        return CodeNormalizer.province(raw);
    }
}
