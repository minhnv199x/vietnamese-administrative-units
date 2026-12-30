package vn.pmtn.vnadmin.address;

import java.util.List;

public interface AddressComponentSearchStore {

    List<ComponentSuggestion> search(String componentType, String query, int limit);
}
