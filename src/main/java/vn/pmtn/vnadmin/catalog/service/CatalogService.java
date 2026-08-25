package vn.pmtn.vnadmin.catalog.service;

import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.api.dto.CurrentWardItem;
import vn.pmtn.vnadmin.api.dto.PageResponse;
import vn.pmtn.vnadmin.catalog.entity.LegacyDistrict;
import vn.pmtn.vnadmin.catalog.entity.LegacyProvince;
import vn.pmtn.vnadmin.catalog.entity.LegacyWard;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.LegacyDistrictRepository;
import vn.pmtn.vnadmin.catalog.repo.LegacyProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.LegacyWardRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.config.CodeNormalizer;

@Service
public class CatalogService {

    private static final int DEFAULT_PAGE_SIZE = 50;
    private static final int MAX_PAGE_SIZE = 200;

    private final ProvinceRepository provinceRepository;
    private final WardRepository wardRepository;
    private final LegacyProvinceRepository legacyProvinceRepository;
    private final LegacyDistrictRepository legacyDistrictRepository;
    private final LegacyWardRepository legacyWardRepository;

    public CatalogService(ProvinceRepository provinceRepository,
                          WardRepository wardRepository,
                          LegacyProvinceRepository legacyProvinceRepository,
                          LegacyDistrictRepository legacyDistrictRepository,
                          LegacyWardRepository legacyWardRepository) {
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
        this.legacyProvinceRepository = legacyProvinceRepository;
        this.legacyDistrictRepository = legacyDistrictRepository;
        this.legacyWardRepository = legacyWardRepository;
    }

    public List<Province> currentProvinces() {
        return provinceRepository.findAll();
    }

    public List<Ward> currentWards(String provinceCode) {
        return wardRepository.findByProvinceCodeOrderByCodeAsc(CodeNormalizer.province(provinceCode));
    }

    public PageResponse<CurrentWardItem> currentWardsPage(String q, int page, int size) {
        String query = q == null ? "" : q.trim();
        int pageIndex = Math.max(page, 0);
        int pageSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return PageResponse.from(
                wardRepository.searchCurrentWards(query, PageRequest.of(pageIndex, pageSize)));
    }

    public List<LegacyProvince> legacyProvinces() {
        return legacyProvinceRepository.findAll();
    }

    public List<LegacyDistrict> legacyDistricts(String provinceCode) {
        return legacyDistrictRepository.findByProvinceCodeOrderByCodeAsc(CodeNormalizer.province(provinceCode));
    }

    public List<LegacyWard> legacyWards(String provinceCode, String districtCode) {
        String pc = CodeNormalizer.province(provinceCode);
        String dc = CodeNormalizer.district(districtCode);
        if (pc == null || dc == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "provinceCode and districtCode required");
        }
        return legacyWardRepository.findByProvinceCodeAndDistrictCodeOrderByCodeAsc(pc, dc);
    }
}
