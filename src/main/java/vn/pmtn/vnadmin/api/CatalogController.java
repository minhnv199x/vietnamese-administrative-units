package vn.pmtn.vnadmin.api;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.pmtn.vnadmin.api.dto.CurrentWardItem;
import vn.pmtn.vnadmin.api.dto.PageResponse;
import vn.pmtn.vnadmin.catalog.entity.LegacyDistrict;
import vn.pmtn.vnadmin.catalog.entity.LegacyProvince;
import vn.pmtn.vnadmin.catalog.entity.LegacyWard;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.service.CatalogService;

@RestController
@RequestMapping("/api/v1")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/current/provinces")
    public List<Province> currentProvinces() {
        return catalogService.currentProvinces();
    }

    @GetMapping("/current/wards")
    public PageResponse<CurrentWardItem> currentWardsPage(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return catalogService.currentWardsPage(q, page, size);
    }

    @GetMapping("/current/provinces/{provinceCode}/wards")
    public List<Ward> currentWards(@PathVariable String provinceCode) {
        return catalogService.currentWards(provinceCode);
    }

    @GetMapping("/legacy/provinces")
    public List<LegacyProvince> legacyProvinces() {
        return catalogService.legacyProvinces();
    }

    @GetMapping("/legacy/provinces/{provinceCode}/districts")
    public List<LegacyDistrict> legacyDistricts(@PathVariable String provinceCode) {
        return catalogService.legacyDistricts(provinceCode);
    }

    @GetMapping("/legacy/provinces/{provinceCode}/districts/{districtCode}/wards")
    public List<LegacyWard> legacyWards(@PathVariable String provinceCode,
                                        @PathVariable String districtCode) {
        return catalogService.legacyWards(provinceCode, districtCode);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
