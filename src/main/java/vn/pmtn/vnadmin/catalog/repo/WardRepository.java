package vn.pmtn.vnadmin.catalog.repo;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.Ward;

public interface WardRepository extends JpaRepository<Ward, String> {
    List<Ward> findByProvinceCodeOrderByCodeAsc(String provinceCode);
}
