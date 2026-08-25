package vn.pmtn.vnadmin.parser;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class From2025AddressParser {

    private final ParserDataStore store;

    public From2025AddressParser(ParserDataStore store) {
        this.store = store;
    }

    public AdminUnit parse(String address, boolean keepStreet, int level) {
        if (level != 1 && level != 2) {
            throw new IllegalArgumentException("Level must be 1 or 2");
        }
        AdminUnit unit = new AdminUnit();
        String normalized = TextNormalizer.unicodeNormalize(address);
        String addressKey = TextNormalizer.keyNormalizeKeepComma(normalized, true);
        String addressKeyAccented = TextNormalizer.keyNormalizeKeepComma(normalized, false);

        JsonNode root = store.from2025Root();
        JsonNode dictProvince = root.path("DICT_PROVINCE");

        String provinceKeyword = ParserDataStore.findRightmostMatch(store.from2025ProvincePattern(), addressKey);
        String provinceKey = ParserDataStore.findKeyByKeyword(dictProvince, "provinceKeywords", provinceKeyword);
        String wardKeyword = null;
        String wardKey = null;

        if (provinceKeyword != null) {
            addressKeyAccented = TextNormalizer.replaceFromRight(addressKey, provinceKeyword, "", addressKeyAccented);
            addressKey = TextNormalizer.replaceFromRight(addressKey, provinceKeyword, "");
        }

        if (provinceKey == null) {
            wardKeyword = ParserDataStore.findRightmostMatch(store.uniqueWardNoAccentPattern(), addressKey);
            wardKey = ParserDataStore.findKeyByKeyword(
                    root.path("DICT_UNIQUE_WARD_PROVINCE_NO_ACCENTED"), "wardKeywords", wardKeyword);
            if (wardKey != null) {
                provinceKey = root.path("DICT_UNIQUE_WARD_PROVINCE_NO_ACCENTED").path(wardKey).path("provinceKey").asText(null);
            }
        }
        if (provinceKey == null) {
            wardKeyword = ParserDataStore.findRightmostMatch(store.uniqueWardAccentPattern(), addressKeyAccented);
            wardKey = ParserDataStore.findKeyByKeyword(
                    root.path("DICT_UNIQUE_WARD_PROVINCE_ACCENTED"), "wardKeywords", wardKeyword);
            if (wardKey != null) {
                provinceKey = root.path("DICT_UNIQUE_WARD_PROVINCE_ACCENTED").path(wardKey).path("provinceKey").asText(null);
            }
        }

        if (provinceKey != null) {
            JsonNode p = dictProvince.path(provinceKey);
            unit.setProvinceKey(provinceKey);
            unit.setProvince(text(p, "province"));
            unit.setShortProvince(text(p, "provinceShort"));
            unit.setProvinceCode(code(p, "provinceCode"));
            unit.setLatitude(dbl(p, "provinceLat"));
            unit.setLongitude(dbl(p, "provinceLon"));
        }

        if (level == 2 && provinceKey != null) {
            JsonNode noAcc = root.path("DICT_PROVINCE_WARD_NO_ACCENTED").path(provinceKey);
            JsonNode acc = root.path("DICT_PROVINCE_WARD_ACCENTED").path(provinceKey);
            JsonNode shortAcc = root.path("DICT_PROVINCE_WARD_SHORT_ACCENTED").path(provinceKey);

            String[] found = findWard(addressKey, noAcc);
            JsonNode wardDict = noAcc;
            if (found[1] == null) {
                found = findWard(addressKeyAccented, acc);
                wardDict = acc;
            }
            if (found[1] == null) {
                found = findWard(addressKeyAccented, shortAcc);
                wardDict = shortAcc;
            }
            wardKeyword = found[0];
            wardKey = found[1];
            if (wardKey != null) {
                JsonNode w = wardDict.path(wardKey);
                unit.setWardKey(wardKey);
                unit.setWard(text(w, "ward"));
                unit.setShortWard(text(w, "wardShort"));
                unit.setWardType(text(w, "wardType"));
                unit.setWardCode(code(w, "wardCode"));
                unit.setLatitude(dbl(w, "wardLat"));
                unit.setLongitude(dbl(w, "wardLon"));
            }
        }

        if (keepStreet && (wardKey != null || countComma(addressKey) >= 2)) {
            unit.setStreet(TextNormalizer.extractStreet(normalized, addressKey, wardKeyword));
        }
        return unit;
    }

    private String[] findWard(String key, JsonNode dict) {
        if (dict == null || dict.isMissingNode() || dict.isEmpty()) {
            return new String[]{null, null};
        }
        Pattern pattern = ParserDataStore.buildKeywordPattern(dict, "wardKeywords");
        String kw = ParserDataStore.findRightmostMatch(pattern, key);
        String wardKey = ParserDataStore.findKeyByKeyword(dict, "wardKeywords", kw);
        return new String[]{kw, wardKey};
    }

    private static int countComma(String s) {
        int c = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == ',') c++;
        return c;
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isMissingNode() || v.isNull() ? null : v.asText();
    }

    private static String code(JsonNode n, String field) {
        JsonNode v = n.path(field);
        if (v.isMissingNode() || v.isNull()) return null;
        return v.isNumber() ? String.valueOf(v.asLong()) : v.asText();
    }

    private static Double dbl(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isNumber() ? v.asDouble() : null;
    }
}
