package vn.pmtn.vnadmin.address;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.KeywordRule;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/** Lightweight role detection for autocomplete. Does not run full VADS normalize. */
public final class AutocompleteQueryParser {

    private static final Set<ComponentType> BUILDING_SEARCH = EnumSet.of(
            ComponentType.BUILDING, ComponentType.TOWER, ComponentType.BLOCK);
    private static final Set<ComponentType> ADDRESS_ONLY = EnumSet.of(
            ComponentType.HOUSE_NUMBER, ComponentType.UNIT, ComponentType.ROOM,
            ComponentType.FLOOR, ComponentType.BED, ComponentType.KIOSK, ComponentType.STAIRCASE);
    private static final Set<ComponentType> BUILDING_CONTEXT = EnumSet.of(
            ComponentType.UNIT, ComponentType.ROOM, ComponentType.FLOOR, ComponentType.BED,
            ComponentType.KIOSK, ComponentType.STAIRCASE, ComponentType.BLOCK,
            ComponentType.BUILDING, ComponentType.TOWER);
    private static final Set<ComponentType> SPLIT_TYPES = EnumSet.of(
            ComponentType.UNIT, ComponentType.ROOM, ComponentType.FLOOR, ComponentType.BED,
            ComponentType.HOUSE_NUMBER, ComponentType.ALLEY, ComponentType.LANE,
            ComponentType.KILOMETER_MARKER, ComponentType.BUILDING, ComponentType.TOWER,
            ComponentType.STREET, ComponentType.URBAN_AREA, ComponentType.HAMLET);
    private static final Set<ComponentType> CODE_VALUE_TYPES = EnumSet.of(
            ComponentType.HOUSE_NUMBER, ComponentType.UNIT, ComponentType.ROOM, ComponentType.FLOOR,
            ComponentType.BED, ComponentType.ALLEY, ComponentType.LANE, ComponentType.KILOMETER_MARKER);
    private static final Set<String> SKIP_SPLIT_KEYWORDS = Set.of("nhà", "căn", "khu", "tổ");

    private final VadsRules rules;

    public AutocompleteQueryParser(VadsRules rules) {
        this.rules = rules;
    }

    public ParsedQuery parse(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        String prepared = AddressAutocompleteService.canonicalSearchText(collapseSpaces(query));
        List<String> parts = split(prepared).stream().map(this::canonicalizeSegment).toList();
        String canonical = String.join(", ", parts);
        if (parts.isEmpty()) {
            return new ParsedQuery(query, canonical, "", canonical, null, false, false);
        }
        String fragment = parts.get(parts.size() - 1);
        String prefix = parts.size() == 1 ? "" : String.join(", ", parts.subList(0, parts.size() - 1));
        ComponentType previous = parts.size() == 1 ? null : classify(parts.get(parts.size() - 2), null);
        ComponentType type = classify(fragment, previous);
        boolean unlabeled = type == null;
        boolean buildingSearch = type != null && BUILDING_SEARCH.contains(type);
        boolean componentSearch = type != null && !ADDRESS_ONLY.contains(type) && !buildingSearch;
        return new ParsedQuery(query, canonical, prefix, fragment, type, unlabeled, buildingSearch || unlabeled,
                componentSearch || unlabeled);
    }

    String canonicalizeSegment(String segment) {
        String text = AddressAutocompleteService.canonicalSearchText(segment == null ? "" : segment.trim());
        if (text.isBlank()) return text;
        if (startsWithSn(text)) {
            String rest = text.replaceFirst("(?i)^sn\\s*", "").trim();
            return rest.isEmpty() ? "Số" : "Số " + rest;
        }
        KeywordRule keyword = matchKeyword(text);
        if (keyword == null || keyword.label() == null || keyword.label().isBlank()) {
            return text;
        }
        String matched = matchedKeywordPrefix(text, keyword);
        if (matched == null) return text;
        String rest = text.substring(matched.length()).trim();
        return rest.isEmpty() ? keyword.label() : keyword.label() + " " + rest;
    }

