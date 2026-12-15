package vn.pmtn.vnadmin.parser;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class LegacyAddressParser {

    /** Same-length placeholder so addressKey stays aligned with addressKeyAccented. */
    private static final char HIDDEN_PLACEHOLDER_CHAR = '\u0001';

    private final ParserDataStore store;

    public LegacyAddressParser(ParserDataStore store) {
        this.store = store;
    }

    public AdminUnit parse(String address, boolean keepStreet, int level) {
        if (level < 1 || level > 3) {
            throw new IllegalArgumentException("Level must be 1, 2, or 3");
        }
        AdminUnit unit = new AdminUnit();
        unit.setShowDistrict(true);

        String normalized = TextNormalizer.unicodeNormalize(address);
        String addressKey = TextNormalizer.keyNormalizeKeepComma(normalized, true);
        String addressKeyAccented = TextNormalizer.keyNormalizeKeepComma(normalized, false);

        JsonNode root = store.legacyRoot();
        JsonNode dictProvince = root.path("DICT_PROVINCE");
        JsonNode dictUniqueDistrict = root.path("DICT_UNIQUE_DISTRICT_PROVINCE");
        JsonNode dictProvinceDistrict = root.path("DICT_PROVINCE_DISTRICT");
        JsonNode dictDivided = root.path("DICT_PROVINCE_DISTRICT_DIVIDED");

        String provinceKeyword = ParserDataStore.findRightmostMatch(store.legacyProvincePattern(), addressKey);
        String provinceKey = ParserDataStore.findKeyByKeyword(dictProvince, "provinceKeywords", provinceKeyword);
        String districtKey = null;
        String districtKeyword = null;
        String wardKey = null;
        String wardKeyword = null;
        String tmpHiddenKeyword = null;

        if (provinceKeyword != null) {
            addressKeyAccented = TextNormalizer.replaceFromRight(addressKey, provinceKeyword, "", addressKeyAccented);
            addressKey = TextNormalizer.replaceFromRight(addressKey, provinceKeyword, "");
        }

        if (provinceKey == null) {
            districtKeyword = ParserDataStore.findRightmostMatch(store.uniqueDistrictPattern(), addressKey);
            districtKey = ParserDataStore.findKeyByKeyword(dictUniqueDistrict, "districtKeywords", districtKeyword);
            if (districtKey != null) {
                provinceKey = dictUniqueDistrict.path(districtKey).path("provinceKey").asText(null);
            }
            if (districtKeyword != null) {
                addressKeyAccented = TextNormalizer.replaceFromRight(addressKey, districtKeyword, "", addressKeyAccented);
                addressKey = TextNormalizer.replaceFromRight(addressKey, districtKeyword, "");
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

        if (level >= 2 && provinceKey != null) {
            JsonNode dictDistrict = dictProvinceDistrict.path(provinceKey);
            JsonNode provinceDivided = dictDivided.path(provinceKey);

            if ("thanhphohue".equals(provinceKey)) {
                String[] hidden = {"phuongthuanhoa", "phuongthuybieu", "phuongthuyvan", "phuongthuyxuan"};
                Pattern hiddenPat = Pattern.compile(String.join("|", hidden), Pattern.CASE_INSENSITIVE);
                tmpHiddenKeyword = ParserDataStore.findRightmostMatch(hiddenPat, addressKey);
                if (tmpHiddenKeyword != null) {
                    // Same-length placeholder keeps addressKey aligned with addressKeyAccented
                    addressKey = TextNormalizer.replaceFromRight(
                            addressKey, tmpHiddenKeyword, hiddenPlaceholder(tmpHiddenKeyword));
                }
            }

            if (districtKey == null) {
                Pattern districtPat = ParserDataStore.buildKeywordPattern(dictDistrict, "districtKeywords");
                districtKeyword = ParserDataStore.findRightmostMatch(districtPat, addressKey);
                districtKey = ParserDataStore.findKeyByKeyword(dictDistrict, "districtKeywords", districtKeyword);
                if (districtKeyword != null) {
                    addressKeyAccented = TextNormalizer.replaceFromRight(addressKey, districtKeyword, "", addressKeyAccented);
                    addressKey = TextNormalizer.replaceFromRight(addressKey, districtKeyword, "");
                }
            }

            if (districtKey == null && !provinceDivided.isMissingNode()) {
                Pattern divPat = ParserDataStore.buildKeywordPattern(provinceDivided, "dividedDistrictKeywords");
                String divKw = ParserDataStore.findRightmostMatch(divPat, addressKey);
                String divKey = ParserDataStore.findKeyByKeyword(provinceDivided, "dividedDistrictKeywords", divKw);
                if (divKey != null) {
                    addressKeyAccented = TextNormalizer.replaceFromRight(addressKey, divKw, "", addressKeyAccented);
                    addressKey = TextNormalizer.replaceFromRight(addressKey, divKw, "");
                    if (tmpHiddenKeyword != null) {
                        addressKey = restoreHiddenKeyword(addressKey, tmpHiddenKeyword);
                        tmpHiddenKeyword = null;
                    }
                    districtKey = resolveDividedDistrict(provinceDivided.path(divKey).path("districts"), addressKey);
                }
            } else if (districtKey != null && provinceDivided.has(districtKey)) {
                String divKey = districtKey;
                districtKey = null;
                if (tmpHiddenKeyword != null) {
                    addressKey = restoreHiddenKeyword(addressKey, tmpHiddenKeyword);
                    tmpHiddenKeyword = null;
                }
                districtKey = resolveDividedDistrict(provinceDivided.path(divKey).path("districts"), addressKey);
            }

            if (districtKey != null && dictDistrict.has(districtKey)) {
                JsonNode d = dictDistrict.path(districtKey);
                unit.setDistrictKey(districtKey);
                unit.setDistrict(text(d, "district"));
                unit.setShortDistrict(text(d, "districtShort"));
                unit.setDistrictType(text(d, "districtType"));
                unit.setDistrictCode(code(d, "districtCode"));
                unit.setLatitude(dbl(d, "districtLat"));
                unit.setLongitude(dbl(d, "districtLon"));
            }
        }

        if (level == 3 && districtKey != null && provinceKey != null) {
            if (tmpHiddenKeyword != null) {
                addressKey = restoreHiddenKeyword(addressKey, tmpHiddenKeyword);
            }
            JsonNode noAcc = root.path("DICT_PROVINCE_DISTRICT_WARD_NO_ACCENTED").path(provinceKey).path(districtKey);
            JsonNode acc = root.path("DICT_PROVINCE_DISTRICT_WARD_ACCENTED").path(provinceKey).path(districtKey);
            JsonNode shortAcc = root.path("DICT_PROVINCE_DISTRICT_WARD_SHORT_ACCENTED").path(provinceKey).path(districtKey);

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

        boolean specialZone = districtKey != null && (
                districtKey.equals("huyenbachlongvi") || districtKey.equals("huyenconco")
                        || districtKey.equals("huyenhoangsa") || districtKey.equals("huyenlyson")
                        || districtKey.equals("huyencondao"));
        if (keepStreet && (wardKey != null || countComma(addressKey) >= 3 || specialZone)) {
            unit.setStreet(TextNormalizer.extractStreet(normalized, addressKey, wardKeyword));
        }
        return unit;
    }

    private static String hiddenPlaceholder(String keyword) {
        return String.valueOf(HIDDEN_PLACEHOLDER_CHAR).repeat(keyword.length());
    }

    private static String restoreHiddenKeyword(String addressKey, String keyword) {
        return addressKey.replace(hiddenPlaceholder(keyword), keyword);
    }

    private String resolveDividedDistrict(JsonNode districts, String addressKey) {
        Pattern wardPat = ParserDataStore.buildKeywordPattern(districts, "wardKeywords");
        String wardKw = ParserDataStore.findRightmostMatch(wardPat, addressKey);
        String byWard = ParserDataStore.findKeyByKeyword(districts, "wardKeywords", wardKw);
        if (byWard != null) return byWard;
        Iterator<Map.Entry<String, JsonNode>> it = districts.fields();
        while (it.hasNext()) {
            Map.Entry<String, JsonNode> e = it.next();
            if (e.getValue().path("districtDefault").asBoolean(false)) {
                return e.getKey();
            }
        }
        return null;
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
