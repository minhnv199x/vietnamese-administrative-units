package vn.pmtn.vnadmin.building.repo;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.building.entity.BuildingAlias;

public interface BuildingAliasRepository extends JpaRepository<BuildingAlias, Integer> {

    List<BuildingAlias> findByBuildingId(Integer buildingId);

    Optional<BuildingAlias> findByBuildingIdAndAliasRaw(Integer buildingId, String aliasRaw);

    boolean existsByBuildingIdAndAliasRaw(Integer buildingId, String aliasRaw);
}
