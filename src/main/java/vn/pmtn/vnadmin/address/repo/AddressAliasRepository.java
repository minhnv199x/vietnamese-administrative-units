package vn.pmtn.vnadmin.address.repo;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import vn.pmtn.vnadmin.address.entity.AddressAlias;

public interface AddressAliasRepository extends JpaRepository<AddressAlias, Integer> {

    Optional<AddressAlias> findByWardCodeAndRawHash(String wardCode, String rawHash);
}
