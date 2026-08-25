package vn.pmtn.vnadmin.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Component
public class ParserDataStore {

    private final ObjectMapper objectMapper;
    private final Resource legacyResource;
    private final Resource from2025Resource;

    private JsonNode legacyRoot;
    private JsonNode from2025Root;
    private Pattern legacyProvincePattern;
    private Pattern from2025ProvincePattern;
    private Pattern uniqueDistrictPattern;
    private Pattern uniqueWardNoAccentPattern;
    private Pattern uniqueWardAccentPattern;

    public ParserDataStore(
            ObjectMapper objectMapper,
            @Value("${vnadmin.parser.legacy-resource}") Resource legacyResource,
            @Value("${vnadmin.parser.from-2025-resource}") Resource from2025Resource) {
        this.objectMapper = objectMapper;
        this.legacyResource = legacyResource;
        this.from2025Resource = from2025Resource;
    }

    @PostConstruct
    public void load() throws Exception {
        ObjectMapper mapper = objectMapper.copy()
                .configure(com.fasterxml.jackson.core.json.JsonReadFeature.ALLOW_NON_NUMERIC_NUMBERS.mappedFeature(), true);
        try (InputStream in = legacyResource.getInputStream()) {
            legacyRoot = mapper.readTree(in);
        }
        try (InputStream in = from2025Resource.getInputStream()) {
            from2025Root = mapper.readTree(in);
        }
        legacyProvincePattern = buildKeywordPattern(legacyRoot.path("DICT_PROVINCE"), "provinceKeywords");
        from2025ProvincePattern = buildKeywordPattern(from2025Root.path("DICT_PROVINCE"), "provinceKeywords");
        uniqueDistrictPattern = buildKeywordPattern(legacyRoot.path("DICT_UNIQUE_DISTRICT_PROVINCE"), "districtKeywords");
        uniqueWardNoAccentPattern = buildKeywordPattern(
                from2025Root.path("DICT_UNIQUE_WARD_PROVINCE_NO_ACCENTED"), "wardKeywords");
        uniqueWardAccentPattern = buildKeywordPattern(
                from2025Root.path("DICT_UNIQUE_WARD_PROVINCE_ACCENTED"), "wardKeywords");
    }

    public JsonNode legacyRoot() { return legacyRoot; }
    public JsonNode from2025Root() { return from2025Root; }
    public Pattern legacyProvincePattern() { return legacyProvincePattern; }
    public Pattern from2025ProvincePattern() { return from2025ProvincePattern; }
    public Pattern uniqueDistrictPattern() { return uniqueDistrictPattern; }
    public Pattern uniqueWardNoAccentPattern() { return uniqueWardNoAccentPattern; }
    public Pattern uniqueWardAccentPattern() { return uniqueWardAccentPattern; }

    public static Pattern buildKeywordPattern(JsonNode dict, String keywordsField) {
        List<String> keywords = new ArrayList<>();
        Iterator<Map.Entry<String, JsonNode>> fields = dict.fields();
        while (fields.hasNext()) {
            JsonNode node = fields.next().getValue();
            JsonNode kws = node.path(keywordsField);
            if (kws.isArray()) {
                for (JsonNode kw : kws) {
                    if (!kw.asText().isBlank()) {
                        keywords.add(Pattern.quote(kw.asText()));
                    }
                }
            }
        }
        keywords.sort(Comparator.comparingInt(String::length).reversed());
        if (keywords.isEmpty()) {
            return Pattern.compile("a^");
        }
        return Pattern.compile(String.join("|", keywords), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    public static String findRightmostMatch(Pattern pattern, String text) {
        if (text == null || text.isEmpty()) return null;
        var matcher = pattern.matcher(text);
        String last = null;
        while (matcher.find()) {
            last = matcher.group();
        }
        return last;
    }

    public static String findKeyByKeyword(JsonNode dict, String keywordsField, String keyword) {
        if (keyword == null) return null;
        Iterator<Map.Entry<String, JsonNode>> fields = dict.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> e = fields.next();
            JsonNode kws = e.getValue().path(keywordsField);
            if (kws.isArray()) {
                for (JsonNode kw : kws) {
                    if (keyword.equalsIgnoreCase(kw.asText())) {
                        return e.getKey();
                    }
                }
            }
        }
        return null;
    }
}
