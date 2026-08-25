package vn.pmtn.vnadmin.catalog.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.Province;

public interface ProvinceRepository extends JpaRepository<Province, String> {
}
