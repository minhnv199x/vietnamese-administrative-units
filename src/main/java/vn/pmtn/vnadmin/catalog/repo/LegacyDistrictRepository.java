package vn.pmtn.vnadmin.catalog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.LegacyDistrict;

public interface LegacyDistrictRepository extends JpaRepository<LegacyDistrict, LegacyDistrict.Pk> {
    List<LegacyDistrict> findByProvinceCodeOrderByCodeAsc(String provinceCode);
}
