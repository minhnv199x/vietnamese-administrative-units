package vn.pmtn.vnadmin.address;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.autocomplete.AddressAutocompleteResponse;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;

class AddressAutocompleteServiceTest {

    private InMemoryAddressAutocompleteStore store;
    private InMemoryAddressComponentSearchStore components;
    private AddressAutocompleteService service;

    @BeforeEach
    void setUp() {
        store = new InMemoryAddressAutocompleteStore();
        components = new InMemoryAddressComponentSearchStore();
        service = new AddressAutocompleteService(store, components, VadsRuleLoader.loadDefault());
    }

    @Test
    void shortQueryReturnsNoSuggestions() {
        store.addBuilding(building(3, "Gemek 2", "BUILDING", "09877", "Xã An Khánh", 10));

        AddressAutocompleteResponse r = service.autocomplete("G", 10);

        assertThat(r.suggestions()).isEmpty();
    }

    @Test
    void unaccentedQueryDoesNotMatchAccentedBuilding() {
        store.addBuilding(building(3, "Gemek 2", "BUILDING", "09877", "Xã An Khánh", 10));

        AddressAutocompleteResponse r = service.autocomplete("Toa Gem", 10);

        assertThat(r.suggestions()).isEmpty();
    }

    @Test
    void typedSoNhaStillFindsCanonicalSoAddress() {
        store.addAddress(address(15, "Số 2710C, Gemek 2", "09877", "Xã An Khánh", 8));

        AddressAutocompleteResponse r = service.autocomplete("Số nhà 2710C", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions().get(0).detailAddress()).isEqualTo("Số 2710C, Gemek 2");
        assertThat(r.suggestions().get(0).source()).isEqualTo("ADDRESS");
    }

    @Test
    void rawOnlyAddressIsNotSuggested() {
        var rawOnly = address(11, null, "09832", "Xã Hoài Đức", 5);
        rawOnly.setRawAddress("GEMEK 2 2412A AN KHÁNH");
        rawOnly.setNormalizedAddress(null);
        store.addAddress(rawOnly);

        AddressAutocompleteResponse r = service.autocomplete("GEMEK 2", 10);

        assertThat(r.suggestions()).isEmpty();
    }

