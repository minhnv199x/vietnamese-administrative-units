package vn.pmtn.vnadmin.mapping.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import vn.pmtn.vnadmin.api.dto.CompactResolveResponse;
import vn.pmtn.vnadmin.api.dto.CompactUnitInfo;
import vn.pmtn.vnadmin.api.dto.ConvertCandidate;
import vn.pmtn.vnadmin.api.dto.ConvertRequest;
import vn.pmtn.vnadmin.api.dto.ConvertResponse;
import vn.pmtn.vnadmin.api.dto.ResolveRequest;
import vn.pmtn.vnadmin.api.dto.ResolveResponse;
import vn.pmtn.vnadmin.catalog.entity.AdministrativeUnit;
import vn.pmtn.vnadmin.catalog.entity.Province;
import vn.pmtn.vnadmin.catalog.entity.Ward;
import vn.pmtn.vnadmin.catalog.repo.AdministrativeUnitRepository;
import vn.pmtn.vnadmin.catalog.repo.ProvinceRepository;
import vn.pmtn.vnadmin.catalog.repo.WardRepository;
import vn.pmtn.vnadmin.gis.GisQueryService;
import vn.pmtn.vnadmin.parser.AddressParseService;
import vn.pmtn.vnadmin.parser.AdminUnit;
import vn.pmtn.vnadmin.parser.ParseMode;

/**
 * Resolve free-text that may be new (from-2025) or legacy:
 * prefer FROM_2025 (+ optional GIS), otherwise LEGACY parse then convert.
 */
@Service
public class AddressResolveService {

    public static final String SOURCE_NEW = "NEW";
    public static final String SOURCE_CONVERTED = "CONVERTED";
    public static final String RESOLUTION_ALREADY_NEW = "ALREADY_NEW";
    public static final String RESOLUTION_GEO = "GEO";

    private final AddressParseService addressParseService;
    private final ConvertService convertService;
    private final GisQueryService gisQueryService;
    private final ProvinceRepository provinceRepository;
    private final WardRepository wardRepository;
    private final AdministrativeUnitRepository administrativeUnitRepository;

    public AddressResolveService(AddressParseService addressParseService,
                                 ConvertService convertService,
                                 GisQueryService gisQueryService,
                                 ProvinceRepository provinceRepository,
                                 WardRepository wardRepository,
                                 AdministrativeUnitRepository administrativeUnitRepository) {
        this.addressParseService = addressParseService;
        this.convertService = convertService;
        this.gisQueryService = gisQueryService;
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
        this.administrativeUnitRepository = administrativeUnitRepository;
    }

    public ResolveResponse resolve(ResolveRequest request) {
        if (request == null || request.getAddress() == null || request.getAddress().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "address is required");
        }

        String address = request.getAddress();
        AdminUnit from2025 = addressParseService.parse(address, ParseMode.FROM_2025, request.isKeepStreet(), 2);
        AdminUnit legacy = addressParseService.parse(address, ParseMode.LEGACY, request.isKeepStreet(), 3);

        // Complete legacy (3 levels) → always convert.
        if (isCompleteLegacy(legacy)) {
            return convertLegacyAddress(request);
        }

        // District present ⇒ address is written in old style; do not trust FROM_2025 name hits
        // (e.g. leftover province "Ha Nam" matching new "Phuong Ha Nam").
        boolean looksLegacy = legacy.getDistrictCode() != null && !legacy.getDistrictCode().isBlank();
        if (!looksLegacy && isCompleteNew(from2025)) {
            return fromNewUnit(from2025, RESOLUTION_ALREADY_NEW);
        }

        if (request.getLat() != null && request.getLon() != null) {
            String street = from2025.getStreet() != null ? from2025.getStreet() : legacy.getStreet();
            Optional<ResolveResponse> geo = fromGis(request.getLat(), request.getLon(), street);
            if (geo.isPresent()) {
                return geo.get();
            }
        }

