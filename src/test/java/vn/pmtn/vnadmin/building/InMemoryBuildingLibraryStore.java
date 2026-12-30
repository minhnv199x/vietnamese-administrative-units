package vn.pmtn.vnadmin.building;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.building.entity.BuildingAlias;

/** In-memory store for unit tests (no MariaDB). */
public class InMemoryBuildingLibraryStore implements BuildingLibraryStore {

    private final AtomicInteger buildingSeq = new AtomicInteger(1);
    private final AtomicInteger aliasSeq = new AtomicInteger(1);
    private final Map<Integer, Building> buildings = new LinkedHashMap<>();
    private final Map<Integer, BuildingAlias> aliases = new LinkedHashMap<>();

    public Map<Integer, Building> buildings() {
        return buildings;
    }

    public Map<Integer, BuildingAlias> aliases() {
        return aliases;
    }

    public Building seedVerified(String name, String matchRole, String matchKey,
                                 String wardCode, String provinceCode,
                                 String aliasRaw) {
        Building b = new Building();
        b.setId(buildingSeq.getAndIncrement());
        b.setName(name);
        b.setMatchRole(matchRole);
        b.setMatchKey(matchKey);
        b.setWardCode(wardCode);
        b.setProvinceCode(provinceCode);
        b.setBuildingStatus("VERIFIED");
        b.setLocationStatus("EMPTY");
        b.setCreatedSource("ADMIN");
        b.setVerificationMethod("ADMIN");
        b.setVerifiedAt(Instant.now());
        b.setCreatedAt(Instant.now());
        b.setUpdatedAt(Instant.now());
        buildings.put(b.getId(), b);

        BuildingAlias alias = new BuildingAlias();
        alias.setId(aliasSeq.getAndIncrement());
        alias.setBuildingId(b.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(BuildingLibraryService.aliasNormalized(aliasRaw));
        alias.setMatchRole(matchRole);
        alias.setSource("ADMIN");
        alias.setCreatedAt(Instant.now());
        aliases.put(alias.getId(), alias);
        return b;
    }

    public Building seedPending(String name, String matchRole, String matchKey,
                                String wardCode, String provinceCode,
                                String aliasRaw) {
        Building b = new Building();
        b.setId(buildingSeq.getAndIncrement());
        b.setName(name);
        b.setMatchRole(matchRole);
        b.setMatchKey(matchKey);
        b.setWardCode(wardCode);
        b.setProvinceCode(provinceCode);
        b.setBuildingStatus("PENDING");
        b.setLocationStatus("EMPTY");
        b.setCreatedSource("API");
        b.setCreatedAt(Instant.now());
        b.setUpdatedAt(Instant.now());
        buildings.put(b.getId(), b);

        BuildingAlias alias = new BuildingAlias();
        alias.setId(aliasSeq.getAndIncrement());
        alias.setBuildingId(b.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(BuildingLibraryService.aliasNormalized(aliasRaw));
        alias.setMatchRole(matchRole);
        alias.setSource("API");
        alias.setCreatedAt(Instant.now());
        aliases.put(alias.getId(), alias);
        return b;
    }

    public Building seedVerifiedWithLocation(String name, String matchRole, String matchKey,
                                             String wardCode, String provinceCode,
                                             String aliasRaw,
                                             java.math.BigDecimal lat, java.math.BigDecimal lon) {
        Building b = seedVerified(name, matchRole, matchKey, wardCode, provinceCode, aliasRaw);
        b.setLatitude(lat);
        b.setLongitude(lon);
        b.setLocationStatus("VERIFIED");
        b.setLocationSource("ADMIN");
        return b;
    }

    @Override
    public Building findById(Integer id) {
        return id == null ? null : buildings.get(id);
    }

    @Override
    public List<Building> findByAliasNormalized(String wardCode, String aliasNormalized) {
        Map<Integer, Building> hits = new LinkedHashMap<>();
        for (BuildingAlias a : aliases.values()) {
            if (!Objects.equals(aliasNormalized, a.getAliasNormalized())) continue;
            Building b = buildings.get(a.getBuildingId());
            if (b == null) continue;
            if (!Objects.equals(wardCode, b.getWardCode())) continue;
            if (!"VERIFIED".equals(b.getBuildingStatus()) && !"PENDING".equals(b.getBuildingStatus())) continue;
            hits.put(b.getId(), b);
        }
        return new ArrayList<>(hits.values());
    }

    @Override
    public List<Building> findByMatchKey(String wardCode, String matchKey) {
        Map<Integer, Building> hits = new LinkedHashMap<>();
        for (Building b : buildings.values()) {
            if (!Objects.equals(wardCode, b.getWardCode())) continue;
            if (!"VERIFIED".equals(b.getBuildingStatus()) && !"PENDING".equals(b.getBuildingStatus())) continue;
            if (Objects.equals(matchKey, b.getMatchKey())) {
                hits.put(b.getId(), b);
            }
        }
        return new ArrayList<>(hits.values());
    }

    @Override
    public Building createCandidate(String name, String matchRole, String matchKey,
                                    String provinceCode, String provinceName,
                                    String wardCode, String wardName,
                                    String aliasRaw, String aliasNormalized,
                                    Integer parentBuildingId, String buildingType) {
        Building b = new Building();
        b.setId(buildingSeq.getAndIncrement());
        b.setName(name);
        b.setMatchRole(matchRole);
        b.setMatchKey(matchKey);
        b.setProvinceCode(provinceCode);
        b.setProvinceName(provinceName);
        b.setWardCode(wardCode);
        b.setWardName(wardName);
        b.setParentBuildingId(BuildingLibraryService.canHaveParent(buildingType) ? parentBuildingId : null);
        b.setBuildingType(buildingType == null || buildingType.isBlank() ? "BUILDING" : buildingType);
        b.setBuildingStatus("PENDING");
        b.setLocationStatus("EMPTY");
        b.setCreatedSource("API");
        b.setUsageCount(1);
        b.setCreatedAt(Instant.now());
        b.setUpdatedAt(Instant.now());
        buildings.put(b.getId(), b);

        BuildingAlias alias = new BuildingAlias();
        alias.setId(aliasSeq.getAndIncrement());
        alias.setBuildingId(b.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(aliasNormalized);
        alias.setMatchRole(matchRole);
        alias.setSource("API");
        alias.setUsageCount(1);
        alias.setCreatedAt(Instant.now());
        aliases.put(alias.getId(), alias);
        return b;
    }

    @Override
    public void ensureAlias(Building building, String aliasRaw, String aliasNormalized, String matchRole) {
        for (BuildingAlias a : aliases.values()) {
            if (Objects.equals(a.getBuildingId(), building.getId())
                    && Objects.equals(a.getAliasRaw(), aliasRaw)) {
                a.setUsageCount(a.getUsageCount() + 1);
                return;
            }
        }
        BuildingAlias alias = new BuildingAlias();
        alias.setId(aliasSeq.getAndIncrement());
        alias.setBuildingId(building.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(aliasNormalized);
        alias.setMatchRole(matchRole);
        alias.setSource("API");
        alias.setUsageCount(1);
        alias.setCreatedAt(Instant.now());
        aliases.put(alias.getId(), alias);
    }

    @Override
    public void touchUsage(Building building) {
        building.setUsageCount(building.getUsageCount() + 1);
        building.setUpdatedAt(Instant.now());
    }

    @Override
    public void assignParentIfEmpty(Building child, Integer parentBuildingId) {
        if (child == null || parentBuildingId == null) return;
        if (!BuildingLibraryService.canHaveParent(child)) return;
        if (parentBuildingId.equals(child.getId())) return;
        if (child.getParentBuildingId() != null) return;
        child.setParentBuildingId(parentBuildingId);
        child.setUpdatedAt(Instant.now());
    }
}
