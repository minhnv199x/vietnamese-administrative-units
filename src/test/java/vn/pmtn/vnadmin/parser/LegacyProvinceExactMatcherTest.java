package vn.pmtn.vnadmin.parser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class LegacyProvinceExactMatcherTest {

    private static LegacyProvinceExactMatcher matcher;

    @BeforeAll
    static void setup() throws Exception {
        ParserDataStore store = new ParserDataStore(
                new ObjectMapper(),
                new ClassPathResource("parser/parser_legacy.json"),
                new ClassPathResource("parser/parser_from_2025.json"));
        store.load();
        matcher = new LegacyProvinceExactMatcher(store);
    }

    @Test
    void exactProvinceName_vinhPhuc() {
        assertEquals("26", matcher.findProvinceCode("Tỉnh Vĩnh Phúc"));
        assertEquals("26", matcher.findProvinceCode("Vĩnh Phúc"));
    }

    @Test
    void typo_doesNotMatchPartialOrDistrict() {
        // Must NOT become Nghệ An via district "Vinh"
        assertNull(matcher.findProvinceCode("Tỉnh Vĩnh Pha"));
        assertNull(matcher.findProvinceCode("Vinh"));
    }

    @Test
    void blank_returnsNull() {
        assertNull(matcher.findProvinceCode(""));
        assertNull(matcher.findProvinceCode(null));
    }
}
