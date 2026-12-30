package vn.pmtn.vnadmin.address;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.api.dto.autocomplete.AddressAutocompleteResponse;
import vn.pmtn.vnadmin.api.dto.autocomplete.AddressAutocompleteResponse.Suggestion;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.normalization.rules.ComponentType;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

@Service
public class AddressAutocompleteService {

    static final int MIN_QUERY_LENGTH = 2;
    static final int DEFAULT_LIMIT = 10;
    static final int MAX_LIMIT = 20;
    static final String SOURCE_ADDRESS = "ADDRESS";
    static final String SOURCE_BUILDING = "BUILDING";

    private final AddressAutocompleteStore store;
    private final AddressComponentSearchStore components;
    private final AutocompleteQueryParser parser;

    public AddressAutocompleteService(AddressAutocompleteStore store, AddressComponentSearchStore components,
                                      VadsRules rules) {
        this.store = store;
        this.components = components;
        this.parser = new AutocompleteQueryParser(rules);
    }

    public AddressAutocompleteResponse autocomplete(String rawQuery, Integer limit) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        int size = clampLimit(limit);
        if (query.length() < MIN_QUERY_LENGTH) {
            return new AddressAutocompleteResponse(query, List.of());
        }

        AutocompleteQueryParser.ParsedQuery parsed = parser.parse(query);
        Map<String, Hit> unique = new LinkedHashMap<>();
        collectAddresses(unique, parsed.canonicalQuery(), size);
        if (!parsed.canonicalQuery().equals(query)) {
            collectAddresses(unique, query, size);
        }

        List<Hit> addresses = unique.values().stream()
                .sorted(addressRank())
                .toList();

        List<Hit> extras = new ArrayList<>();
        if (parsed.fragment().length() >= MIN_QUERY_LENGTH && !parsed.addressOnlyFragment()) {
            extras.addAll(componentHits(parsed, size));
        }

