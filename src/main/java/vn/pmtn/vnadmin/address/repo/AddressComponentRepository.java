package vn.pmtn.vnadmin.address.repo;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.pmtn.vnadmin.address.entity.AddressComponent;

public interface AddressComponentRepository extends JpaRepository<AddressComponent, Integer> {

    @Modifying
    @Query("delete from AddressComponent c where c.addressId = :addressId")
    void deleteByAddressId(@Param("addressId") Integer addressId);
}
