package vn.pmtn.vnadmin.normalization.rules;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import vn.pmtn.vnadmin.normalization.text.TextForm;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Loads and validates the VADS rule files. Any inconsistency fails fast with {@link VadsRulesException}. */
public final class VadsRuleLoader {

    public static final String DEFAULT_RULES = "vads/vads-1.0-rules.json";
    public static final String DEFAULT_ABBREVIATIONS = "vads/vads-1.0-abbreviations.json";

    private static final String STANDARD = "VADS";
    private static final String STANDARD_VERSION = "1.0";

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES);

    private VadsRuleLoader() {}

    public static VadsRules loadDefault() {
        return load(new ClassPathResource(DEFAULT_RULES), new ClassPathResource(DEFAULT_ABBREVIATIONS));
    }

    public static VadsRules load(Resource rulesResource, Resource abbreviationsResource) {
        RawRules raw = read(rulesResource, RawRules.class);
        RawAbbreviations rawAbbr = read(abbreviationsResource, RawAbbreviations.class);
        String rulesSource = rulesResource.getDescription();
        String abbrSource = abbreviationsResource.getDescription();

        checkHeader(rulesSource, raw.standard(), raw.standardVersion(), raw.rulesVersion());
        checkHeader(abbrSource, rawAbbr.standard(), rawAbbr.standardVersion(), rawAbbr.abbreviationsVersion());
        require(notBlank(raw.country()), rulesSource, "country is required");

        Map<ComponentType, ComponentRule> components = buildComponents(rulesSource, raw.components());
        List<KeywordRule> keywords = new ArrayList<>();
        Map<String, KeywordRule> bySignature = new HashMap<>();
        Set<String> tailFolds = new HashSet<>();
        for (ComponentRule component : components.values()) {
            for (KeywordRule keyword : component.keywords()) {
                KeywordRule existing = bySignature.putIfAbsent(keyword.signature(), keyword);
                require(existing == null, rulesSource, "duplicate keyword '" + keyword.text() + "' in "
                        + keyword.type() + (existing == null ? "" : " and " + existing.type()));
                keywords.add(keyword);
                tailFolds.add(keyword.tokens().get(keyword.tokens().size() - 1).fold());
            }
        }
        keywords.sort(Comparator.comparingInt((KeywordRule k) -> k.tokens().size()).reversed());

        List<AbbreviationRule> abbreviations = buildAbbreviations(abbrSource, rawAbbr.entries(), bySignature);
        List<AdminPrefixRule> adminPrefixes = buildAdminPrefixes(rulesSource, raw.adminPrefixes());
        Map<String, String> aliases = buildAliases(rulesSource, raw.provinceAliases());
        Map<String, StreetLabelRule> streetLabels = buildStreetLabels(rulesSource, raw.streetLabels());
        List<String> urbanBrands = buildUrbanAreaBrands(rulesSource, raw.urbanAreaBrands());

        return new VadsRules(raw.standard(), raw.standardVersion(), raw.rulesVersion(),
                rawAbbr.abbreviationsVersion(), raw.country(), Boolean.TRUE.equals(raw.includeCountryInAddress()),
                components, keywords, abbreviations, adminPrefixes, aliases, tailFolds, streetLabels, urbanBrands,
                buildStopWords(rulesSource, raw.stopWords()));
    }

    private static Set<String> buildStopWords(String source, List<String> rawStopWords) {
        if (rawStopWords == null || rawStopWords.isEmpty()) return Set.of();
        Set<String> folded = new HashSet<>();
        for (String raw : rawStopWords) {
            require(notBlank(raw), source, "stopWords entry is blank");
            String key = VadsText.foldKey(raw);
            require(!key.isEmpty(), source, "stopWords fold empty for '" + raw + "'");
            folded.add(key);
        }
        return folded;
    }

    private static List<String> buildUrbanAreaBrands(String source, List<String> rawBrands) {
        if (rawBrands == null || rawBrands.isEmpty()) return List.of();
        List<String> folded = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String raw : rawBrands) {
            require(notBlank(raw), source, "urbanAreaBrands entry is blank");
            String key = VadsText.foldKey(raw);
            require(!key.isEmpty(), source, "urbanAreaBrands fold empty for '" + raw + "'");
            require(seen.add(key), source, "duplicate urbanAreaBrands '" + raw + "'");
            folded.add(key);
        }
        folded.sort(Comparator.comparingInt(String::length).reversed());
        return folded;
    }

    private static Map<String, StreetLabelRule> buildStreetLabels(String source, List<RawStreetLabel> rawGroups) {
        if (rawGroups == null || rawGroups.isEmpty()) return Map.of();
        Map<String, StreetLabelRule> result = new HashMap<>();
        for (RawStreetLabel group : rawGroups) {
            require(group.provinceCode() != null && group.provinceCode().matches("\\d{2}"), source,
                    "streetLabels.provinceCode must be a 2-digit province code: " + group.provinceCode());
            require(notBlank(group.label()), source, "streetLabels.label is required for province "
                    + group.provinceCode());
            require(group.names() != null && !group.names().isEmpty(), source,
                    "streetLabels.names are empty for province " + group.provinceCode());
            for (String rawName : group.names()) {
                require(notBlank(rawName), source, "blank streetLabels name for province " + group.provinceCode());
                String name = rawName.trim();
                require(!VadsText.foldKey(name).isEmpty(), source,
                        "streetLabels name is empty after fold: '" + name + "'");
                String key = VadsRules.streetLookupKey(group.provinceCode(), name);
                StreetLabelRule previous = result.putIfAbsent(key,
                        new StreetLabelRule(group.provinceCode(), name, group.label().trim(), key));
                require(previous == null, source, "duplicate streetLabels name '" + name + "' in province "
                        + group.provinceCode());
            }
        }
        return result;
    }

    private static Map<ComponentType, ComponentRule> buildComponents(String source, List<RawComponent> rawComponents) {
        require(rawComponents != null && !rawComponents.isEmpty(), source, "components are required");
        Map<ComponentType, ComponentRule> result = new EnumMap<>(ComponentType.class);
        Set<Integer> orders = new HashSet<>();
        for (RawComponent rc : rawComponents) {
            require(rc.type() != null, source, "component type is required");
            String where = "component " + rc.type();
            require(!result.containsKey(rc.type()), source, "duplicate " + where);
            require(rc.order() != null && rc.order() > 0, source, where + ": order must be positive");
            require(orders.add(rc.order()), source, where + ": duplicate order " + rc.order());
            require(rc.valueKind() != null, source, where + ": valueKind is required");
            boolean preserveKeyword = Boolean.TRUE.equals(rc.preserveKeywordText());
            require(rc.label() != null && (preserveKeyword || !rc.label().isBlank()), source,
                    where + ": label is required unless preserveKeywordText");
            require(rc.keywords() != null && !rc.keywords().isEmpty(), source, where + ": keywords are required");

            List<KeywordRule> keywords = new ArrayList<>();
            for (RawKeyword rk : rc.keywords()) {
                require(notBlank(rk.text()), source, where + ": keyword text is required");
                ValueKind kind = rk.valueKind() != null ? rk.valueKind() : rc.valueKind();
                FoldMatch fold = rk.foldMatch() != null ? rk.foldMatch() : FoldMatch.DEFAULT;
                if (fold == FoldMatch.DEFAULT) {
                    fold = kind == ValueKind.NUMBER_OR_NAME ? FoldMatch.NUMERIC_VALUE_ONLY : FoldMatch.ALWAYS;
                }
                boolean prefixAllowed = rk.prefixAllowed() == null || rk.prefixAllowed();
                boolean suffixAllowed = Boolean.TRUE.equals(rk.suffixAllowed());
                require(prefixAllowed || suffixAllowed, source,
                        where + ": keyword '" + rk.text() + "' must allow prefix or suffix use");
                keywords.add(new KeywordRule(rc.type(), rk.text().trim(), forms(rk.text()),
                        rk.label() != null ? rk.label() : rc.label(), kind, fold,
                        Boolean.TRUE.equals(rk.segmentStartOnly()), prefixAllowed, suffixAllowed, preserveKeyword));
            }
            result.put(rc.type(), new ComponentRule(rc.type(), rc.order(), rc.label(), rc.valueKind(),
                    preserveKeyword, Boolean.TRUE.equals(rc.preserveValueCase()), List.copyOf(keywords)));
        }
        Set<ComponentType> missing = EnumSet.allOf(ComponentType.class);
        missing.removeAll(result.keySet());
        require(missing.isEmpty(), source, "fixed order must cover every component type, missing " + missing);
        return result;
    }

    private static List<AbbreviationRule> buildAbbreviations(String source, List<RawAbbreviation> entries,
                                                             Map<String, KeywordRule> keywordSignatures) {
        require(entries != null, source, "entries are required");
        List<AbbreviationRule> result = new ArrayList<>();
        Set<String> folds = new HashSet<>();
        for (RawAbbreviation entry : entries) {
            require(notBlank(entry.abbr()), source, "abbr is required");
            String where = "abbreviation '" + entry.abbr() + "'";
            require(!entry.abbr().trim().contains(" "), source, where + ": must be a single word");
            TextForm form = VadsText.form(entry.abbr().trim());
            require(folds.add(form.fold()), source, "duplicate " + where
                    + " (model alternative meanings as senses of one entry)");
            require(!keywordSignatures.containsKey(form.signature()), source, where + " collides with a keyword");
            List<RawSense> rawSenses = entry.senses() == null ? List.of() : entry.senses();
            List<String> ambiguousWith = entry.ambiguousWith() == null ? List.of() : List.copyOf(entry.ambiguousWith());
            boolean conditional = rawSenses.stream().anyMatch(s -> s.when() != SenseCondition.ANY);
            require(!(rawSenses.isEmpty() || rawSenses.size() > 1 || conditional) || !ambiguousWith.isEmpty(), source,
                    where + ": conditional, multi-sense or sense-less abbreviations must list ambiguousWith");
            List<AbbreviationSense> senses = new ArrayList<>();
            for (RawSense rs : rawSenses) {
                require(rs.when() != null && rs.type() != null && notBlank(rs.label()), source,
                        where + ": every sense needs when, type and label");
                senses.add(new AbbreviationSense(rs.when(), rs.type(), rs.label(), Boolean.TRUE.equals(rs.keepPrefix())));
            }
            result.add(new AbbreviationRule(entry.abbr().trim(), form, List.copyOf(senses), ambiguousWith));
        }
        return result;
    }

    private static List<AdminPrefixRule> buildAdminPrefixes(String source, List<RawAdminPrefix> rawPrefixes) {
        require(rawPrefixes != null && !rawPrefixes.isEmpty(), source, "adminPrefixes are required");
        List<AdminPrefixRule> result = new ArrayList<>();
        Set<String> signatures = new HashSet<>();
        for (RawAdminPrefix rp : rawPrefixes) {
            require(notBlank(rp.text()) && rp.level() != null, source, "admin prefix needs text and level");
            List<TextForm> tokens = forms(rp.text());
            String signature = tokens.stream().map(TextForm::signature).reduce("", (a, b) -> a + " " + b);
            require(signatures.add(signature), source, "duplicate admin prefix '" + rp.text() + "'");
            result.add(new AdminPrefixRule(rp.text().trim(), tokens, rp.level(), Boolean.TRUE.equals(rp.abbreviated())));
        }
        result.sort(Comparator.comparingInt((AdminPrefixRule p) -> p.tokens().size()).reversed());
        return result;
    }

    private static Map<String, String> buildAliases(String source, Map<String, List<String>> rawAliases) {
        Map<String, String> result = new HashMap<>();
        if (rawAliases == null) return result;
        for (Map.Entry<String, List<String>> e : rawAliases.entrySet()) {
            require(e.getKey() != null && e.getKey().matches("\\d{2}"), source,
                    "province alias key must be a 2-digit province code: " + e.getKey());
            require(e.getValue() != null && !e.getValue().isEmpty(), source, "aliases for " + e.getKey() + " are empty");
            for (String alias : e.getValue()) {
                require(notBlank(alias), source, "blank alias for province " + e.getKey());
                String previous = result.put(VadsText.foldKey(alias), e.getKey());
                require(previous == null, source, "alias '" + alias + "' is assigned to several provinces");
            }
        }
        return result;
    }

    private static List<TextForm> forms(String text) {
        List<TextForm> tokens = new ArrayList<>();
        for (String word : text.trim().split("\\s+")) tokens.add(VadsText.form(word));
        return List.copyOf(tokens);
    }

    private static void checkHeader(String source, String standard, String version, String fileVersion) {
        require(STANDARD.equals(standard), source, "standard must be " + STANDARD);
        require(STANDARD_VERSION.equals(version), source, "standardVersion must be " + STANDARD_VERSION);
        require(notBlank(fileVersion), source, "file version is required");
    }

    private static <T> T read(Resource resource, Class<T> type) {
        try (InputStream in = resource.getInputStream()) {
            return MAPPER.readValue(in, type);
        } catch (IOException ex) {
            throw new VadsRulesException("Cannot read VADS rules from " + resource.getDescription() + ": "
                    + ex.getMessage(), ex);
        }
    }

    private static void require(boolean condition, String source, String message) {
        if (!condition) throw new VadsRulesException("Invalid VADS rules (" + source + "): " + message);
    }

    private static boolean notBlank(String s) {
        return s != null && !s.isBlank();
    }

    record RawRules(String standard, String standardVersion, String rulesVersion, String country,
                    Boolean includeCountryInAddress, List<RawComponent> components,
                    List<RawAdminPrefix> adminPrefixes, Map<String, List<String>> provinceAliases,
                    List<RawStreetLabel> streetLabels, List<String> urbanAreaBrands,
                    List<String> stopWords) {}

    record RawStreetLabel(String provinceCode, String label, List<String> names) {}

    record RawComponent(ComponentType type, Integer order, String label, ValueKind valueKind,
                        Boolean preserveKeywordText, Boolean preserveValueCase, List<RawKeyword> keywords) {}

    record RawKeyword(String text, String label, ValueKind valueKind, FoldMatch foldMatch, Boolean segmentStartOnly,
                      Boolean prefixAllowed, Boolean suffixAllowed) {}

    record RawAdminPrefix(String text, AdminPrefixLevel level, Boolean abbreviated) {}

    record RawAbbreviations(String standard, String standardVersion, String abbreviationsVersion,
                            List<RawAbbreviation> entries) {}

    record RawAbbreviation(String abbr, List<RawSense> senses, List<String> ambiguousWith) {}

    record RawSense(SenseCondition when, ComponentType type, String label, Boolean keepPrefix) {}
}
