package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import vn.pmtn.vnadmin.normalization.parse.VadsComponentRecognizer;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.text.VadsText;

/**
 * Detects and resolves duplicate address components by semantic role, normalized value, and raw span —
 * not by {@code componentType count > 1}.
 *
 * <p>Group A: exact semantic duplicates are merged (keep canonical, drop extras, no blocking warning).
 * Group B: same-span / equivalent-role candidates prefer specialized source over generic inference.
 * Group C: remaining same-role / different-value conflicts emit blocking {@link WarningCode#DUPLICATE_COMPONENT}.
 */
public final class DuplicateComponentResolver {

    private static final String FIELD = VadsComponentRecognizer.FIELD;

    public record Result(List<RecognizedComponent> components, List<VadsWarning> warnings) {}

    private DuplicateComponentResolver() {}

    public static Result resolve(List<RecognizedComponent> input) {
        if (input == null || input.isEmpty()) {
            return new Result(List.of(), List.of());
        }

        List<RecognizedComponent> kept = new ArrayList<>(input.size());
        Set<Integer> dropped = new HashSet<>();
        List<VadsWarning> warnings = new ArrayList<>();

        Map<ComponentType, List<Integer>> byType = new EnumMap<>(ComponentType.class);
        for (int i = 0; i < input.size(); i++) {
            byType.computeIfAbsent(input.get(i).type(), t -> new ArrayList<>()).add(i);
        }

        for (Map.Entry<ComponentType, List<Integer>> e : byType.entrySet()) {
            List<Integer> indexes = e.getValue();
            if (indexes.size() < 2) continue;

            // Group A/B: merge only when same semantic role AND same compare key
            // (Toà A ≠ Chung cư A even though both values fold to "a").
            Map<String, List<Integer>> byRoleAndValue = new LinkedHashMap<>();
            for (int idx : indexes) {
                RecognizedComponent c = input.get(idx);
                String key = semanticRole(c) + '\u0001' + compareKey(c.value());
                byRoleAndValue.computeIfAbsent(key, k -> new ArrayList<>()).add(idx);
            }
            for (List<Integer> group : byRoleAndValue.values()) {
                if (group.size() < 2) continue;
                int canonical = pickCanonical(input, group);
                for (int idx : group) {
                    if (idx != canonical) dropped.add(idx);
                }
            }
        }

        for (int i = 0; i < input.size(); i++) {
            if (!dropped.contains(i)) kept.add(input.get(i));
        }

        // Group C: remaining same-type multiples that share a semantic role with different values.
        Map<ComponentType, List<RecognizedComponent>> remaining = new EnumMap<>(ComponentType.class);
        for (RecognizedComponent c : kept) {
            remaining.computeIfAbsent(c.type(), t -> new ArrayList<>()).add(c);
        }
        for (Map.Entry<ComponentType, List<RecognizedComponent>> e : remaining.entrySet()) {
            ComponentType type = e.getKey();
            List<RecognizedComponent> comps = e.getValue();
            if (comps.size() < 2) continue;
            if (type.allowsMultiple()) continue;

            if (hasSameRoleConflict(comps)) {
                warnings.add(VadsWarning.of(WarningCode.DUPLICATE_COMPONENT, FIELD, null,
                        "Loại " + type.jsonKey() + " còn " + comps.size()
                                + " thành phần cùng vai trò ngữ nghĩa chưa giải quyết được: "
                                + summarizeValues(comps)));
            }
        }

        kept.sort(Comparator.comparingInt(RecognizedComponent::inputIndex)
                .thenComparingInt(RecognizedComponent::rawStart));
        return new Result(List.copyOf(kept), List.copyOf(warnings));
    }

    /** True when at least two components share a semantic role but keep different values. */
    static boolean hasSameRoleConflict(List<RecognizedComponent> comps) {
        Map<String, List<RecognizedComponent>> byRole = new LinkedHashMap<>();
        for (RecognizedComponent c : comps) {
            byRole.computeIfAbsent(semanticRole(c), r -> new ArrayList<>()).add(c);
        }
        for (List<RecognizedComponent> group : byRole.values()) {
            if (group.size() < 2) continue;
            Set<String> values = new HashSet<>();
            for (RecognizedComponent c : group) values.add(compareKey(c.value()));
            if (values.size() > 1) return true;
        }
        return false;
    }

