package vn.pmtn.vnadmin.api;

import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.pmtn.vnadmin.building.BuildingLibraryService;
import vn.pmtn.vnadmin.building.InMemoryBuildingLibraryStore;
import vn.pmtn.vnadmin.normalization.FakeAdministrativeNameIndex;
import vn.pmtn.vnadmin.normalization.VadsAddressNormalizer;
import vn.pmtn.vnadmin.normalization.rules.VadsRuleLoader;
import vn.pmtn.vnadmin.normalization.rules.VadsRules;
import vn.pmtn.vnadmin.normalization.service.AddressNormalizationService;
import vn.pmtn.vnadmin.normalization.service.InvalidWardCodeException;
import vn.pmtn.vnadmin.normalization.service.SelectedAdministrativeUnitResolver;

@WebMvcTest(AddressNormalizationController.class)
class AddressNormalizationControllerTest {

    @TestConfiguration
    static class Config {
        @Bean
        VadsRules vadsRules() {
            return VadsRuleLoader.loadDefault();
        }

        @Bean
        AddressNormalizationService addressNormalizationService(SelectedAdministrativeUnitResolver resolver,
                                                                VadsRules rules) {
            return new AddressNormalizationService(resolver,
                    new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()), rules,
                    new BuildingLibraryService(new InMemoryBuildingLibraryStore()),
                    new vn.pmtn.vnadmin.address.AddressLibraryService(
                            new vn.pmtn.vnadmin.address.InMemoryAddressLibraryStore()),
                    wardCode -> "09877".equals(wardCode)
                            ? vn.pmtn.vnadmin.gis.WardBbox.fromStoredEnvelope(
                                    20.955372, 105.663925, 21.011152, 105.742777)
                            : null);
        }
    }

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private SelectedAdministrativeUnitResolver resolver;

    @BeforeEach
    void setUp() {
        when(resolver.resolve(eq("09877"))).thenReturn(FakeAdministrativeNameIndex.AN_KHANH);
        when(resolver.resolve(eq("9877"))).thenReturn(FakeAdministrativeNameIndex.AN_KHANH);
    }

    @Test
    void normalizesAddress() throws Exception {
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content("""
                        {"detailAddress": "p2515a gemek 2 kđt nam an khánh",
                         "fullAddress": "p2515a gemek 2 kđt nam an khánh, Xã An Khánh, Thành phố Hà Nội",
                         "wardCode": "9877"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.normalizationVersion").value("VADS-1.2.1"))
                .andExpect(jsonPath("$.status").value("NORMALIZED"))
                .andExpect(jsonPath("$.partialNormalized").doesNotExist())
                .andExpect(jsonPath("$.rawAddress").doesNotExist())
                .andExpect(jsonPath("$.wardCode").value("09877"))
                .andExpect(jsonPath("$.rawDetailAddress").value("p2515a gemek 2 kđt nam an khánh"))
                .andExpect(jsonPath("$.normalizedDetailAddress")
                        .value("Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh"))
                .andExpect(jsonPath("$.normalizedFullAddress")
                        .value("Căn hộ 2515A, Toà Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội"))
                .andExpect(jsonPath("$.components.unit[0].value").value("2515A"))
                .andExpect(jsonPath("$.components.unit[0].sourceText").value("p2515a"))
                .andExpect(jsonPath("$.components.unit[0].verificationStatus").value("RECOGNIZED"))
                .andExpect(jsonPath("$.components.building[0].value").exists())
                .andExpect(jsonPath("$.components.urbanArea[0].value").exists())
                .andExpect(jsonPath("$.selectedLocation.type").doesNotExist())
                .andExpect(jsonPath("$.selectedLocation.building").doesNotExist())
                .andExpect(jsonPath("$.selectedLocation.address.addressId").isNumber())
                .andExpect(jsonPath("$.selectedLocation.address.buildingId").doesNotExist())
                .andExpect(jsonPath("$.selectedLocation.address.building.buildingId").isNumber())
                .andExpect(jsonPath("$.selectedLocation.address.building.displayName").value("Toà Gemek 2"))
                .andExpect(jsonPath("$.selectedLocation.address.building.buildingType").value("BUILDING"))
                .andExpect(jsonPath("$.selectedLocation.address.building.locationStatus").value("EMPTY"))
                .andExpect(jsonPath("$.selectedLocation.address.building.latitude").doesNotExist())
                .andExpect(jsonPath("$.selectedLocation.ward.bbox")
                        .value("105.663925,20.955372,105.742777,21.011152"))
                .andExpect(jsonPath("$.selectedLocation.ward.latitude").value(20.983262))
                .andExpect(jsonPath("$.selectedLocation.ward.longitude").value(105.703351))
                .andExpect(jsonPath("$.selectedBuilding").doesNotExist())
                .andExpect(jsonPath("$.selectedAddress").doesNotExist())
                .andExpect(jsonPath("$.components.ward[0].source").value("WARD_CODE_MASTER"))
                .andExpect(jsonPath("$.components.ward[0].sourceText").doesNotExist())
                .andExpect(jsonPath("$.components.province[0].normalizedValue").value("Thành phố Hà Nội"))
                .andExpect(jsonPath("$.components.district").isEmpty())
                .andExpect(jsonPath("$.componentList.length()").value(3))
                .andExpect(jsonPath("$.administrative.source").value("WARD_CODE"))
                .andExpect(jsonPath("$.administrative.conversionStatus").value("NOT_REQUIRED"))
                .andExpect(jsonPath("$.warnings[*].code").value(hasItem("BUILDING_UNVERIFIED")))
                .andExpect(jsonPath("$.sourceMetadata.engine").value("vads-rule-based"));
    }

    @Test
    void slashAlleyIncludesStructureStatusUnresolved() throws Exception {
        when(resolver.resolve(eq("00199"))).thenReturn(FakeAdministrativeNameIndex.LANG);
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content("""
                        {"detailAddress": "Ngõ 84/24",
                         "fullAddress": "Ngõ 84/24, Phường Láng, Thành phố Hà Nội",
                         "wardCode": "00199"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.alley[0].value").value("84/24"))
                .andExpect(jsonPath("$.componentList[0].structureStatus").value("UNRESOLVED"))
                .andExpect(jsonPath("$.warnings[*].code").value(hasItem("SLASH_STRUCTURE_UNRESOLVED")));
    }

    @Test
    void rejectsMissingFields() throws Exception {
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content("""
                        {"detailAddress": " ", "wardCode": "09877"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.fieldErrors.detailAddress").exists())
                .andExpect(jsonPath("$.fieldErrors.fullAddress").exists());
    }

    @Test
    void rejectsTooLongDetailAddress() throws Exception {
        String longText = "a".repeat(501);
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content(
                        "{\"detailAddress\":\"" + longText + "\",\"fullAddress\":\"x\",\"wardCode\":\"09877\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.detailAddress").exists());
    }

    @Test
    void rejectsUnknownWardCode() throws Exception {
        when(resolver.resolve(anyString())).thenThrow(new InvalidWardCodeException("99999"));
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content("""
                        {"detailAddress": "số 1", "fullAddress": "số 1", "wardCode": "99999"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.wardCode").exists());
    }

    @Test
    void rejectsMalformedJson() throws Exception {
        mvc.perform(post("/api/v1/addresses/normalize").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }
}
