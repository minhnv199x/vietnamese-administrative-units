package vn.pmtn.vnadmin.address;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.building.entity.Building;

@Component
public class JpaAddressAutocompleteStore implements AddressAutocompleteStore {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<Address> searchAddresses(String query, int limit) {
        return entityManager.createNativeQuery("""
                        SELECT * FROM address a
                        WHERE a.normalized_address IS NOT NULL
                          AND a.normalized_address <> ''
                          AND (
                            a.normalized_address_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR a.normalized_address_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                          )
                        ORDER BY a.usage_count DESC, a.id ASC
                        """, Address.class)
                .setParameter("pattern", prefix(query))
                .setParameter("compactPattern", prefix(compact(query)))
                .setMaxResults(limit)
                .getResultList();
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<AddressAlias> searchAliases(String query, int limit) {
        return entityManager.createNativeQuery("""
                        SELECT * FROM address_alias a
                        WHERE (
                            a.alias_raw_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR a.alias_raw_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                          )
                        ORDER BY a.id ASC
                        """, AddressAlias.class)
                .setParameter("pattern", prefix(query))
                .setParameter("compactPattern", prefix(compact(query)))
                .setMaxResults(limit)
                .getResultList();
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<Building> searchBuildings(String query, int limit) {
        String pattern = prefix(query);
        String compactPattern = prefix(compact(query));
        List<Building> byName = entityManager.createNativeQuery("""
                        SELECT b.* FROM building b
                        WHERE b.building_status IN ('PENDING', 'VERIFIED')
                          AND (
                            b.name_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR b.display_name_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR b.name_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                            OR b.display_name_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                          )
                        ORDER BY b.usage_count DESC, b.id ASC
                        """, Building.class)
                .setParameter("pattern", pattern)
                .setParameter("compactPattern", compactPattern)
                .setMaxResults(limit)
                .getResultList();
        List<Building> byAlias = entityManager.createNativeQuery("""
                        SELECT DISTINCT b.* FROM building_alias a
                        JOIN building b ON b.id = a.building_id
                        WHERE b.building_status IN ('PENDING', 'VERIFIED')
                          AND (
                            a.alias_raw_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR a.alias_raw_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                          )
                        ORDER BY b.usage_count DESC, b.id ASC
                        """, Building.class)
                .setParameter("pattern", pattern)
                .setParameter("compactPattern", compactPattern)
                .setMaxResults(limit)
                .getResultList();
        return mergeBuildings(byName, byAlias, limit);
    }

    private static List<Building> mergeBuildings(List<Building> first, List<Building> second, int limit) {
        LinkedHashMap<Integer, Building> unique = new LinkedHashMap<>();
        for (Building building : first) unique.putIfAbsent(building.getId(), building);
        for (Building building : second) unique.putIfAbsent(building.getId(), building);
        return unique.values().stream()
                .sorted(Comparator
                        .comparingLong(Building::getUsageCount).reversed()
                        .thenComparing(Building::getId, Comparator.nullsLast(Integer::compareTo)))
                .limit(limit)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Address findAddress(Integer id) {
        if (id == null) return null;
        return entityManager.find(Address.class, id);
    }

    @Override
    @Transactional(readOnly = true)
    public Building findBuilding(Integer id) {
        if (id == null) return null;
        return entityManager.find(Building.class, id);
    }

    static String prefix(String query) {
        return escapeLike(query) + "%";
    }

    static String compact(String query) {
        return query == null ? "" : query.replace(" ", "");
    }

    static String escapeLike(String query) {
        return query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
