package vn.pmtn.vnadmin.address.repo;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.address.entity.Address;

public interface AddressRepository extends JpaRepository<Address, Integer> {

    Optional<Address> findByWardCodeAndNormalizedHash(String wardCode, String normalizedHash);
}
