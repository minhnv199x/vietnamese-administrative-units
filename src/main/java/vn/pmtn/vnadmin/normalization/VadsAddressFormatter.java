package vn.pmtn.vnadmin.normalization;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import vn.pmtn.vnadmin.normalization.admin.SelectedAdministrativeUnit;
import vn.pmtn.vnadmin.normalization.parse.RecognitionResult;
import vn.pmtn.vnadmin.normalization.parse.VadsPatterns;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

/**
 * Writes the address in the fixed VADS order (smallest unit first), followed by the selected ward and province.
 * Unresolved text keeps its place right after the component it followed in the input.
 */
public class VadsAddressFormatter {

    private static final String SEPARATOR = ", ";

    private final VadsRules rules;

    public VadsAddressFormatter(VadsRules rules) {
        this.rules = rules;
    }

    public record Formatted(List<RecognizedComponent> components, List<UnresolvedComponent> unresolved,
                            String detailAddress, String fullAddress) {}

    public Formatted format(RecognitionResult result, SelectedAdministrativeUnit selected) {
        List<Item> items = new ArrayList<>();
        Integer streetChainOrder = null;
        for (RecognizedComponent c : result.components()) {
            if (!c.type().isStreetChain()) continue;
            int order = rules.order(c.type());
            if (streetChainOrder == null || order < streetChainOrder) streetChainOrder = order;
        }
        for (RecognizedComponent c : result.components()) {
            int sortKey = rules.order(c.type()) * 10;
            if (streetChainOrder != null && c.type() == ComponentType.HOUSE_NUMBER
                    && nextInInput(result.components(), c).map(n -> n.type().isStreetChain()).orElse(false)) {
                // "CC Iris Garden CT3 30 Trần Hữu Dực": 30 is the street number, it stays with the street.
                sortKey = streetChainOrder * 10 - 2;
            } else if (c.type() == ComponentType.BUILDING && isTowerCode(c)) {
                // "Tòa CT3" (smaller) before the complex name "Chung cư Iris Garden".
                sortKey -= 1;
            }
            items.add(new Item(sortKey, c.inputIndex(), c.text(), c, null));
        }
        for (UnresolvedComponent u : result.unresolved()) {
            int after = u.afterType() == null ? 0 : rules.order(u.afterType());
            items.add(new Item(after * 10 + 5, u.inputIndex(), u.text(), null, u));
        }
        items.sort(Comparator.comparingInt(Item::sortKey).thenComparingInt(Item::inputIndex));

        List<RecognizedComponent> components = new ArrayList<>();
        List<UnresolvedComponent> unresolved = new ArrayList<>();
        List<String> parts = new ArrayList<>();
        for (Item item : items) {
            parts.add(item.text);
            if (item.component != null) components.add(item.component);
            else unresolved.add(item.unresolved);
        }
        String detail = String.join(SEPARATOR, parts);

        List<String> full = new ArrayList<>(parts);
        full.add(selected.wardFullName());
        full.add(selected.provinceFullName());
        if (rules.includeCountryInAddress()) full.add(rules.country());
        return new Formatted(List.copyOf(components), List.copyOf(unresolved), detail, String.join(SEPARATOR, full));
    }

    private static Optional<RecognizedComponent> nextInInput(List<RecognizedComponent> components,
                                                             RecognizedComponent c) {
        return components.stream()
                .filter(o -> o.inputIndex() > c.inputIndex())
                .min(Comparator.comparingInt(RecognizedComponent::inputIndex));
    }

    private static boolean isTowerCode(RecognizedComponent c) {
        return VadsPatterns.isCodeLike(c.value()) && !c.label().toLowerCase(Locale.ROOT).startsWith("chung");
    }

    private record Item(int sortKey, int inputIndex, String text, RecognizedComponent component,
                        UnresolvedComponent unresolved) {}
}