        List<Suggestion> suggestions = new ArrayList<>();
        for (Hit hit : addresses) {
            suggestions.add(toSuggestion(hit, ""));
            if (suggestions.size() >= size) {
                return new AddressAutocompleteResponse(query, suggestions);
            }
        }
        extras.sort(extraRank());
        Set<String> seen = new HashSet<>();
        for (Suggestion existing : suggestions) {
            seen.add(existing.source() + "|" + existing.wardCode() + "|" + existing.detailAddress());
        }
        for (Hit hit : extras) {
            Suggestion suggestion = toSuggestion(hit, parsed.prefix());
            String key = suggestion.source() + "|" + suggestion.wardCode() + "|" + suggestion.detailAddress();
            if (seen.add(key)) {
                suggestions.add(suggestion);
            }
            if (suggestions.size() >= size) break;
        }
        return new AddressAutocompleteResponse(query, suggestions);
    }

    /** Stored labels use Số / Toà / hoá / uỷ; typed Số nhà / Tòa / hóa / ủy still need to hit those rows. */
    static String canonicalSearchText(String text) {
        if (text == null || text.isEmpty()) return text;
        return text
                .replace("SỐ NHÀ", "SỐ")
                .replace("Số Nhà", "Số")
                .replace("Số nhà", "Số")
                .replace("số nhà", "số")
                .replace("NHÀ SỐ", "SỐ")
                .replace("Nhà Số", "Số")
                .replace("Nhà số", "Số")
                .replace("nhà số", "số")
                .replace("TÒA", "TOÀ")
                .replace("Tòa", "Toà")
                .replace("tòa", "toà")
                .replace("NHÀ VĂN HÓA", "NHÀ VĂN HOÁ")
                .replace("Nhà Văn Hóa", "Nhà Văn Hoá")
                .replace("Nhà văn hóa", "Nhà văn hoá")
                .replace("nhà văn hóa", "nhà văn hoá")
                .replace("ỦY BAN", "UỶ BAN")
                .replace("Ủy Ban", "Uỷ Ban")
                .replace("Ủy ban", "Uỷ ban")
                .replace("ủy ban", "uỷ ban");
    }

    private void collectAddresses(Map<String, Hit> unique, String fragment, int limit) {
        int fetch = Math.max(limit * 3, 15);
        for (Address address : store.searchAddresses(fragment, fetch)) {
            put(unique, Hit.address(address));
        }
        for (AddressAlias alias : store.searchAliases(fragment, fetch)) {
            Address address = store.findAddress(alias.getAddressId());
            if (address != null) put(unique, Hit.address(address));
        }
    }

    private List<Hit> componentHits(AutocompleteQueryParser.ParsedQuery parsed, int limit) {
        List<Hit> hits = new ArrayList<>();
        int fetch = Math.max(limit * 3, 15);
        if (parsed.unlabeled()) {
            hits.addAll(streetHits(parsed.fragment(), fetch));
            hits.addAll(buildingHits(parsed.fragment(), fetch));
            return hits;
        }
        if (parsed.searchBuildings()) {
            hits.addAll(buildingHits(parsed.fragment(), fetch));
            String core = stripBuildingLabel(parsed.fragment());
            if (!core.equals(parsed.fragment()) && core.length() >= MIN_QUERY_LENGTH) {
                hits.addAll(buildingHits(core, fetch));
            }
        }
        if (parsed.searchComponents() && parsed.componentTypeName() != null) {
            hits.addAll(namedHits(parsed.componentTypeName(), parsed.fragment(), fetch));
            String value = stripKnownLabel(parsed.fragment());
            if (!value.equals(parsed.fragment()) && value.length() >= MIN_QUERY_LENGTH) {
                hits.addAll(namedHits(parsed.componentTypeName(), value, fetch));
            }
        }
        return hits;
    }

    private List<Hit> streetHits(String fragment, int limit) {
        return namedHits(ComponentType.STREET.name(), fragment, limit);
    }

    private List<Hit> namedHits(String type, String fragment, int limit) {
        List<Hit> hits = new ArrayList<>();
        for (ComponentSuggestion row : components.search(type, fragment, limit)) {
            hits.add(Hit.component(row));
        }
        String canonical = canonicalSearchText(fragment);
        if (!canonical.equals(fragment)) {
            for (ComponentSuggestion row : components.search(type, canonical, limit)) {
                hits.add(Hit.component(row));
            }
        }
        return hits;
    }

    private List<Hit> buildingHits(String fragment, int limit) {
        List<Hit> hits = new ArrayList<>();
        String canonical = canonicalSearchText(fragment);
        for (Building building : store.searchBuildings(fragment, limit)) {
            hits.add(Hit.building(building, buildingText(building)));
        }
        if (!canonical.equals(fragment)) {
            for (Building building : store.searchBuildings(canonical, limit)) {
                hits.add(Hit.building(building, buildingText(building)));
            }
        }
        return hits;
    }

    private String buildingText(Building building) {
        List<String> parts = new ArrayList<>();
        parts.add(building.getDisplayName());
        if ("PROJECT".equals(building.getBuildingType())) {
            return parts.get(0);
        }
        Set<Integer> seen = new HashSet<>();
        if (building.getId() != null) seen.add(building.getId());
        Integer parentId = building.getParentBuildingId();
        while (parentId != null && seen.add(parentId)) {
            Building parent = store.findBuilding(parentId);
            if (parent == null) break;
            parts.add(parent.getDisplayName());
            parentId = parent.getParentBuildingId();
        }
        return String.join(", ", parts);
    }

    private static Suggestion toSuggestion(Hit hit, String prefix) {
        String label = hit.label();
        String detail = prefix == null || prefix.isBlank() ? hit.detailAddress() : prefix + ", " + label;
        if (SOURCE_ADDRESS.equals(hit.source()) && (prefix == null || prefix.isBlank()
                || hit.detailAddress().toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))) {
            detail = hit.detailAddress();
            label = hit.detailAddress();
        }
        return new Suggestion(label, detail, fullAddress(detail, hit.wardName(), hit.provinceName()),
                hit.wardCode(), hit.source());
    }

    private static String fullAddress(String detail, String wardName, String provinceName) {
        StringBuilder sb = new StringBuilder(detail == null ? "" : detail);
        if (wardName != null && !wardName.isBlank()) sb.append(", ").append(wardName);
        if (provinceName != null && !provinceName.isBlank()) sb.append(", ").append(provinceName);
        return sb.toString();
    }

    private static Comparator<Hit> addressRank() {
        return Comparator
                .comparing(Hit::usageCount, Comparator.reverseOrder())
                .thenComparing(Hit::label, String.CASE_INSENSITIVE_ORDER);
    }

    private static Comparator<Hit> extraRank() {
        return Comparator
                .comparing(Hit::usageCount, Comparator.reverseOrder())
                .thenComparing(Hit::source)
                .thenComparing(Hit::label, String.CASE_INSENSITIVE_ORDER);
    }

    private static void put(Map<String, Hit> unique, Hit hit) {
        if (hit == null) return;
        unique.putIfAbsent(hit.dedupeKey(), hit);
    }

    private static String stripBuildingLabel(String fragment) {
        String text = fragment == null ? "" : fragment.trim();
        for (String label : List.of("Toà nhà", "Toà tháp", "Chung cư", "Toà", "Tháp", "Khối", "KĐT")) {
            if (text.regionMatches(true, 0, label, 0, label.length())
                    && (text.length() == label.length() || !Character.isLetterOrDigit(text.charAt(label.length())))) {
                return text.substring(label.length()).trim();
            }
        }
        return text;
    }

    private static String stripKnownLabel(String fragment) {
        String text = fragment == null ? "" : fragment.trim();
        int space = text.indexOf(' ');
        if (space <= 0) return text;
        return text.substring(space + 1).trim();
    }

    private static int clampLimit(Integer limit) {
        if (limit == null || limit <= 0) return DEFAULT_LIMIT;
        return Math.min(limit, MAX_LIMIT);
    }

    record Hit(String source, String label, String detailAddress, String wardCode,
               String wardName, String provinceName, long usageCount) {

        static Hit address(Address address) {
            if (address == null || address.getNormalizedAddress() == null
                    || address.getNormalizedAddress().isBlank()) {
                return null;
            }
            String detail = address.getNormalizedAddress();
            return new Hit(SOURCE_ADDRESS, detail, detail, address.getWardCode(),
                    address.getWardName(), address.getProvinceName(), address.getUsageCount());
        }

        static Hit building(Building building, String label) {
            return new Hit(SOURCE_BUILDING, label, label, building.getWardCode(),
                    building.getWardName(), building.getProvinceName(), building.getUsageCount());
        }

        static Hit component(ComponentSuggestion row) {
            String label = row.text() == null || row.text().isBlank() ? row.value() : row.text();
            return new Hit(row.componentType(), label, label, row.wardCode(),
                    row.wardName(), row.provinceName(), row.usageCount());
        }

        String dedupeKey() {
            return source + "|" + wardCode + "|" + (detailAddress == null ? "" : detailAddress.toLowerCase(Locale.ROOT));
        }
    }
}
