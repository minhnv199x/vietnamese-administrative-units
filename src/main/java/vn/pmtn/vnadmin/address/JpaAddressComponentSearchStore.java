package vn.pmtn.vnadmin.address;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class JpaAddressComponentSearchStore implements AddressComponentSearchStore {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<ComponentSuggestion> search(String componentType, String query, int limit) {
        if (componentType == null || query == null || query.isBlank()) return List.of();
        List<Object[]> rows = entityManager.createNativeQuery("""
                        SELECT c.component_type, c.text, c.value, c.ward_code, a.ward_name, a.province_name,
                               COALESCE(SUM(a.usage_count), 0) AS usage_count
                        FROM address_component c
                        JOIN address a ON a.id = c.address_id
                        WHERE c.component_type = :type
                          AND (
                            c.text_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR c.value_as_ci LIKE :pattern ESCAPE '\\\\'
                            OR c.text_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                            OR c.value_compact_as_ci LIKE :compactPattern ESCAPE '\\\\'
                          )
                        GROUP BY c.component_type, c.text, c.value, c.ward_code, a.ward_name, a.province_name
                        ORDER BY usage_count DESC, c.text ASC
                        """)
                .setParameter("type", componentType)
                .setParameter("pattern", JpaAddressAutocompleteStore.prefix(query))
                .setParameter("compactPattern", JpaAddressAutocompleteStore.prefix(
                        JpaAddressAutocompleteStore.compact(query)))
                .setMaxResults(limit)
                .getResultList();
        List<ComponentSuggestion> out = new ArrayList<>();
        for (Object[] row : rows) {
            out.add(new ComponentSuggestion(
                    string(row[0]),
                    string(row[1]),
                    string(row[2]),
                    string(row[3]),
                    string(row[4]),
                    string(row[5]),
                    row[6] == null ? 0L : ((Number) row[6]).longValue()));
        }
        return out;
    }

    private static String string(Object value) {
        return value == null ? null : value.toString();
    }
}