    @Test
    void houseAndStreetKeepsHouseAndSuggestsStreetOnly() {
        store.addAddress(address(1, "Số 125, Hoàng Ngân", "00175", "Phường Yên Hoà", 4));
        store.addBuilding(building(9, "Nguyễn Văn Linh", "PROJECT", "00136", "Phường Phúc Lợi", 20));
        components.add(street("Nguyễn Văn Linh", "00136", "Phường Phúc Lợi", 12));
        components.add(street("Nguyễn Văn Linh", "00145", "Phường Long Biên", 30));

        AddressAutocompleteResponse r = service.autocomplete("số 125, Nguyễn Văn Linh", 10);

        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::source)
                .containsExactly("STREET", "STREET");
        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::detailAddress)
                .containsExactly("Số 125, Nguyễn Văn Linh", "Số 125, Nguyễn Văn Linh");
        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::wardCode)
                .containsExactly("00145", "00136");
        assertThat(r.suggestions()).noneMatch(s -> "BUILDING".equals(s.source()));
    }

    @Test
    void apartmentThenTowerPutsFullAddressFirstThenTowers() {
        store.addAddress(address(10, "Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh",
                "09877", "Xã An Khánh", 40));
        Building project = building(17, "Nam An Khánh", "PROJECT", "09877", "Xã An Khánh", 8);
        Building tower = building(19, "Gemek 2", "BUILDING", "09877", "Xã An Khánh", 41);
        tower.setParentBuildingId(17);
        store.addBuilding(project);
        store.addBuilding(tower);

        AddressAutocompleteResponse r = service.autocomplete("Căn hộ 2515A, Toà Gem", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions().get(0).source()).isEqualTo("ADDRESS");
        assertThat(r.suggestions().get(0).detailAddress())
                .isEqualTo("Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh");
        assertThat(r.suggestions()).anyMatch(s -> "BUILDING".equals(s.source())
                && "Căn hộ 2515A, Toà Gemek 2, KĐT Nam An Khánh".equals(s.detailAddress()));
    }

    @Test
    void unlabeledNameAddsStreetAndBuildingAfterFullAddress() {
        store.addAddress(address(3, "Nguyễn Văn Linh", "00136", "Phường Phúc Lợi", 2));
        components.add(street("Nguyễn Văn Linh", "00145", "Phường Long Biên", 30));
        store.addBuilding(building(9, "Nguyễn Văn Linh", "PROJECT", "00136", "Phường Phúc Lợi", 20));

        AddressAutocompleteResponse r = service.autocomplete("Nguyễn Văn Linh", 10);

        assertThat(r.suggestions().get(0).source()).isEqualTo("ADDRESS");
        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::source)
                .contains("ADDRESS", "STREET", "BUILDING");
    }

    @Test
    void compactBuildingNameWithoutSpaceStillMatches() {
        store.addBuilding(building(19, "Gemek 2", "BUILDING", "09877", "Xã An Khánh", 41));

        AddressAutocompleteResponse r = service.autocomplete("2515A, Gemek2", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions().get(0).source()).isEqualTo("BUILDING");
        assertThat(r.suggestions().get(0).detailAddress()).isEqualTo("2515A, Toà Gemek 2");
    }

    @Test
    void commaLessHouseAndStreetSuggestsStreet() {
        store.addAddress(address(1, "Số 12, Nguyễn Trãi", "00199", "Phường Láng", 4));
        components.add(street("Nguyễn Trãi", "00199", "Phường Láng", 12));

        AddressAutocompleteResponse r = service.autocomplete("số 12 Nguyễn trãi", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions()).anyMatch(s -> "STREET".equals(s.source())
                && "Số 12, Nguyễn Trãi".equals(s.detailAddress()));
    }

    @Test
    void compactStreetNameWithoutSpaceStillMatches() {
        components.add(street("Nguyễn Trãi", "00199", "Phường Láng", 12));

        AddressAutocompleteResponse r = service.autocomplete("NguyễnTrãi", 10);

        assertThat(r.suggestions()).anyMatch(s -> "STREET".equals(s.source())
                && "Nguyễn Trãi".equals(s.label()));
    }

    @Test
    void compactFullAddressWithoutSpacesStillMatches() {
        store.addAddress(address(1, "Số 12, Nguyễn Trãi", "00199", "Phường Láng", 4));

        AddressAutocompleteResponse r = service.autocomplete("Số12,NguyễnTrãi", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions().get(0).source()).isEqualTo("ADDRESS");
        assertThat(r.suggestions().get(0).detailAddress()).isEqualTo("Số 12, Nguyễn Trãi");
    }

    @Test
    void extraSpacesInStreetQueryStillMatch() {
        components.add(street("Nguyễn Trãi", "00199", "Phường Láng", 12));

        AddressAutocompleteResponse r = service.autocomplete("Nguyễn  trãi", 10);

        assertThat(r.suggestions()).anyMatch(s -> "STREET".equals(s.source())
                && "Nguyễn Trãi".equals(s.label()));
    }

    @Test
    void unlabeledApartmentPrefixIsKeptWhenPickingBuilding() {
        store.addBuilding(building(19, "Gemek 2", "BUILDING", "09877", "Xã An Khánh", 41));

        AddressAutocompleteResponse r = service.autocomplete("2515A, gemek 2", 10);

        assertThat(r.suggestions()).isNotEmpty();
        assertThat(r.suggestions().get(0).detailAddress()).isEqualTo("2515A, Toà Gemek 2");
        assertThat(r.suggestions().get(0).detailAddress()).doesNotContain("Số 2515A");
        assertThat(r.suggestions().get(0).detailAddress()).doesNotContain("Căn hộ 2515A");
    }

    @Test
    void alleyFragmentSuggestsAlleys() {
        components.add(new ComponentSuggestion("ALLEY", "Ngõ 80", "80", "00199", "Phường Láng",
                "Thành phố Hà Nội", 5));
        components.add(new ComponentSuggestion("ALLEY", "Ngõ 8", "8", "00199", "Phường Láng",
                "Thành phố Hà Nội", 9));

        AddressAutocompleteResponse r = service.autocomplete("Số 12, Ngõ 8", 10);

        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::source)
                .containsOnly("ALLEY");
        assertThat(r.suggestions().get(0).detailAddress()).isEqualTo("Số 12, Ngõ 8");
        assertThat(r.suggestions()).extracting(AddressAutocompleteResponse.Suggestion::label)
                .contains("Ngõ 8", "Ngõ 80");
    }

    private static ComponentSuggestion street(String name, String ward, String wardName, long usage) {
        return new ComponentSuggestion("STREET", name, name, ward, wardName, "Thành phố Hà Nội", usage);
    }

    private static vn.pmtn.vnadmin.address.entity.Address address(
            int id, String normalized, String ward, String wardName, long usage) {
        var a = new vn.pmtn.vnadmin.address.entity.Address();
        a.setId(id);
        a.setNormalizedAddress(normalized);
        a.setRawAddress(normalized);
        a.setWardCode(ward);
        a.setWardName(wardName);
        a.setProvinceName("Thành phố Hà Nội");
        a.setUsageCount(usage);
        a.setLocationStatus("EMPTY");
        return a;
    }

    private static Building building(int id, String name, String type, String ward, String wardName, long usage) {
        Building b = new Building();
        b.setId(id);
        b.setName(name);
        b.setBuildingType(type);
        b.setWardCode(ward);
        b.setWardName(wardName);
        b.setProvinceName("Thành phố Hà Nội");
        b.setBuildingStatus("PENDING");
        b.setUsageCount(usage);
        return b;
    }
}
