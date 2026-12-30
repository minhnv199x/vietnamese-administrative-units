package vn.pmtn.vnadmin.address;

import java.util.List;
import vn.pmtn.vnadmin.address.entity.Address;
import vn.pmtn.vnadmin.address.entity.AddressAlias;
import vn.pmtn.vnadmin.building.entity.Building;

public interface AddressAutocompleteStore {

    List<Address> searchAddresses(String query, int limit);

    List<AddressAlias> searchAliases(String query, int limit);

    List<Building> searchBuildings(String query, int limit);

    Address findAddress(Integer id);

    Building findBuilding(Integer id);
}
