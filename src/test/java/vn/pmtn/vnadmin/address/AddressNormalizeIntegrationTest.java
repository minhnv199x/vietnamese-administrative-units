package vn.pmtn.vnadmin.address;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
import vn.pmtn.vnadmin.building.InMemoryBuildingLibraryStore;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.service.AddressNormalizationService;
import vn.pmtn.vnadmin.normalization.service.SelectedAdministrativeUnitResolver;

class AddressNormalizeIntegrationTest {

    private InMemoryAddressLibraryStore addressStore;
    private InMemoryBuildingLibraryStore buildingStore;
    private AddressNormalizationService service;

    @BeforeEach
    void setUp() {
        WardRepository wardRepository = mock(WardRepository.class);
        ProvinceRepository provinceRepository = mock(ProvinceRepository.class);
        AdministrativeUnitRepository unitRepository = mock(AdministrativeUnitRepository.class);
        Ward ward = new Ward();
        ward.setCode("00199");
        ward.setName("Láng");
        ward.setFullName("Phường Láng");
        ward.setProvinceCode("01");
        ward.setPostalCode("11500");
        ward.setAdministrativeUnitId(3);
        Province province = new Province();
        province.setCode("01");
        province.setName("Hà Nội");
        province.setFullName("Thành phố Hà Nội");
        province.setAdministrativeUnitId(1);
        AdministrativeUnit wardUnit = new AdministrativeUnit();
        wardUnit.setShortName("Phường");
        AdministrativeUnit cityUnit = new AdministrativeUnit();
        cityUnit.setShortName("Thành phố");
        when(wardRepository.findById("00199")).thenReturn(Optional.of(ward));
        when(provinceRepository.findById("01")).thenReturn(Optional.of(province));
        when(unitRepository.findById(3)).thenReturn(Optional.of(wardUnit));
        when(unitRepository.findById(1)).thenReturn(Optional.of(cityUnit));

        VadsRules rules = VadsRuleLoader.loadDefault();
        buildingStore = new InMemoryBuildingLibraryStore();
        addressStore = spy(new InMemoryAddressLibraryStore());
        service = new AddressNormalizationService(
                new SelectedAdministrativeUnitResolver(wardRepository, provinceRepository, unitRepository),
                new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()),
                rules,
                new BuildingLibraryService(buildingStore),
                new AddressLibraryService(addressStore),
                wardCode -> "00199".equals(wardCode)
                        ? vn.pmtn.vnadmin.gis.WardBbox.fromStoredEnvelope(
                                21.01055, 105.797617, 21.030351, 105.814926)
                        : null);
    }

    @Test
    void houseAddressGetsSelectedAddressWithoutBuilding() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.selectedLocation()).isNotNull();
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building()).isNull();
        assertThat(r.selectedLocation().address().locationStatus()).isEqualTo("EMPTY");
        assertThat(r.selectedLocation().address().latitude()).isNull();
        assertThat(r.selectedLocation().ward()).isNotNull();
        assertThat(r.selectedLocation().ward().bbox()).isEqualTo("105.797617,21.01055,105.814926,21.030351");
        assertThat(r.selectedLocation().ward().latitude()).isEqualTo(21.0204505);
        assertThat(r.selectedLocation().ward().longitude()).isEqualTo(105.8062715);
        assertThat(addressStore.addresses()).hasSize(1);
        assertThat(addressStore.components()).isNotEmpty();
        assertThat(addressStore.components()).extracting(c -> c.getComponentType())
                .contains("HOUSE_NUMBER", "ALLEY", "STREET");
    }

    @Test
    void componentFailureKeepsSelectedLocationAndAPersistedBuildingLink() {
        doThrow(new IllegalStateException("component write failed")).when(addressStore)
                .replaceComponents(any(), anyList());
        var selected = normalizeHomeCity().selectedLocation();
        assertThat(selected.ward()).isNotNull();
        assertThat(selected.address().addressId()).isNotNull();
        assertThat(selected.address().building().name()).isEqualTo("V1");
        var stored = addressStore.addresses().get(selected.address().addressId());
        assertThat(stored.getBuildingId()).isEqualTo(selected.address().building().buildingId());
        assertThat(stored.getUsageCount()).isEqualTo(1);
        assertThat(addressStore.components()).isEmpty();
    }

    @Test
    void componentLockRetryDoesNotCountTheAddressTwice() {
        doThrow(new org.springframework.dao.CannotAcquireLockException("temporary conflict"))
                .doCallRealMethod().when(addressStore).replaceComponents(any(), anyList());
        var selected = normalizeHomeCity().selectedLocation();
        assertThat(addressStore.components()).hasSize(5);
        assertThat(addressStore.addresses().get(selected.address().addressId()).getUsageCount()).isEqualTo(1);
    }

    private AddressNormalizeResponse normalizeHomeCity() {
        String detail = "P2202 TÒA V1 CHUNG CƯ HOME CITY 177 TRUNG KÍNH";
        return service.normalize(new AddressNormalizeRequest(detail, detail + ", Phường Láng, Thành phố Hà Nội", "00199"));
    }

    @Test
    void storedComponentsMatchResponse() {
        String detail = "P2202 TÒA V1 CHUNG CƯ HOME CITY 177 TRUNG KÍNH";
        var request = new AddressNormalizeRequest(detail, detail + ", Phường Láng, Thành phố Hà Nội", "00199");
        service.normalize(request);
        var response = service.normalize(request);
        var rows = addressStore.components();
        assertThat(rows).extracting(c -> c.getComponentType())
                .containsExactly("UNIT", "BUILDING", "COMPLEX", "HOUSE_NUMBER", "STREET");
        assertThat(rows.get(2).getBuildingId()).isNotNull().isEqualTo(response.componentList().get(1).parentBuildingId());
        for (var row : rows) {
            var item = response.componentList().get(row.getSeq());
            assertThat(row.getComponentType()).isEqualTo(item.type());
            assertThat(row.getBuildingId()).isEqualTo(item.buildingId());
        }
    }

    @Test
    void sameNormalizedHouseReusesAddressId() {
        AddressNormalizeResponse first = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));
        AddressNormalizeResponse second = service.normalize(new AddressNormalizeRequest(
                "Số 24 Ngõ 2 Ngọc Lâm",
                "Số 24 Ngõ 2 Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(first.normalizedDetailAddress()).isEqualTo(second.normalizedDetailAddress());
        assertThat(second.selectedLocation().address().addressId())
                .isEqualTo(first.selectedLocation().address().addressId());
        assertThat(addressStore.addresses()).hasSize(1);
    }

    @Test
    void unresolvedStillGetsAddressId() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)",
                "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA), Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.status()).isEqualTo("UNRESOLVED");
        assertThat(r.selectedLocation()).isNotNull();
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building()).isNull();
        assertThat(addressStore.addresses()).hasSize(1);
    }

    @Test
    void buildingAddressCreatesAddressAndBuilding() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Toà Gemek 2",
                "Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.selectedLocation()).isNotNull();
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building()).isNotNull();
        assertThat(r.selectedLocation().address().building().buildingId()).isNotNull();
        assertThat(addressStore.addresses()).hasSize(1);
        assertThat(addressStore.addresses().values().iterator().next().getBuildingId())
                .isEqualTo(r.selectedLocation().address().building().buildingId());
    }

    @Test
    void duplicateTowerWithoutParentReturnsSelectedBuildingNotAddress() {
        Building weak = buildingStore.seedPending(
                "Gemek 2", "tower", "gemek2", "00199", "01", "Toà Gemek 2");
        weak.setParentBuildingId(10);
        weak.setUsageCount(3);
        Building strong = buildingStore.seedPending(
                "Gemek 2", "tower", "gemek2", "00199", "01", "Toà Gemek 2");
        strong.setParentBuildingId(11);
        strong.setUsageCount(55);

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Căn hộ 2515A, Toà Gemek 2",
                "Căn hộ 2515A, Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.selectedLocation()).isNotNull();
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building().buildingId()).isEqualTo(strong.getId());
        assertThat(addressStore.addresses()).hasSize(1);
    }

    @Test
    void twoUnitsInSameTowerShareBuildingButKeepDistinctAddresses() {
        AddressNormalizeResponse first = service.normalize(new AddressNormalizeRequest(
                "Căn hộ 2515A, Toà Gemek 2",
                "Căn hộ 2515A, Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));
        AddressNormalizeResponse second = service.normalize(new AddressNormalizeRequest(
                "Căn hộ 1808, Toà Gemek 2",
                "Căn hộ 1808, Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(first.selectedLocation().address().building().buildingId())
                .isEqualTo(second.selectedLocation().address().building().buildingId());
        assertThat(first.selectedLocation().address().addressId())
                .isNotEqualTo(second.selectedLocation().address().addressId());
        assertThat(addressStore.addresses()).hasSize(2);
    }

    @Test
    void unresolvedWithBuildingComponentStillCreatesBuilding() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Toà Gemek 2, H. 12 Nguyễn Trãi",
                "Toà Gemek 2, H. 12 Nguyễn Trãi, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.status()).isEqualTo("UNRESOLVED");
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building()).isNotNull();
        assertThat(r.selectedLocation().address().building().buildingId()).isNotNull();
    }

    @Test
    void laterResolveOverwritesLinkedBuildingId() {
        AddressNormalizeResponse first = service.normalize(new AddressNormalizeRequest(
                "Toà Gemek 2",
                "Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));
        Integer addressId = first.selectedLocation().address().addressId();
        Integer buildingId = first.selectedLocation().address().building().buildingId();
        addressStore.addresses().get(addressId).setBuildingId(999);

        AddressNormalizeResponse second = service.normalize(new AddressNormalizeRequest(
                "Toà Gemek 2",
                "Toà Gemek 2, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(second.selectedLocation().address().addressId()).isEqualTo(addressId);
        assertThat(second.selectedLocation().address().building().buildingId()).isEqualTo(buildingId);
        assertThat(addressStore.addresses().get(addressId).getBuildingId()).isEqualTo(buildingId);
    }

    @Test
    void missingBuildingOnLaterParseKeepsPreviousBuildingLink() {
        AddressNormalizeResponse first = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));
        Building linked = buildingStore.seedPending(
                "Gemek 2", "tower", "gemek2", "00199", "01", "Toà Gemek 2");
        Integer addressId = first.selectedLocation().address().addressId();
        addressStore.addresses().get(addressId).setBuildingId(linked.getId());

        AddressNormalizeResponse second = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(second.selectedLocation().address().addressId()).isEqualTo(addressId);
        assertThat(second.selectedLocation().address().building().buildingId()).isEqualTo(linked.getId());
    }

    @Test
    void hyphenSeparatedBuildingAddressIsRewrittenThenNormalized() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "PHÒNG 912- TOÀ CT2- CHUNG CƯ GEMEK 2- NGÕ 2- NGỌC LÂM",
                "PHÒNG 912- TOÀ CT2- CHUNG CƯ GEMEK 2- NGÕ 2- NGỌC LÂM, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.rawDetailAddress()).isEqualTo("PHÒNG 912- TOÀ CT2- CHUNG CƯ GEMEK 2- NGÕ 2- NGỌC LÂM");
        assertThat(r.normalizedDetailAddress()).contains("Gemek 2");
        assertThat(r.normalizedDetailAddress()).doesNotContain("Ngọc Lâm-");
        assertThat(buildingStore.buildings().values())
                .extracting(Building::getName)
                .noneMatch(name -> name != null && name.length() > 40);
    }

    @Test
    void overlongBuildingNameKeepsNormalizeResultButDoesNotCreateBuilding() {
        String detail = "Chung cư Myzuki Nguyễn Văn Linh Bình Hưng Bình Chánh";
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                detail,
                detail + ", Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.normalizedDetailAddress()).isNotBlank();
        assertThat(r.normalizedDetailAddress()).contains("Myzuki");
        assertThat(r.selectedLocation().address().addressId()).isNotNull();
        assertThat(r.selectedLocation().address().building()).isNull();
        assertThat(buildingStore.buildings()).isEmpty();
        assertThat(addressStore.addresses()).hasSize(1);
    }

    @Test
    void verifiedAddressReturnsLatLongOnNormalize() {
        AddressNormalizeResponse first = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));
        addressStore.markVerified(first.selectedLocation().address().addressId(), 21.028511, 105.854167);

        AddressNormalizeResponse second = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm",
                "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(second.selectedLocation().address().locationStatus()).isEqualTo("VERIFIED");
        assertThat(second.selectedLocation().address().latitude()).isEqualTo(21.028511);
        assertThat(second.selectedLocation().address().longitude()).isEqualTo(105.854167);
    }
}
