package vn.pmtn.vnadmin.mapping.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.pmtn.vnadmin.mapping.entity.WardMapping;

public interface WardMappingRepository extends JpaRepository<WardMapping, Long> {
    List<WardMapping> findByLegacyProvinceCodeAndLegacyDistrictCodeAndLegacyWardCode(
            String legacyProvinceCode, String legacyDistrictCode, String legacyWardCode);

    /** Distinct new province codes for a legacy province, ordered by mapping row count desc. */
    @Query("""
            SELECT m.newProvinceCode
            FROM WardMapping m
            WHERE m.legacyProvinceCode = :legacyProvinceCode
            GROUP BY m.newProvinceCode
            ORDER BY COUNT(m) DESC
            """)
    List<String> findDistinctNewProvinceCodesByLegacyProvinceCode(
            @Param("legacyProvinceCode") String legacyProvinceCode);

    /** Legacy provinces whose wards were merged (fully or partly) into the given new province. */
    @Query("""
            SELECT DISTINCT m.legacyProvinceCode
            FROM WardMapping m
            WHERE m.newProvinceCode = :newProvinceCode
            """)
    List<String> findDistinctLegacyProvinceCodesByNewProvinceCode(@Param("newProvinceCode") String newProvinceCode);
}