    private String matchedKeywordPrefix(String text, KeywordRule keyword) {
        if (keywordAtStart(text, keyword.text())) return text.substring(0, keyword.text().length());
        if (keyword.label() != null && keywordAtStart(text, keyword.label())) {
            return text.substring(0, keyword.label().length());
        }
        return null;
    }

    ComponentType classify(String fragment, ComponentType previous) {
        if (fragment == null || fragment.isBlank()) return null;
        String text = fragment.trim();
        if (startsWithSn(text)) return ComponentType.HOUSE_NUMBER;
        KeywordRule keyword = matchKeyword(text);
        if (keyword != null) return keyword.type();
        if (previous != null && previous.opensStreetContext()) return ComponentType.STREET;
        if (previous != null && BUILDING_CONTEXT.contains(previous)) return ComponentType.BUILDING;
        return null;
    }

    private KeywordRule matchKeyword(String fragment) {
        String canonical = AddressAutocompleteService.canonicalSearchText(fragment);
        for (KeywordRule rule : rules.keywords()) {
            if (keywordAtStart(canonical, rule.text()) || keywordAtStart(canonical, rule.label())) {
                return rule;
            }
        }
        return null;
    }

    static boolean keywordAtStart(String text, String keyword) {
        if (text == null || keyword == null || keyword.isBlank()) return false;
        String left = text.trim();
        String key = keyword.trim();
        if (left.length() < key.length()) return false;
        String head = left.substring(0, key.length());
        if (!head.equalsIgnoreCase(key)
                && !(VadsText.fold(head).equals(VadsText.fold(key))
                && VadsText.marks(head).equals(VadsText.marks(key)))) {
            return false;
        }
        if (left.length() == key.length()) return true;
        char next = left.charAt(key.length());
        return !Character.isLetterOrDigit(next);
    }

    private static boolean startsWithSn(String text) {
        String fold = VadsText.fold(text);
        return fold.equals("sn") || fold.startsWith("sn ") || (fold.startsWith("sn") && fold.length() > 2
                && Character.isDigit(fold.charAt(2)));
    }

    List<String> split(String text) {
        List<String> parts = new ArrayList<>();
        if (text == null || text.isBlank()) return parts;
        for (String part : text.split(",")) {
            String trimmed = collapseSpaces(part);
            if (!trimmed.isEmpty()) parts.addAll(splitSegment(trimmed));
        }
        return parts;
    }

    private List<String> splitSegment(String text) {
        List<String> parts = new ArrayList<>();
        String remaining = text;
        while (!remaining.isBlank()) {
            Peeled peeled = peel(remaining);
            if (peeled.component().isBlank()) {
                parts.add(remaining);
                break;
            }
            parts.add(peeled.component());
            remaining = peeled.rest();
        }
        return parts;
    }

    private Peeled peel(String text) {
        String remaining = collapseSpaces(text);
        if (startsWithSn(remaining)) {
            int end = consumeSn(remaining);
            end = consumeCodeTokens(remaining, end);
            return cut(remaining, end);
        }
        KeywordRule keyword = splitKeywordAt(remaining, 0);
        if (keyword != null) {
            int end = matchedSplitKeywordLength(remaining, keyword);
            if (CODE_VALUE_TYPES.contains(keyword.type())) {
                end = consumeCodeTokens(remaining, end);
            } else {
                int next = nextSplitKeywordIndex(remaining, end);
                end = next < 0 ? remaining.length() : next;
            }
            return cut(remaining, end);
        }
        int next = nextSplitKeywordIndex(remaining, 1);
        if (next > 0) return cut(remaining, next);
        return new Peeled(remaining, "");
    }

    private static Peeled cut(String text, int end) {
        int index = Math.min(Math.max(end, 0), text.length());
        String component = collapseSpaces(text.substring(0, index));
        String rest = collapseSpaces(text.substring(index));
        if (component.isBlank()) return new Peeled(text, "");
        return new Peeled(component, rest);
    }

