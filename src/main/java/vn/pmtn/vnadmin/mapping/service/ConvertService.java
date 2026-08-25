package vn.pmtn.vnadmin.mapping.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.api.dto.ConvertCandidate;
import vn.pmtn.vnadmin.api.dto.ConvertRequest;
import vn.pmtn.vnadmin.api.dto.ConvertResponse;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.config.CodeNormalizer;
import vn.pmtn.vnadmin.gis.GisQueryService;
import vn.pmtn.vnadmin.mapping.entity.WardMapping;
import vn.pmtn.vnadmin.mapping.repo.WardMappingRepository;
import vn.pmtn.vnadmin.parser.AddressParseService;
import vn.pmtn.vnadmin.parser.AdminUnit;
import vn.pmtn.vnadmin.parser.ParseMode;

@Service
public class ConvertService {

    private final WardMappingRepository wardMappingRepository;
    private final ProvinceRepository provinceRepository;
    private final WardRepository wardRepository;
    private final AddressParseService addressParseService;
    private final GisQueryService gisQueryService;

    public ConvertService(WardMappingRepository wardMappingRepository,
                          ProvinceRepository provinceRepository,
                          WardRepository wardRepository,
                          AddressParseService addressParseService,
                          GisQueryService gisQueryService) {
        this.wardMappingRepository = wardMappingRepository;
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
        this.addressParseService = addressParseService;
        this.gisQueryService = gisQueryService;
    }

    public ConvertResponse convert(ConvertRequest request) {
        String provinceCode = CodeNormalizer.province(request.getLegacyProvinceCode());
        String districtCode = CodeNormalizer.district(request.getLegacyDistrictCode());
        String wardCode = CodeNormalizer.ward(request.getLegacyWardCode());
        String street = null;

        if (request.isParseFirst() && request.getAddress() != null && !request.getAddress().isBlank()) {
            AdminUnit parsed = addressParseService.parse(request.getAddress(), ParseMode.LEGACY, true, 3);
            provinceCode = CodeNormalizer.province(parsed.getProvinceCode());
            districtCode = CodeNormalizer.district(parsed.getDistrictCode());
            wardCode = CodeNormalizer.ward(parsed.getWardCode());
            street = parsed.getStreet();
            if (request.getLat() == null && parsed.getLatitude() != null) {
                request.setLat(parsed.getLatitude());
            }
            if (request.getLon() == null && parsed.getLongitude() != null) {
                request.setLon(parsed.getLongitude());
            }
        }

        if (provinceCode == null || districtCode == null || wardCode == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "legacyProvinceCode, legacyDistrictCode, legacyWardCode are required (or provide address)");
        }

        List<WardMapping> mappings = wardMappingRepository
                .findByLegacyProvinceCodeAndLegacyDistrictCodeAndLegacyWardCode(provinceCode, districtCode, wardCode);
        if (mappings.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No mapping found for legacy ward");
        }

        ConvertResponse response = new ConvertResponse();
        response.setLegacyProvinceCode(provinceCode);
        response.setLegacyDistrictCode(districtCode);
        response.setLegacyWardCode(wardCode);
        response.setStreet(street);

        List<ConvertCandidate> candidates = new ArrayList<>();
        for (WardMapping m : mappings) {
            ConvertCandidate c = toCandidate(m);
            candidates.add(c);
        }
        response.setCandidates(candidates);

        if (request.getLat() != null && request.getLon() != null && candidates.size() > 1) {
            Optional<String> geoWard = gisQueryService.findWardCodeContaining(
                    request.getLat(), request.getLon(),
                    candidates.stream().map(ConvertCandidate::getNewWardCode).toList());
            if (geoWard.isPresent()) {
                ConvertCandidate resolved = candidates.stream()
                        .filter(c -> c.getNewWardCode().equals(geoWard.get()))
                        .findFirst()
                        .orElse(null);
                response.setResolved(resolved);
                response.setResolution("GEO");
                return response;
            }
        }

        if (candidates.size() == 1) {
            response.setResolved(candidates.getFirst());
            response.setResolution("EXACT");
        } else {
            response.setResolved(candidates.stream().filter(ConvertCandidate::isDefault).findFirst().orElse(null));
            response.setResolution("DEFAULT_FLAGGED");
        }
        return response;
    }

    private ConvertCandidate toCandidate(WardMapping m) {
        ConvertCandidate c = new ConvertCandidate();
        c.setNewProvinceCode(m.getNewProvinceCode());
        c.setNewWardCode(m.getNewWardCode());
        c.setDefault(m.isDefaultNewWard());
        provinceRepository.findById(m.getNewProvinceCode()).map(Province::getFullName).ifPresent(c::setNewProvinceName);
        wardRepository.findById(m.getNewWardCode()).map(Ward::getFullName).ifPresent(c::setNewWardName);
        return c;
    }
}
