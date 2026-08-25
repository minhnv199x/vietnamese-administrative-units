package vn.pmtn.vnadmin.catalog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.LegacyWard;

public interface LegacyWardRepository extends JpaRepository<LegacyWard, LegacyWard.Pk> {
    List<LegacyWard> findByProvinceCodeAndDistrictCodeOrderByCodeAsc(String provinceCode, String districtCode);
}
