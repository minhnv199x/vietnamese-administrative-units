package vn.pmtn.vnadmin.catalog.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.LegacyProvince;

public interface LegacyProvinceRepository extends JpaRepository<LegacyProvince, String> {
}
