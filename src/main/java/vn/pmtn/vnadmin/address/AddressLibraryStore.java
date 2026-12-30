package vn.pmtn.vnadmin.address;

import java.util.List;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.normalization.RecognizedComponent;

public interface AddressLibraryStore {

    Address findById(Integer id);

    AddressAlias findAlias(String wardCode, String rawHash);

    Address findByNormalizedHash(String wardCode, String normalizedHash);

    Address create(AddressResolveRequest request, String rawHash, String normalizedHash);

    void ensureAlias(Address address, String aliasRaw, String rawHash);

    void moveAlias(AddressAlias alias, Integer addressId);

    void updateNormalized(Address address, String normalizedAddress, String normalizedHash, String version);

    void updateBuildingId(Address address, Integer buildingId);

    void touchUsage(Address address);

    void replaceComponents(Address address, List<RecognizedComponent> components);
}
