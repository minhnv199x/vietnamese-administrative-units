package vn.pmtn.vnadmin.parser;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class AddressParseServiceTest {

    private static AddressParseService service;

    @BeforeAll
    static void setup() throws Exception {
        ParserDataStore store = new ParserDataStore(
                new ObjectMapper(),
                new ClassPathResource("parser/parser_legacy.json"),
                new ClassPathResource("parser/parser_from_2025.json"));
        store.load();
        service = new AddressParseService(
                new From2025AddressParser(store),
                new LegacyAddressParser(store));
    }

    @Test
    void parseFrom2025_hcmSample() {
        AdminUnit unit = service.parse("70 nguyễn sỹ sách, tan son, hcm", ParseMode.FROM_2025, true, 2);
        assertNotNull(unit.getProvinceKey());
        assertTrue(unit.getProvinceKey().contains("hochiminh")
                || (unit.getProvince() != null && unit.getProvince().toLowerCase().contains("hồ chí minh")));
    }

    @Test
    void parseLegacy_keepsDistrict() {
        AdminUnit unit = service.parse("đường 15, long bình, quận 9, hcm", ParseMode.LEGACY, true, 3);
        assertNotNull(unit.getProvince());
        assertTrue(unit.isShowDistrict());
    }
}
