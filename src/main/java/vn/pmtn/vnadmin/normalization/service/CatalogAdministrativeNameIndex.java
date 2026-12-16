package vn.pmtn.vnadmin.normalization.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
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
import vn.pmtn.vnadmin.mapping.repo.WardMappingRepository;
import vn.pmtn.vnadmin.normalization.admin.AdminEra;
import vn.pmtn.vnadmin.normalization.admin.AdminNameEntry;
import vn.pmtn.vnadmin.normalization.admin.AdminNameKeys;
import vn.pmtn.vnadmin.normalization.admin.AdminUnitLevel;
import vn.pmtn.vnadmin.normalization.admin.AdministrativeNameIndex;

/** Name index over the current and legacy catalogs, built on first use and kept in memory (catalogs are static). */
@Component
public class CatalogAdministrativeNameIndex implements AdministrativeNameIndex {

    private final ProvinceRepository provinceRepository;
    private final WardRepository wardRepository;
    private final LegacyProvinceRepository legacyProvinceRepository;
    private final LegacyDistrictRepository legacyDistrictRepository;
    private final LegacyWardRepository legacyWardRepository;
    private final WardMappingRepository wardMappingRepository;

    private volatile Map<String, List<AdminNameEntry>> entries;
    private final Map<String, Set<String>> legacyProvinceCodes = new ConcurrentHashMap<>();

    public CatalogAdministrativeNameIndex(ProvinceRepository provinceRepository,
                                          WardRepository wardRepository,
                                          LegacyProvinceRepository legacyProvinceRepository,
                                          LegacyDistrictRepository legacyDistrictRepository,
                                          LegacyWardRepository legacyWardRepository,
                                          WardMappingRepository wardMappingRepository) {
        this.provinceRepository = provinceRepository;
        this.wardRepository = wardRepository;
        this.legacyProvinceRepository = legacyProvinceRepository;
        this.legacyDistrictRepository = legacyDistrictRepository;
        this.legacyWardRepository = legacyWardRepository;
        this.wardMappingRepository = wardMappingRepository;
    }

    @Override
    public List<AdminNameEntry> find(String lookupKey) {
        return entries().getOrDefault(lookupKey, List.of());
    }

    @Override
    public Set<String> legacyProvinceCodesOf(String currentProvinceCode) {
        return legacyProvinceCodes.computeIfAbsent(currentProvinceCode, code -> {
            Set<String> codes = new LinkedHashSet<>(
                    wardMappingRepository.findDistinctLegacyProvinceCodesByNewProvinceCode(code));
            codes.add(code);
            return Set.copyOf(codes);
        });
    }

    private Map<String, List<AdminNameEntry>> entries() {
        Map<String, List<AdminNameEntry>> local = entries;
        if (local == null) {
            synchronized (this) {
                local = entries;
                if (local == null) {
                    local = build();
                    entries = local;
                }
            }
        }
        return local;
    }

    private Map<String, List<AdminNameEntry>> build() {
        Map<String, List<AdminNameEntry>> map = new HashMap<>();
        for (Province p : provinceRepository.findAll()) {
            add(map, new AdminNameEntry(AdminUnitLevel.PROVINCE, AdminEra.CURRENT, p.getCode(), p.getCode(),
                    p.getFullName()), p.getFullName(), p.getName());
        }
        for (Ward w : wardRepository.findAll()) {
            add(map, new AdminNameEntry(AdminUnitLevel.WARD, AdminEra.CURRENT, w.getCode(), w.getProvinceCode(),
                    w.getFullName()), w.getFullName(), w.getName());
        }
        for (LegacyProvince p : legacyProvinceRepository.findAll()) {
            add(map, new AdminNameEntry(AdminUnitLevel.PROVINCE, AdminEra.LEGACY, p.getCode(), p.getCode(),
                    p.getName()), p.getName(), p.getShortName());
        }
        for (LegacyDistrict d : legacyDistrictRepository.findAll()) {
            add(map, new AdminNameEntry(AdminUnitLevel.DISTRICT, AdminEra.LEGACY, d.getCode(), d.getProvinceCode(),
                    d.getName()), d.getName(), d.getShortName());
        }
        for (LegacyWard w : legacyWardRepository.findAll()) {
            add(map, new AdminNameEntry(AdminUnitLevel.WARD, AdminEra.LEGACY, w.getCode(), w.getProvinceCode(),
                    w.getName()), w.getName(), w.getShortName());
        }
        Map<String, List<AdminNameEntry>> frozen = new HashMap<>(map.size());
        map.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        return Map.copyOf(frozen);
    }

    private static void add(Map<String, List<AdminNameEntry>> map, AdminNameEntry entry, String fullName,
                            String shortName) {
        for (String key : AdminNameKeys.catalogKeys(fullName, shortName)) {
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(entry);
        }
    }
}