    private int consumeSn(String text) {
        if (text.length() >= 2 && text.regionMatches(true, 0, "sn", 0, 2)) {
            int i = 2;
            while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
            return i;
        }
        return 0;
    }

    private static int consumeCodeTokens(String text, int from) {
        int i = from;
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        int consumed = from;
        while (i < text.length()) {
            int start = i;
            while (i < text.length() && !Character.isWhitespace(text.charAt(i))) i++;
            String token = text.substring(start, i);
            if (!containsDigit(token)) break;
            consumed = i;
            while (i < text.length() && Character.isWhitespace(text.charAt(i))) i++;
        }
        return consumed == from ? from : consumed;
    }

    private KeywordRule splitKeywordAt(String text, int index) {
        if (index < 0 || index >= text.length()) return null;
        String slice = text.substring(index);
        String canonical = AddressAutocompleteService.canonicalSearchText(slice);
        for (KeywordRule rule : rules.keywords()) {
            if (!usableSplitKeyword(rule)) continue;
            if (keywordAtStart(canonical, rule.text()) || keywordAtStart(canonical, rule.label())) {
                return rule;
            }
        }
        return null;
    }

    private int matchedSplitKeywordLength(String text, KeywordRule keyword) {
        String canonical = AddressAutocompleteService.canonicalSearchText(text);
        if (keywordAtStart(canonical, keyword.text())) return keyword.text().length();
        if (keyword.label() != null && keywordAtStart(canonical, keyword.label())) {
            return keyword.label().length();
        }
        return 0;
    }

    private int nextSplitKeywordIndex(String text, int from) {
        for (int i = Math.max(from, 1); i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i - 1))) continue;
            if (splitKeywordAt(text, i) != null) return i;
        }
        return -1;
    }

    private static boolean usableSplitKeyword(KeywordRule rule) {
        if (rule == null || !SPLIT_TYPES.contains(rule.type())) return false;
        String text = rule.text() == null ? "" : rule.text().trim().toLowerCase();
        String label = rule.label() == null ? "" : rule.label().trim().toLowerCase();
        return !SKIP_SPLIT_KEYWORDS.contains(text) && !SKIP_SPLIT_KEYWORDS.contains(label);
    }

    private static boolean containsDigit(String token) {
        for (int i = 0; i < token.length(); i++) {
            if (Character.isDigit(token.charAt(i))) return true;
        }
        return false;
    }

    static String collapseSpaces(String text) {
        if (text == null || text.isBlank()) return "";
        return text.trim().replaceAll("\\s+", " ");
    }

    private record Peeled(String component, String rest) {}

    public record ParsedQuery(
            String rawQuery,
            String canonicalQuery,
            String prefix,
            String fragment,
            ComponentType fragmentType,
            boolean unlabeled,
            boolean searchBuildings,
            boolean searchComponents) {

        public ParsedQuery(String rawQuery, String canonicalQuery, String prefix, String fragment,
                           ComponentType fragmentType, boolean unlabeled, boolean searchBuildings) {
            this(rawQuery, canonicalQuery, prefix, fragment, fragmentType, unlabeled, searchBuildings, false);
        }

        public String source() {
            if (fragmentType == null) return null;
            if (BUILDING_SEARCH.contains(fragmentType) || fragmentType == ComponentType.URBAN_AREA) {
                return fragmentType == ComponentType.URBAN_AREA ? "URBAN_AREA" : "BUILDING";
            }
            return fragmentType.name();
        }

        public String componentTypeName() {
            if (fragmentType == ComponentType.URBAN_AREA) return "PROJECT";
            if (fragmentType == ComponentType.STAIRCASE) return "UNIT_BLOCK";
            return fragmentType == null ? null : fragmentType.name();
        }

        public boolean addressOnlyFragment() {
            return fragmentType != null && ADDRESS_ONLY.contains(fragmentType);
        }
    }
}
