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
                    new VadsAddressNormalizer(rules, new FakeAdministrativeNameIndex()), rules);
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
                .andExpect(jsonPath("$.standard").value("VADS"))
                .andExpect(jsonPath("$.version").value("1.0"))
                .andExpect(jsonPath("$.status").value("NORMALIZED"))
                .andExpect(jsonPath("$.normalizedDetailAddress")
                        .value("Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh"))
                .andExpect(jsonPath("$.normalizedAddress")
                        .value("Căn hộ 2515A, Tòa Gemek 2, Khu đô thị Nam An Khánh, Xã An Khánh, Thành phố Hà Nội"))
                .andExpect(jsonPath("$.components.unit.value").value("2515A"))
                .andExpect(jsonPath("$.components.unit.raw").value("p2515a"))
                .andExpect(jsonPath("$.components.unit.start").value(0))
                .andExpect(jsonPath("$.components.unit.end").value(6))
                .andExpect(jsonPath("$.components.unit.source").value("ABBREVIATION"))
                .andExpect(jsonPath("$.components.unit.structureStatus").doesNotExist())
                .andExpect(jsonPath("$.components.building.source").value("CONTEXT_INFERENCE"))
                .andExpect(jsonPath("$.components.urbanArea.text").value("Khu đô thị Nam An Khánh"))
                .andExpect(jsonPath("$.components.ward.code").value("09877"))
                .andExpect(jsonPath("$.components.province.fullName").value("Thành phố Hà Nội"))
                .andExpect(jsonPath("$.components.country").value("Việt Nam"))
                .andExpect(jsonPath("$.componentList.length()").value(3))
                .andExpect(jsonPath("$.componentList[0].structureStatus").doesNotExist())
                .andExpect(jsonPath("$.administrative.source").value("WARD_CODE"))
                .andExpect(jsonPath("$.administrative.conversionStatus").value("NOT_REQUIRED"))
                .andExpect(jsonPath("$.warnings[*].code").value(hasItem("BUILDING_UNVERIFIED")))
                .andExpect(jsonPath("$.unresolvedComponents.length()").value(0))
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
                .andExpect(jsonPath("$.components.alley.value").value("84/24"))
                .andExpect(jsonPath("$.components.alley.structureStatus").value("UNRESOLVED"))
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
