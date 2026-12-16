package vn.pmtn.vnadmin.normalization.rules;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.text.TextForm;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Validated, immutable VADS rule set. Build through {@link VadsRuleLoader}. */
public final class VadsRules {

    private final String standard;
    private final String standardVersion;
    private final String rulesVersion;
    private final String abbreviationsVersion;
    private final String country;
    private final boolean includeCountryInAddress;
    private final Map<ComponentType, ComponentRule> components;
    private final List<KeywordRule> keywords;
    private final List<AbbreviationRule> abbreviations;
    private final List<AdminPrefixRule> adminPrefixes;
    private final Map<String, String> provinceAliases;
    private final Set<String> keywordLastTokenFolds;
    private final Map<String, StreetLabelRule> streetLabelsByFold;
    private final List<String> urbanAreaBrands;
    private final Set<String> stopWords;

    VadsRules(String standard, String standardVersion, String rulesVersion, String abbreviationsVersion,
              String country, boolean includeCountryInAddress, Map<ComponentType, ComponentRule> components,
              List<KeywordRule> keywords, List<AbbreviationRule> abbreviations, List<AdminPrefixRule> adminPrefixes,
              Map<String, String> provinceAliases, Set<String> keywordLastTokenFolds,
              Map<String, StreetLabelRule> streetLabelsByFold, List<String> urbanAreaBrands,
              Set<String> stopWords) {
        this.stopWords = Set.copyOf(stopWords);
        this.standard = standard;
        this.standardVersion = standardVersion;
        this.rulesVersion = rulesVersion;
        this.abbreviationsVersion = abbreviationsVersion;
        this.country = country;
        this.includeCountryInAddress = includeCountryInAddress;
        this.components = Collections.unmodifiableMap(new EnumMap<>(components));
        this.keywords = List.copyOf(keywords);
        this.abbreviations = List.copyOf(abbreviations);
        this.adminPrefixes = List.copyOf(adminPrefixes);
        this.provinceAliases = Map.copyOf(provinceAliases);
        this.keywordLastTokenFolds = Set.copyOf(keywordLastTokenFolds);
        this.streetLabelsByFold = Map.copyOf(streetLabelsByFold);
        this.urbanAreaBrands = List.copyOf(urbanAreaBrands);
    }

    public String standard() { return standard; }
    public String standardVersion() { return standardVersion; }
    public String rulesVersion() { return rulesVersion; }
    public String abbreviationsVersion() { return abbreviationsVersion; }
    public String country() { return country; }
    public boolean includeCountryInAddress() { return includeCountryInAddress; }
    public Map<ComponentType, ComponentRule> components() { return components; }

    /** All component keywords, longest (most tokens) first. */
    public List<KeywordRule> keywords() { return keywords; }

    /** Admin prefixes, longest first. */
    public List<AdminPrefixRule> adminPrefixes() { return adminPrefixes; }

    public List<AbbreviationRule> abbreviations() { return abbreviations; }

    public ComponentRule component(ComponentType type) {
        return components.get(type);
    }

    public int order(ComponentType type) {
        return components.get(type).order();
    }

    public AbbreviationRule abbreviation(TextForm word) {
        for (AbbreviationRule rule : abbreviations) {
            if (word.matchAgainst(rule.form()) != TextForm.Match.NONE) return rule;
        }
        return null;
    }

    /** New province code for an alias such as "hcm", given as a {@code VadsText.foldKey}. */
    public String provinceCodeForAlias(String foldKey) {
        return provinceAliases.get(foldKey);
    }

    /** Folded last word of every keyword; a name right after one belongs to that keyword ("Đường Hà Nội"). */
    public boolean isKeywordTail(String fold) {
        return keywordLastTokenFolds.contains(fold);
    }

    /**
     * Verified street type of {@code streetName} in the given province (Hà Nội Old Quarter → {@code Phố}).
     * {@code null} when the street is not in that province's dictionary.
     */
    public StreetLabelRule streetLabel(String provinceCode, String streetName) {
        if (provinceCode == null || streetName == null || streetName.isBlank()) return null;
        return streetLabelsByFold.get(streetLookupKey(provinceCode, streetName));
    }

    /** Province + fold + tone-mark signature so {@code Hàng Giấy} and {@code Hàng Giầy} stay distinct. */
    public static String streetLookupKey(String provinceCode, String streetName) {
        return provinceCode + "|" + VadsText.foldKey(streetName) + "#" + VadsText.marks(streetName);
    }

    /** Address prepositions ("tại", "gần", "near"…) given as a {@code VadsText.foldKey}; never component values. */
    public boolean isStopWord(String foldKey) {
        return stopWords.contains(foldKey);
    }

    /** Folded urban-complex brand phrases, longest first (e.g. {@code vinhomes ocean park}). */
    public List<String> urbanAreaBrands() {
        return urbanAreaBrands;
    }
}
