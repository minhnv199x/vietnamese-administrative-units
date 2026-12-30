package vn.pmtn.vnadmin.normalization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex.LANG;

import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.service.AddressNormalizationService;
import vn.pmtn.vnadmin.normalization.service.SelectedAdministrativeUnitResolver;

/** Plan v1.2.1 — two-status response contract. */
class VadsResponseContractV121Test {

    private static AddressNormalizationService service;

    @BeforeAll
    static void setUp() {
        WardRepository wards = mock(WardRepository.class);
        ProvinceRepository provinces = mock(ProvinceRepository.class);
        AdministrativeUnitRepository units = mock(AdministrativeUnitRepository.class);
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
        when(wards.findById("00199")).thenReturn(Optional.of(ward));
        when(provinces.findById("01")).thenReturn(Optional.of(province));
        when(units.findById(3)).thenReturn(Optional.of(wardUnit));
        when(units.findById(1)).thenReturn(Optional.of(cityUnit));

        VadsRules rules = VadsRuleLoader.loadDefault();
        service = new AddressNormalizationService(
                new SelectedAdministrativeUnitResolver(wards, provinces, units),
                new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()),
                rules,
                new vn.pmtn.vnadmin.building.BuildingLibraryService(
                        new vn.pmtn.vnadmin.building.InMemoryBuildingLibraryStore()),
                new vn.pmtn.vnadmin.address.AddressLibraryService(
                        new vn.pmtn.vnadmin.address.InMemoryAddressLibraryStore()));
    }

    @Test
    void normalizedHasRootFieldsAndEmptyPartial() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Số 24, Ngõ 2, Ngọc Lâm", "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng, Hà Nội", "00199"));
        assertThat(r.status()).isEqualTo("NORMALIZED");
        assertThat(r.wardCode()).isEqualTo("00199");
        assertThat(r.normalizedDetailAddress()).isNotBlank();
        assertThat(r.normalizedFullAddress()).startsWith(r.normalizedDetailAddress());
        assertThat(r.normalizedFullAddress()).contains("Phường Láng");
        assertThat(r.normalizedFullAddress()).contains("Thành phố Hà Nội");
        assertThat(r.components()).isNotNull();
        assertThat(r.partialNormalized()).isNull();
        assertThat(r.warnings()).noneMatch(AddressNormalizeResponse.WarningItem::blocksNormalized);
    }

    @Test
    void unresolvedRootFieldsNullWithNonAddressWarning() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "SỐ 20 (GỌI TRƯỚC KHI ĐẾN)", "SỐ 20 (GỌI TRƯỚC KHI ĐẾN), Phường Láng, Hà Nội", "00199"));
        assertThat(r.status()).isEqualTo("UNRESOLVED");
        assertThat(r.wardCode()).isEqualTo("00199");
        assertThat(r.normalizedDetailAddress()).isNull();
        assertThat(r.normalizedFullAddress()).isNull();
        assertThat(r.components()).isNull();
        assertThat(r.warnings()).anyMatch(w -> "NON_ADDRESS_CONTENT".equals(w.code()) && w.blocksNormalized());
        if (r.partialNormalized() != null) {
            assertThat(r.partialNormalized().normalizedDetailAddress()).contains("20");
            assertThat(r.partialNormalized().normalizedDetailAddress()).doesNotContainIgnoringCase("GỌI");
            assertThat(r.partialNormalized().normalizedFullAddress()).contains("Phường Láng");
        }
    }

    @Test
    void pureNoteIsUnresolved() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30",
                "GỌI ANH A KHI ĐẾN, ĐÓNG CỬA 17H30, Phường Láng, Hà Nội",
                "00199"));
        assertThat(r.status()).isEqualTo("UNRESOLVED");
        assertThat(r.normalizedDetailAddress()).isNull();
        assertThat(r.normalizedFullAddress()).isNull();
        assertThat(r.components()).isNull();
    }

    @Test
    void engineStatusMatchesTwoValueContract() {
        NormalizationResult ok = new VadsAddressNormalizer(VadsRuleLoader.loadDefault(), new FakeAdministrativeNameIndex())
                .normalize("Số 24, Ngõ 2, Ngọc Lâm", "Số 24, Ngõ 2, Ngọc Lâm, Phường Láng", LANG);
        assertThat(ok.status()).isIn(NormalizationStatus.NORMALIZED, NormalizationStatus.UNRESOLVED);
        assertThat(NormalizationStatus.values()).containsExactly(
                NormalizationStatus.NORMALIZED, NormalizationStatus.UNRESOLVED);
    }

    @Test
    void landmarkOnlyIsUnresolvedWithPartial() {
        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "GẦN CÂY XĂNG THẠCH BÌNH",
                "GẦN CÂY XĂNG THẠCH BÌNH, Phường Láng, Hà Nội",
                "00199"));
        assertThat(r.status()).isEqualTo("UNRESOLVED");
        assertThat(r.normalizedDetailAddress()).isNull();
        assertThat(r.normalizedFullAddress()).isNull();
        assertThat(r.components()).isNull();
        assertThat(r.warnings()).anyMatch(w -> "LANDMARK_ONLY".equals(w.code()) && w.blocksNormalized());
        assertThat(r.partialNormalized()).isNotNull();
        assertThat(r.partialNormalized().normalizedDetailAddress()).isNotBlank();
        assertThat(r.partialNormalized().normalizedFullAddress()).contains("Phường Láng");
    }

    @Test
    void normalizedDoesNotPutPartialAtRoot_andUnresolvedKeepsRootNull() {
        AddressNormalizeResponse ok = service.normalize(new AddressNormalizeRequest(
                "HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE",
                "HOA PHƯỢNG 7 SN 22 VINHOME RIVERSIDE, Phường Láng, Hà Nội",
                "00199"));
        assertThat(ok.status()).isEqualTo("NORMALIZED");
        assertThat(ok.normalizedDetailAddress()).isNotBlank();
        assertThat(ok.partialNormalized()).isNull();
        assertThat(ok.warnings()).noneMatch(w -> "COMPONENT_TYPE_UNRESOLVED".equals(w.code()));

        AddressNormalizeResponse bad = service.normalize(new AddressNormalizeRequest(
                "SỐ 20 (GỌI TRƯỚC KHI ĐẾN)", "SỐ 20 (GỌI TRƯỚC KHI ĐẾN), Phường Láng, Hà Nội", "00199"));
        assertThat(bad.status()).isEqualTo("UNRESOLVED");
        assertThat(bad.normalizedDetailAddress()).isNull();
        assertThat(bad.normalizedFullAddress()).isNull();
        assertThat(bad.components()).isNull();
        if (bad.partialNormalized() != null) {
            assertThat(bad.partialNormalized().normalizedDetailAddress()).isNotBlank();
        }
    }
}
