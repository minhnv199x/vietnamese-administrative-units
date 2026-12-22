package vn.pmtn.vnadmin.building.repo;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.pmtn.vnadmin.building.entity.Building;

public interface BuildingRepository extends JpaRepository<Building, Integer> {

    @Query("""
            SELECT DISTINCT b FROM Building b, BuildingAlias a
            WHERE a.buildingId = b.id
              AND b.wardCode = :wardCode
              AND b.buildingStatus IN :statuses
              AND a.aliasNormalized = :aliasNormalized
            """)
    List<Building> findByWardAndAliasNormalized(@Param("wardCode") String wardCode,
                                                @Param("aliasNormalized") String aliasNormalized,
                                                @Param("statuses") Collection<String> statuses);

    @Query("""
            SELECT b FROM Building b
            WHERE b.wardCode = :wardCode
              AND b.matchKey = :matchKey
              AND b.buildingStatus IN :statuses
            """)
    List<Building> findByWardKey(@Param("wardCode") String wardCode,
                                 @Param("matchKey") String matchKey,
                                 @Param("statuses") Collection<String> statuses);
}