        return convertLegacyAddress(request);
    }

    /** Same resolve flow; response only has display / street / address / ward / province. */
    public CompactResolveResponse resolveCompact(ResolveRequest request) {
        ResolveResponse resolved = resolve(request);
        AdminUnit unit = resolved.getUnit();
        if (unit == null || unit.getWardCode() == null || unit.getProvinceCode() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Resolved address is incomplete");
        }

        Ward ward = wardRepository.findById(unit.getWardCode())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ward not found"));
        Province province = provinceRepository.findById(unit.getProvinceCode())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Province not found"));

        CompactUnitInfo wardInfo = toCompactUnit(ward.getCode(), ward.getName(), ward.getFullName(),
                ward.getAdministrativeUnitId());
        CompactUnitInfo provinceInfo = toCompactUnit(province.getCode(), province.getName(), province.getFullName(),
                province.getAdministrativeUnitId());

        CompactResolveResponse response = new CompactResolveResponse();
        response.setDisplay(unit.getAddress());
        response.setStreet(resolved.getStreet() != null ? resolved.getStreet() : unit.getStreet());
        response.setAddress(wardInfo.getFullName() + ", " + provinceInfo.getFullName());
        response.setWard(wardInfo);
        response.setProvince(provinceInfo);
        return response;
    }

    private CompactUnitInfo toCompactUnit(String code, String name, String fullName, Integer unitId) {
        CompactUnitInfo info = new CompactUnitInfo();
        info.setCode(code);
        info.setName(name);
        info.setFullName(fullName);
        if (unitId != null) {
            administrativeUnitRepository.findById(unitId)
                    .map(AdministrativeUnit::getShortName)
                    .ifPresent(info::setPrefix);
        }
        return info;
    }

    private ResolveResponse convertLegacyAddress(ResolveRequest request) {
        try {
            ConvertRequest convertRequest = new ConvertRequest();
            convertRequest.setAddress(request.getAddress());
            convertRequest.setParseFirst(true);
            convertRequest.setLat(request.getLat());
            convertRequest.setLon(request.getLon());
            return fromConverted(convertService.convert(convertRequest));
        } catch (ResponseStatusException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Address is not a complete new unit and cannot be converted from legacy: "
                            + ex.getReason());
        }
    }

    public static boolean isCompleteNew(AdminUnit unit) {
        return unit != null
                && unit.getProvinceCode() != null && !unit.getProvinceCode().isBlank()
                && unit.getWardCode() != null && !unit.getWardCode().isBlank();
    }

    public static boolean isCompleteLegacy(AdminUnit unit) {
        return unit != null
                && unit.getProvinceCode() != null && !unit.getProvinceCode().isBlank()
                && unit.getDistrictCode() != null && !unit.getDistrictCode().isBlank()
                && unit.getWardCode() != null && !unit.getWardCode().isBlank();
    }

    private Optional<ResolveResponse> fromGis(double lat, double lon, String street) {
        Optional<Map<String, Object>> hit = gisQueryService.contains(lat, lon);
        if (hit.isEmpty()) {
            return Optional.empty();
        }
        Map<String, Object> row = hit.get();
        AdminUnit unit = new AdminUnit();
        unit.setStreet(street);
        unit.setProvinceCode(stringVal(row.get("province_code")));
        unit.setProvince(stringVal(row.get("province_name")));
        unit.setWardCode(stringVal(row.get("ward_code")));
        unit.setWard(stringVal(row.get("ward_name")));
        enrichShortNames(unit);
        if (!isCompleteNew(unit)) {
            return Optional.empty();
        }
        return Optional.of(fromNewUnit(unit, RESOLUTION_GEO));
    }

    private ResolveResponse fromNewUnit(AdminUnit unit, String resolution) {
        ConvertCandidate candidate = toCandidate(unit.getProvinceCode(), unit.getWardCode(),
                unit.getProvince(), unit.getWard(), true);
        ResolveResponse response = new ResolveResponse();
        response.setSource(SOURCE_NEW);
        response.setResolution(resolution);
        response.setUnit(unit);
        response.setStreet(unit.getStreet());
        response.setCandidates(List.of(candidate));
        response.setResolved(candidate);
        return response;
    }

    private ResolveResponse fromConverted(ConvertResponse converted) {
        ResolveResponse response = new ResolveResponse();
        response.setSource(SOURCE_CONVERTED);
        response.setResolution(converted.getResolution());
        response.setCandidates(converted.getCandidates());
        response.setResolved(converted.getResolved());
        response.setStreet(converted.getStreet());
        response.setLegacyProvinceCode(converted.getLegacyProvinceCode());
        response.setLegacyDistrictCode(converted.getLegacyDistrictCode());
        response.setLegacyWardCode(converted.getLegacyWardCode());

        ConvertCandidate resolved = converted.getResolved();
        if (resolved != null) {
            AdminUnit unit = new AdminUnit();
            unit.setStreet(converted.getStreet());
            unit.setProvinceCode(resolved.getNewProvinceCode());
            unit.setProvince(resolved.getNewProvinceName());
            unit.setWardCode(resolved.getNewWardCode());
            unit.setWard(resolved.getNewWardName());
            enrichShortNames(unit);
            response.setUnit(unit);
        }
        return response;
    }

    private ConvertCandidate toCandidate(String provinceCode, String wardCode,
                                         String provinceName, String wardName, boolean isDefault) {
        ConvertCandidate c = new ConvertCandidate();
        c.setNewProvinceCode(provinceCode);
        c.setNewWardCode(wardCode);
        c.setNewProvinceName(provinceName);
        c.setNewWardName(wardName);
        c.setDefault(isDefault);
        if (c.getNewProvinceName() == null) {
            provinceRepository.findById(provinceCode).map(Province::getFullName).ifPresent(c::setNewProvinceName);
        }
        if (c.getNewWardName() == null) {
            wardRepository.findById(wardCode).map(Ward::getFullName).ifPresent(c::setNewWardName);
        }
        return c;
    }

    private void enrichShortNames(AdminUnit unit) {
        if (unit.getProvinceCode() != null) {
            provinceRepository.findById(unit.getProvinceCode()).ifPresent(p -> {
                if (unit.getProvince() == null) unit.setProvince(p.getFullName());
                if (unit.getShortProvince() == null) unit.setShortProvince(p.getName());
            });
        }
        if (unit.getWardCode() != null) {
            wardRepository.findById(unit.getWardCode()).ifPresent(w -> {
                if (unit.getWard() == null) unit.setWard(w.getFullName());
                if (unit.getShortWard() == null) unit.setShortWard(w.getName());
            });
        }
    }

    private static String stringVal(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
