package vn.pmtn.vnadmin.mapping.service;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.api.dto.CompactUnitInfo;
import vn.pmtn.vnadmin.api.dto.ProvinceConvertRequest;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.config.CodeNormalizer;
import vn.pmtn.vnadmin.mapping.repo.WardMappingRepository;
import vn.pmtn.vnadmin.parser.LegacyProvinceExactMatcher;

/**
 * Convert legacy province → new province only.
 * Address matching uses exact legacy province/city keywords only (no district/ward).
 * Mapping is derived from ward_mapping.
 */
@Service
public class ProvinceConvertService {

    private final LegacyProvinceExactMatcher legacyProvinceExactMatcher;
    private final WardMappingRepository wardMappingRepository;
    private final ProvinceRepository provinceRepository;
    private final AdministrativeUnitRepository administrativeUnitRepository;

    public ProvinceConvertService(LegacyProvinceExactMatcher legacyProvinceExactMatcher,
                                  WardMappingRepository wardMappingRepository,
                                  ProvinceRepository provinceRepository,
                                  AdministrativeUnitRepository administrativeUnitRepository) {
        this.legacyProvinceExactMatcher = legacyProvinceExactMatcher;
        this.wardMappingRepository = wardMappingRepository;
        this.provinceRepository = provinceRepository;
        this.administrativeUnitRepository = administrativeUnitRepository;
    }

    public CompactUnitInfo convert(ProvinceConvertRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "request is required");
        }

        String legacyCode = CodeNormalizer.province(request.getLegacyProvinceCode());
        if (legacyCode == null && request.getAddress() != null && !request.getAddress().isBlank()) {
            legacyCode = legacyProvinceExactMatcher.findProvinceCode(request.getAddress());
            if (legacyCode == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Address is not an exact legacy province/city name: " + request.getAddress());
            }
        }
        if (legacyCode == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "legacyProvinceCode or address is required");
        }

        List<String> newCodes = wardMappingRepository
                .findDistinctNewProvinceCodesByLegacyProvinceCode(legacyCode);
        if (newCodes.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "No province mapping found for legacy province " + legacyCode);
        }

        return toNewProvinceInfo(newCodes.getFirst());
    }

    private CompactUnitInfo toNewProvinceInfo(String code) {
        Province p = provinceRepository.findById(code)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Province not found: " + code));
        CompactUnitInfo info = new CompactUnitInfo();
        info.setCode(p.getCode());
        info.setName(p.getName());
        info.setFullName(p.getFullName());
        if (p.getAdministrativeUnitId() != null) {
            administrativeUnitRepository.findById(p.getAdministrativeUnitId())
                    .map(AdministrativeUnit::getShortName)
                    .ifPresent(info::setPrefix);
        }
        return info;
    }
}
