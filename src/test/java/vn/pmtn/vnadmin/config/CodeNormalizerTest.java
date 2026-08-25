package vn.pmtn.vnadmin.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CodeNormalizerTest {

    @Test
    void padsCodes() {
        assertEquals("01", CodeNormalizer.province("1"));
        assertEquals("001", CodeNormalizer.district("1"));
        assertEquals("00097", CodeNormalizer.ward("97"));
        assertEquals("00001", CodeNormalizer.ward("1.0"));
    }
}
