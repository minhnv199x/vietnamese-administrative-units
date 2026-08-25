package vn.pmtn.vnadmin.mapping;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.api.dto.ConvertCandidate;

class ConvertCandidateFlagTest {

    @Test
    void dividedWardExposesDefaultFlag() {
        ConvertCandidate a = new ConvertCandidate();
        a.setNewWardCode("00025");
        a.setDefault(true);
        ConvertCandidate b = new ConvertCandidate();
        b.setNewWardCode("00008");
        b.setDefault(false);
        List<ConvertCandidate> candidates = List.of(a, b);
        assertTrue(candidates.stream().anyMatch(ConvertCandidate::isDefault));
        assertFalse(candidates.stream().allMatch(ConvertCandidate::isDefault));
    }
}
