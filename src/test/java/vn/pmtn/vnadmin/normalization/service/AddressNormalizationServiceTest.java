package vn.pmtn.vnadmin.normalization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeRequest;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.AdminUnitItem;
import vn.pmtn.vnadmin.api.dto.normalization.AddressNormalizeResponse.ComponentItem;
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

class AddressNormalizationServiceTest {

    private final WardRepository wardRepository = mock(WardRepository.class);
    private final ProvinceRepository provinceRepository = mock(ProvinceRepository.class);
    private final AdministrativeUnitRepository unitRepository = mock(AdministrativeUnitRepository.class);
    private final VadsRules rules = VadsRuleLoader.loadDefault();
    private final AddressNormalizationService service = new AddressNormalizationService(
            new SelectedAdministrativeUnitResolver(wardRepository, provinceRepository, unitRepository),
            new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()), rules);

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
    void mapsResultToVadsContract() {
        givenLangWard();

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "số 20 ngõ 5 ngõ 7 láng hạ, quận đống đa", "số 20 ngõ 5 ngõ 7 láng hạ, Phường Láng, Thành phố Hà Nội",
                "199"));

        assertThat(r.standard()).isEqualTo("VADS");
        assertThat(r.version()).isEqualTo("1.0");
        assertThat(r.normalizedAddress())
                .isEqualTo("Số nhà 20, Ngõ 5, Ngõ 7, Láng Hạ, Phường Láng, Thành phố Hà Nội");
        assertThat(r.componentList()).hasSize(4);
        assertThat(((ComponentItem) r.components().get("alley")).value()).isEqualTo("5");
        assertThat(((ComponentItem) r.components().get("alley")).structureStatus()).isNull();
        assertThat(((ComponentItem) r.components().get("houseNumber")).structureStatus()).isNull();
        assertThat(r.components().get("houseNumberRaw")).isEqualTo("20");
        assertThat(r.components().get("ward")).isEqualTo(new AdminUnitItem("00199", "Láng", "Phường Láng", "Phường"));
        assertThat(r.components().get("postalCode")).isEqualTo("11500");
        assertThat(r.administrative().conversionStatus()).isEqualTo("CONVERTED_BY_WARD_CODE");
        assertThat(r.administrative().legacyAddress()).isEqualTo("quận đống đa");
        assertThat(r.administrative().mentions()).singleElement()
                .satisfies(m -> assertThat(m.start()).isEqualTo("số 20 ngõ 5 ngõ 7 láng hạ, ".length()));
        assertThat(r.warnings()).extracting(AddressNormalizeResponse.WarningItem::code)
                .contains("LEGACY_ADMIN_DETECTED").doesNotContain("DUPLICATE_COMPONENT");
        assertThat(r.sourceMetadata().rulesVersion()).isEqualTo(rules.rulesVersion());
    }

    @Test
    void slashAlleyMapsStructureStatusUnresolved() {
        givenLangWard();

        AddressNormalizeResponse r = service.normalize(new AddressNormalizeRequest(
                "Ngõ 84/24", "Ngõ 84/24, Phường Láng, Thành phố Hà Nội", "00199"));

        ComponentItem alley = (ComponentItem) r.components().get("alley");
        assertThat(alley.value()).isEqualTo("84/24");
        assertThat(alley.structureStatus()).isEqualTo("UNRESOLVED");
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
}