    /**
     * Semantic role within a component type. Distinct roles (e.g. tower vs apartment complex) may coexist;
     * the same role with different values is an unresolved duplicate conflict.
     */
    public static String semanticRole(RecognizedComponent c) {
        ComponentType type = c.type();
        String label = VadsText.fold(c.label() == null ? "" : c.label()).replaceAll("\\s+", " ").trim();

        return switch (type) {
            case BUILDING, TOWER -> buildingRole(label);
            case HAMLET -> "hamlet:" + (label.isEmpty() ? "default" : label);
            case RESIDENTIAL_GROUP -> "residential_group:" + (label.isEmpty() ? "default" : label);
            case RESIDENTIAL_AREA -> "residential_area:" + (label.isEmpty() ? "default" : label);
            case SUBDIVISION -> "subdivision:" + (label.isEmpty() ? "default" : label);
            case BLOCK, STAIRCASE -> "access:" + (label.isEmpty() ? type.jsonKey() : label);
            case LANE, ALLEY, ORGANIZATION -> type.jsonKey() + ":" + (label.isEmpty() ? "default" : label);
            // UNIT / ROOM / FLOOR / HOUSE_NUMBER keep distinct type-level roles — never compared across types.
            // Same-type HOUSE_NUMBER conflicts remain Group C (true duplicate / unresolved ambiguity).
            case UNIT, ROOM, FLOOR, HOUSE_NUMBER, BED, KIOSK -> type.jsonKey();
            default -> type.jsonKey();
        };
    }

    private static String buildingRole(String labelFold) {
        if (labelFold.contains("chung cu")) return "apartment_complex";
        if (labelFold.contains("sanh") || labelFold.equals("cong") || labelFold.startsWith("cong ")) {
            return "building_access";
        }
        if (labelFold.contains("toa") || labelFold.equals("nha") || labelFold.contains("thap")
                || labelFold.contains("building") || labelFold.contains("plaza")
                || labelFold.contains("residence")) {
            return "tower";
        }
        if (labelFold.isEmpty()) return "building:default";
        return "building:" + labelFold;
    }

    /**
     * Comparison key: Unicode fold + whitespace collapse. Keeps digits and identity punctuation
     * ({@code .} {@code /} {@code -}) so {@code B1.1} ≠ {@code B11} and {@code 18/24} stays distinct.
     */
    public static String compareKey(String value) {
        if (value == null) return "";
        return VadsText.fold(value).replaceAll("\\s+", " ").trim();
    }

    enum SpanRelation {
        SAME, CONTAINS, CONTAINED, OVERLAP, DISJOINT
    }

    static SpanRelation spanRelation(RecognizedComponent a, RecognizedComponent b) {
        int as = a.rawStart();
        int ae = a.rawEnd();
        int bs = b.rawStart();
        int be = b.rawEnd();
        if (as == bs && ae == be) return SpanRelation.SAME;
        if (as <= bs && ae >= be) return SpanRelation.CONTAINS;
        if (bs <= as && be >= ae) return SpanRelation.CONTAINED;
        if (ae > bs && be > as) return SpanRelation.OVERLAP;
        return SpanRelation.DISJOINT;
    }

    private static int pickCanonical(List<RecognizedComponent> input, List<Integer> group) {
        return group.stream()
                .min(Comparator
                        .comparingInt((Integer i) -> sourceRank(input.get(i).source()))
                        .thenComparing((Integer i) -> -(input.get(i).rawEnd() - input.get(i).rawStart()))
                        .thenComparingInt(i -> input.get(i).inputIndex())
                        .thenComparingInt(i -> input.get(i).rawStart()))
                .orElse(group.get(0));
    }

    private static int sourceRank(ComponentSource source) {
        if (source == null) return 50;
        return switch (source) {
            case KEYWORD -> 0;
            case ABBREVIATION -> 1;
            case PATTERN -> 2;
            case ADMIN_REFERENCE -> 3;
            case CONTEXT_INFERENCE -> 4;
        };
    }

    private static String summarizeValues(List<RecognizedComponent> comps) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < comps.size(); i++) {
            if (i > 0) sb.append("; ");
            RecognizedComponent c = comps.get(i);
            String label = c.label() == null || c.label().isBlank() ? c.type().jsonKey() : c.label();
            sb.append(label).append('=').append(c.value());
        }
        return sb.toString();
    }
}
