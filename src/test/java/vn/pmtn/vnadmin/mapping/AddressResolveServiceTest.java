package vn.pmtn.vnadmin.mapping;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import vn.pmtn.vnadmin.mapping.service.AddressResolveService;
import vn.pmtn.vnadmin.parser.AdminUnit;

class AddressResolveServiceTest {

    @Test
    void completeNewRequiresProvinceAndWardCodes() {
        AdminUnit empty = new AdminUnit();
        assertFalse(AddressResolveService.isCompleteNew(empty));
        assertFalse(AddressResolveService.isCompleteNew(null));

        AdminUnit provinceOnly = new AdminUnit();
        provinceOnly.setProvinceCode("01");
        assertFalse(AddressResolveService.isCompleteNew(provinceOnly));

        AdminUnit complete = new AdminUnit();
        complete.setProvinceCode("01");
        complete.setWardCode("09877");
        assertTrue(AddressResolveService.isCompleteNew(complete));
    }

    @Test
    void completeLegacyRequiresProvinceDistrictAndWard() {
        AdminUnit partial = new AdminUnit();
        partial.setProvinceCode("79");
        partial.setWardCode("27007");
        assertFalse(AddressResolveService.isCompleteLegacy(partial));

        AdminUnit complete = new AdminUnit();
        complete.setProvinceCode("79");
        complete.setDistrictCode("766");
        complete.setWardCode("27007");
        assertTrue(AddressResolveService.isCompleteLegacy(complete));
    }
}
