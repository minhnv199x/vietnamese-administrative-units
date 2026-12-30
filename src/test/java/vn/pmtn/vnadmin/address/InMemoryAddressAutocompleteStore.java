package vn.pmtn.vnadmin.address;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.building.entity.BuildingAlias;

public class InMemoryAddressAutocompleteStore implements AddressAutocompleteStore {

    private final Map<Integer, Address> addresses = new LinkedHashMap<>();
    private final List<AddressAlias> aliases = new ArrayList<>();
    private final Map<Integer, Building> buildings = new LinkedHashMap<>();
    private final List<BuildingAlias> buildingAliases = new ArrayList<>();

    public void addAddress(Address address) {
        addresses.put(address.getId(), address);
    }

    public void addAlias(AddressAlias alias) {
        aliases.add(alias);
    }

    public void addBuilding(Building building) {
        buildings.put(building.getId(), building);
    }

    public void addBuildingAlias(BuildingAlias alias) {
        buildingAliases.add(alias);
    }

    @Override
    public List<Address> searchAddresses(String query, int limit) {
        return addresses.values().stream()
                .filter(a -> a.getNormalizedAddress() != null && !a.getNormalizedAddress().isBlank())
                .filter(a -> startsWith(a.getNormalizedAddress(), query)
                        || startsWithCompact(a.getNormalizedAddress(), query))
                .limit(limit)
                .toList();
    }

    @Override
    public List<AddressAlias> searchAliases(String query, int limit) {
        return aliases.stream()
                .filter(a -> startsWith(a.getAliasRaw(), query) || startsWithCompact(a.getAliasRaw(), query))
                .limit(limit)
                .toList();
    }

    @Override
    public List<Building> searchBuildings(String query, int limit) {
        return buildings.values().stream()
                .filter(b -> "PENDING".equals(b.getBuildingStatus()) || "VERIFIED".equals(b.getBuildingStatus()))
                .filter(b -> startsWith(b.getName(), query)
                        || startsWith(b.getDisplayName(), query)
                        || startsWithCompact(b.getName(), query)
                        || startsWithCompact(b.getDisplayName(), query)
                        || buildingAliases.stream().anyMatch(a -> b.getId().equals(a.getBuildingId())
                        && (startsWith(a.getAliasRaw(), query) || startsWithCompact(a.getAliasRaw(), query))))
                .limit(limit)
                .toList();
    }

    @Override
    public Address findAddress(Integer id) {
        return id == null ? null : addresses.get(id);
    }

    @Override
    public Building findBuilding(Integer id) {
        return id == null ? null : buildings.get(id);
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
