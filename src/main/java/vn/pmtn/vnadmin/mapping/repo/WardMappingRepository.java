package vn.pmtn.vnadmin.mapping.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.mapping.entity.WardMapping;

public interface WardMappingRepository extends JpaRepository<WardMapping, Long> {
    List<WardMapping> findByLegacyProvinceCodeAndLegacyDistrictCodeAndLegacyWardCode(
            String legacyProvinceCode, String legacyDistrictCode, String legacyWardCode);
}
