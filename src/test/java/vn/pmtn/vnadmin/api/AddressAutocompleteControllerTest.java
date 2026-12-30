package vn.pmtn.vnadmin.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.MockMvc;
import vn.pmtn.vnadmin.address.AddressAutocompleteService;
import vn.pmtn.vnadmin.address.ComponentSuggestion;
import vn.pmtn.vnadmin.address.InMemoryAddressAutocompleteStore;
import vn.pmtn.vnadmin.address.InMemoryAddressComponentSearchStore;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

@WebMvcTest(AddressAutocompleteController.class)
class AddressAutocompleteControllerTest {

    @TestConfiguration
    static class Config {
        @Bean
        AddressAutocompleteService addressAutocompleteService() {
            InMemoryAddressAutocompleteStore store = new InMemoryAddressAutocompleteStore();
            InMemoryAddressComponentSearchStore components = new InMemoryAddressComponentSearchStore();
            Building building = new Building();
            building.setId(3);
            building.setName("Gemek 2");
            building.setBuildingType("BUILDING");
            building.setWardCode("09877");
            building.setWardName("Xã An Khánh");
            building.setProvinceName("Thành phố Hà Nội");
            building.setBuildingStatus("PENDING");
            building.setUsageCount(10);
            store.addBuilding(building);
            components.add(new ComponentSuggestion("STREET", "Nguyễn Trãi", "Nguyễn Trãi", "00199",
                    "Phường Láng", "Thành phố Hà Nội", 12));
            return new AddressAutocompleteService(store, components, VadsRuleLoader.loadDefault());
        }
    }

    @Autowired
    private MockMvc mvc;

    @Test
    void completesPrefixAfterLastComma() throws Exception {
        mvc.perform(get("/api/v1/addresses/autocomplete").param("q", "Căn 2515A, Toà Gem"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.query").value("Căn 2515A, Toà Gem"))
                .andExpect(jsonPath("$.suggestions[0].label").value("Toà Gemek 2"))
                .andExpect(jsonPath("$.suggestions[0].detailAddress").value("Căn hộ 2515A, Toà Gemek 2"))
                .andExpect(jsonPath("$.suggestions[0].wardCode").value("09877"))
                .andExpect(jsonPath("$.suggestions[0].source").value("BUILDING"));
    }

    @Test
    void streetNameSuggestsSavedStreetComponent() throws Exception {
        mvc.perform(get("/api/v1/addresses/autocomplete").param("q", "Nguyễn Trãi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions[0].label").value("Nguyễn Trãi"))
                .andExpect(jsonPath("$.suggestions[0].source").value("STREET"))
                .andExpect(jsonPath("$.suggestions[0].wardCode").value("00199"));
    }

    @Test
    void v2AutocompletePathIsGone() throws Exception {
        mvc.perform(get("/api/v2/addresses/autocomplete").param("q", "Nguyễn Trãi"))
                .andExpect(status().isNotFound());
    }
}
