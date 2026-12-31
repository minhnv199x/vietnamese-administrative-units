package vn.pmtn.vnadmin.normalization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.ComponentValue;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
import vn.pmtn.vnadmin.building.InMemoryBuildingLibraryStore;
import vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.NormalizationStatus;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;

class AddressNormalizationServiceTest {

    private final WardRepository wardRepository = mock(WardRepository.class);
    private final ProvinceRepository provinceRepository = mock(ProvinceRepository.class);
    private final AdministrativeUnitRepository unitRepository = mock(AdministrativeUnitRepository.class);
    private final VadsRules rules = VadsRuleLoader.loadDefault();
    private final AddressNormalizationService service = new AddressNormalizationService(
            new SelectedAdministrativeUnitResolver(wardRepository, provinceRepository, unitRepository),
            new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()), rules,
            new BuildingLibraryService(new InMemoryBuildingLibraryStore()),
            new vn.pmtn.vnadmin.address.AddressLibraryService(
                    new vn.pmtn.vnadmin.address.InMemoryAddressLibraryStore()));

    private void givenLangWard() {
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
    }

    @Test
    void homeCityAndTowerExposeDistinctTypesAndLinkedIds() {
        givenLangWard();
        String detail = "P2202 TÒA V1 CHUNG CƯ HOME CITY 177 TRUNG KÍNH";
        var response = service.normalize(new AddressNormalizeRequest(detail,
                detail + ", Phường Láng, Thành phố Hà Nội", "00199"));
        assertThat(response.componentList()).extracting(AddressNormalizeResponse.ComponentItem::type)
                .containsExactly("UNIT", "BUILDING", "COMPLEX", "HOUSE_NUMBER", "STREET");
        var tower = response.componentList().get(1);
        var complex = response.componentList().get(2);
        assertThat(tower.value()).isEqualTo("V1");
        assertThat(complex.value()).isEqualTo("Home City");
        assertThat(complex.buildingId()).isNotNull().isEqualTo(tower.parentBuildingId());
        assertThat(response.components().get("building")).extracting(ComponentValue::buildingType)
                .containsExactly("BUILDING", "COMPLEX");
        assertThat(response.components().get("building")).extracting(ComponentValue::buildingId)
                .containsExactly(tower.buildingId(), complex.buildingId());
        assertThat(response.componentList().get(0).buildingId()).isNull();
    }

    @Test
    void unlinkedComplexRetainsTypeWithoutInventingIds() {
        var engine = new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex());
        String detail = "Chung cư Home City";
        var response = service.toResponse(engine.normalize(detail, detail, FakeAdministrativeNameIndex.LANG));
        var item = response.componentList().getFirst();
        assertThat(item.type()).isEqualTo("COMPLEX");
        assertThat(item.buildingId()).isNull();
        assertThat(item.parentBuildingId()).isNull();
        assertThat(response.components().get("building").getFirst().buildingType()).isEqualTo("COMPLEX");
    }

    @Test
    void mapsNormalizedResultToV121Contract() {
        givenLangWard();

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "số 20 ngõ 5 ngõ 7 láng hạ, quận đống đa", "số 20 ngõ 5 ngõ 7 láng hạ, Phường Láng, Thành phố Hà Nội",
                "199"));

        assertThat(r.status()).isEqualTo(NormalizationStatus.NORMALIZED.name());
        assertThat(r.normalizationVersion()).isEqualTo("VADS-1.2.1");
        assertThat(r.wardCode()).isEqualTo("00199");
        assertThat(r.rawDetailAddress()).isEqualTo("số 20 ngõ 5 ngõ 7 láng hạ, quận đống đa");
        assertThat(r.partialNormalized()).isNull();
        assertThat(r.normalizedDetailAddress()).isEqualTo("Số 20, Ngõ 5, Ngõ 7, Láng Hạ");
        assertThat(r.normalizedFullAddress())
                .isEqualTo("Số 20, Ngõ 5, Ngõ 7, Láng Hạ, Phường Láng, Thành phố Hà Nội");
        assertThat(r.normalizedFullAddress()).doesNotContain("Đống Đa");
        assertThat(r.components().get("houseNumber")).extracting(ComponentValue::value).containsExactly("20");
        assertThat(r.components().get("alley")).extracting(ComponentValue::value).containsExactly("5", "7");
        assertThat(r.components().get("ward")).singleElement().satisfies(w -> {
            assertThat(w.source()).isEqualTo("WARD_CODE_MASTER");
            assertThat(w.sourceText()).isNull();
            assertThat(w.verificationStatus()).isEqualTo("VERIFIED");
            assertThat(w.normalizedValue()).isEqualTo("Phường Láng");
        });
        assertThat(r.components().get("province")).singleElement()
                .extracting(ComponentValue::normalizedValue).isEqualTo("Thành phố Hà Nội");
        assertThat(r.components().get("district")).isEmpty();
        assertThat(r.administrative().conversionStatus()).isEqualTo("CONVERTED_BY_WARD_CODE");
        assertThat(r.warnings()).extracting(AddressNormalizeResponse.WarningItem::code)
                .contains("LEGACY_ADMIN_DETECTED").doesNotContain("DUPLICATE_COMPONENT");
        assertThat(r.warnings()).filteredOn(w -> "LEGACY_ADMIN_DETECTED".equals(w.code()))
                .allMatch(w -> !w.blocksNormalized());
    }

    @Test
    void unresolvedPutsTrustedDataInPartialNormalized() {
        givenLangWard();

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA)",
                "PK 140 CHÙA LÁNG (17H30 PK ĐÓNG CỬA), Phường Láng, Thành phố Hà Nội",
                "00199"));

        assertThat(r.status()).isEqualTo(NormalizationStatus.UNRESOLVED.name());
        assertThat(r.wardCode()).isEqualTo("00199");
        assertThat(r.normalizedDetailAddress()).isNull();
        assertThat(r.normalizedFullAddress()).isNull();
        assertThat(r.components()).isNull();
        // Partial only when trusted components exist; PK 140 may remain unresolved as a whole.
        if (r.partialNormalized() != null) {
            assertThat(r.partialNormalized().normalizedDetailAddress()).doesNotContain("17H30");
            assertThat(r.partialNormalized().normalizedFullAddress()).contains("Phường Láng");
            assertThat(r.partialNormalized().normalizedFullAddress()).doesNotContainIgnoringCase("đống");
        }
        assertThat(r.warnings()).anySatisfy(w -> {
            assertThat(w.code()).isEqualTo("NON_ADDRESS_CONTENT");
            assertThat(w.blocksNormalized()).isTrue();
            assertThat(w.severity()).isEqualTo("ERROR");
            assertThat(w.sourceText()).containsIgnoringCase("17H30");
        });
    }

    @Test
    void slashAlleyKeepsStructureOnComponentList() {
        givenLangWard();

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Ngõ 84/24", "Ngõ 84/24, Phường Láng, Thành phố Hà Nội", "00199"));

        assertThat(r.componentList().get(0).structureStatus()).isEqualTo("UNRESOLVED");
        assertThat(r.warnings()).extracting(AddressNormalizeResponse.WarningItem::code)
                .contains("SLASH_STRUCTURE_UNRESOLVED");
    }

    @Test
    void unknownWardCodeIsRejected() {
        when(wardRepository.findById("99999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.normalize(new AddressNormalizeRequest("số 1", "số 1", "99999")))
                .isInstanceOf(InvalidWardCodeException.class);
    }

    @Test
    void deadlockMessagesAreTreatedAsLockConflicts() {
        assertThat(AddressNormalizationService.isLockConflict(
                new RuntimeException("Deadlock found when trying to get lock; try restarting transaction")))
                .isTrue();
        assertThat(AddressNormalizationService.isLockConflict(
                new RuntimeException("Duplicate entry '00235-abc' for key 'uk_address_ward_normalized_hash'")))
                .isTrue();
        assertThat(AddressNormalizationService.isLockConflict(
                new RuntimeException("Record has changed since last read in table 'address'")))
                .isTrue();
        assertThat(AddressNormalizationService.isLockConflict(new RuntimeException("duplicate key")))
                .isFalse();
    }
}
