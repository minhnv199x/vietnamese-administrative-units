package vn.pmtn.vnadmin.mapping;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.api.dto.CompactUnitInfo;
import vn.pmtn.vnadmin.api.dto.ProvinceConvertRequest;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.mapping.repo.WardMappingRepository;
import vn.pmtn.vnadmin.mapping.service.ProvinceConvertService;
import vn.pmtn.vnadmin.parser.LegacyProvinceExactMatcher;

class ProvinceConvertServiceTest {

    private LegacyProvinceExactMatcher matcher;
    private WardMappingRepository wardMappingRepository;
    private ProvinceRepository provinceRepository;
    private AdministrativeUnitRepository administrativeUnitRepository;
    private ProvinceConvertService service;

    @BeforeEach
    void setUp() {
        matcher = mock(LegacyProvinceExactMatcher.class);
        wardMappingRepository = mock(WardMappingRepository.class);
        provinceRepository = mock(ProvinceRepository.class);
        administrativeUnitRepository = mock(AdministrativeUnitRepository.class);
        service = new ProvinceConvertService(
                matcher,
                wardMappingRepository,
                provinceRepository,
                administrativeUnitRepository);
    }

    @Test
    void convertFromAddress_vinhPhucToPhuTho() {
        when(matcher.findProvinceCode("Tỉnh Vĩnh Phúc")).thenReturn("26");
        when(wardMappingRepository.findDistinctNewProvinceCodesByLegacyProvinceCode("26"))
                .thenReturn(List.of("25"));

        Province neu = new Province();
        neu.setCode("25");
        neu.setName("Phú Thọ");
        neu.setFullName("Tỉnh Phú Thọ");
        neu.setAdministrativeUnitId(2);
        when(provinceRepository.findById("25")).thenReturn(Optional.of(neu));

        AdministrativeUnit unit = new AdministrativeUnit();
        unit.setId(2);
        unit.setShortName("Tỉnh");
        when(administrativeUnitRepository.findById(2)).thenReturn(Optional.of(unit));

        ProvinceConvertRequest request = new ProvinceConvertRequest();
        request.setAddress("Tỉnh Vĩnh Phúc");

        CompactUnitInfo response = service.convert(request);

        assertEquals("25", response.getCode());
        assertEquals("Phú Thọ", response.getName());
        assertEquals("Tỉnh Phú Thọ", response.getFullName());
        assertEquals("Tỉnh", response.getPrefix());
    }

    @Test
    void convert_rejectsNonExactProvinceName() {
        when(matcher.findProvinceCode("Tỉnh Vĩnh Pha")).thenReturn(null);

        ProvinceConvertRequest request = new ProvinceConvertRequest();
        request.setAddress("Tỉnh Vĩnh Pha");

        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.convert(request));
        assertEquals(400, ex.getStatusCode().value());
    }

    @Test
    void convert_notFoundWhenNoMapping() {
        when(wardMappingRepository.findDistinctNewProvinceCodesByLegacyProvinceCode("26"))
                .thenReturn(List.of());
        ProvinceConvertRequest request = new ProvinceConvertRequest();
        request.setLegacyProvinceCode("26");
        assertThrows(ResponseStatusException.class, () -> service.convert(request));
    }
}
