package vn.pmtn.vnadmin.catalog.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;

public interface AdministrativeUnitRepository extends JpaRepository<AdministrativeUnit, Integer> {
}
