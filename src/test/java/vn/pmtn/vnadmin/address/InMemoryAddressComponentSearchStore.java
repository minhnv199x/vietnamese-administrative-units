package vn.pmtn.vnadmin.address;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class InMemoryAddressComponentSearchStore implements AddressComponentSearchStore {

    private final List<ComponentSuggestion> rows = new ArrayList<>();

    public void add(ComponentSuggestion row) {
        rows.add(row);
    }

    @Override
    public List<ComponentSuggestion> search(String componentType, String query, int limit) {
        Map<String, ComponentSuggestion> unique = new LinkedHashMap<>();
        for (ComponentSuggestion row : rows) {
            if (!componentType.equals(row.componentType())) continue;
            if (startsWith(row.text(), query) || startsWith(row.value(), query)
                    || startsWithCompact(row.text(), query) || startsWithCompact(row.value(), query)) {
                unique.putIfAbsent(row.wardCode() + "|" + row.text(), row);
            }
        }
        return unique.values().stream()
                .sorted(Comparator.comparingLong(ComponentSuggestion::usageCount).reversed())
                .limit(limit)
                .toList();
    }

    private static boolean startsWith(String text, String query) {
        if (text == null || query == null) return false;
        return text.toLowerCase(Locale.ROOT).startsWith(query.toLowerCase(Locale.ROOT));
    }

    private static boolean startsWithCompact(String text, String query) {
        if (text == null || query == null) return false;
        return compact(text).toLowerCase(Locale.ROOT).startsWith(compact(query).toLowerCase(Locale.ROOT));
    }

    private static String compact(String text) {
        return text.replace(" ", "");
    }
}
