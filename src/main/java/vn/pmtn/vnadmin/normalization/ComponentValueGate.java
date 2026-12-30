package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Post-parse quality gate for library identity values. Does not repair dirty text;
 * a failed check becomes {@link WarningCode#COMPONENT_VALUE_IMPURE} and blocks NORMALIZED.
 */
public final class ComponentValueGate {

    private static final Set<ComponentType> SCOPE = EnumSet.of(
            ComponentType.URBAN_AREA, ComponentType.BUILDING, ComponentType.TOWER,
            ComponentType.BLOCK, ComponentType.STAIRCASE);
    private static final Set<ComponentType> TOWER_LIKE = EnumSet.of(ComponentType.BUILDING, ComponentType.TOWER);
    private static final String EDGE_PUNCT = "-.,;:";
    private static final Pattern UNIT_CODE_PREFIX = Pattern.compile("^\\d{3,4}\\s+\\S");
    private static final List<String> OPERATIONAL_NOTES = List.of(
            "lay mau", "duoi sanh", "o sanh", "goi anh", "goi chi", "sdt");

    private ComponentValueGate() {}

    public static Optional<String> inspect(RecognizedComponent component, VadsRules rules) {
        if (component == null || component.type() == null || !SCOPE.contains(component.type())) {
            return Optional.empty();
        }
        String value = component.value();
        if (value == null) return Optional.empty();
        String trimmed = value.trim();
        if (trimmed.isEmpty()) return Optional.empty();

        if (hasEdgePunctuation(trimmed)) {
            return Optional.of("V1");
        }
        String folded = VadsText.foldKey(trimmed);
        if (containsOperationalNote(folded)) {
            return Optional.of("V2");
        }
        if (component.type() == ComponentType.URBAN_AREA && UNIT_CODE_PREFIX.matcher(trimmed).find()) {
            return Optional.of("V3");
        }
        if (TOWER_LIKE.contains(component.type()) && endsWithUrbanBrandPrefix(folded, rules)) {
            return Optional.of("V4");
        }
        if (TOWER_LIKE.contains(component.type()) && trimmed.contains(" - ")) {
            return Optional.of("V5");
        }
        return Optional.empty();
    }

    public static List<VadsWarning> inspectAll(List<RecognizedComponent> components, VadsRules rules) {
        if (components == null || components.isEmpty()) return List.of();
        List<VadsWarning> warnings = new ArrayList<>();
        for (RecognizedComponent c : components) {
            Optional<String> hit = inspect(c, rules);
            if (hit.isEmpty()) continue;
            warnings.add(VadsWarning.of(WarningCode.COMPONENT_VALUE_IMPURE, VadsAddressNormalizer.DETAIL_FIELD,
                    c.value(), hit.get()));
        }
        return List.copyOf(warnings);
    }

    private static boolean hasEdgePunctuation(String trimmed) {
        char first = trimmed.charAt(0);
        char last = trimmed.charAt(trimmed.length() - 1);
        return EDGE_PUNCT.indexOf(first) >= 0 || EDGE_PUNCT.indexOf(last) >= 0;
    }

    public static boolean looksLikeOperationalNote(String text) {
        return containsOperationalNote(VadsText.foldKey(text));
    }

    private static boolean containsOperationalNote(String folded) {
        if (folded == null || folded.isEmpty()) return false;
        for (String note : OPERATIONAL_NOTES) {
            if (folded.contains(note)) return true;
        }
        return false;
    }

    /**
     * BUILDING/TOWER whose folded value ends with an urban brand and still has a non-empty prefix.
     * The brand alone ({@code Times City}) stays pure.
     */
    private static boolean endsWithUrbanBrandPrefix(String folded, VadsRules rules) {
        if (rules == null || folded == null || folded.isEmpty()) return false;
        for (String brand : rules.urbanAreaBrands()) {
            if (brand == null || brand.isEmpty()) continue;
            if (folded.equals(brand)) return false;
            if (folded.endsWith(" " + brand)) {
                String prefix = folded.substring(0, folded.length() - brand.length()).trim();
                return !prefix.isEmpty();
            }
        }
        return false;
    }
}
