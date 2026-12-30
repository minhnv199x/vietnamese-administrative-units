package vn.pmtn.vnadmin.building;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.pmtn.vnadmin.building.entity.Building;
import vn.pmtn.vnadmin.building.entity.BuildingAlias;
import vn.pmtn.vnadmin.building.repo.BuildingAliasRepository;
import vn.pmtn.vnadmin.building.repo.BuildingRepository;

@Component
public class JpaBuildingLibraryStore implements BuildingLibraryStore {

    private static final Set<String> ACTIVE = Set.of("VERIFIED", "PENDING");

    private final BuildingRepository buildingRepository;
    private final BuildingAliasRepository aliasRepository;

    public JpaBuildingLibraryStore(BuildingRepository buildingRepository,
                                   BuildingAliasRepository aliasRepository) {
        this.buildingRepository = buildingRepository;
        this.aliasRepository = aliasRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Building findById(Integer id) {
        if (id == null) return null;
        return buildingRepository.findById(id).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Building> findByAliasNormalized(String wardCode, String aliasNormalized) {
        return buildingRepository.findByWardAndAliasNormalized(wardCode, aliasNormalized, ACTIVE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Building> findByMatchKey(String wardCode, String matchKey) {
        return buildingRepository.findByWardKey(wardCode, matchKey, ACTIVE);
    }

    @Override
    @Transactional
    public Building createCandidate(String name, String matchRole, String matchKey,
                                    String provinceCode, String provinceName,
                                    String wardCode, String wardName,
                                    String aliasRaw, String aliasNormalized,
                                    Integer parentBuildingId, String buildingType) {
        int rank = rankForCreate(buildingType);
        List<Building> existing = BuildingLibraryService.filterByParent(
                buildingRepository.findByWardKey(wardCode, matchKey, ACTIVE), parentBuildingId, rank);
        if (!existing.isEmpty()) {
            Building chosen = BuildingLibraryService.picksStrongestWithoutParent(rank) && parentBuildingId == null
                    ? BuildingLibraryService.chooseStrongest(existing)
                    : existing.stream()
                            .filter(b -> "VERIFIED".equals(b.getBuildingStatus()))
                            .min(Comparator.comparing(Building::getId))
                            .orElseGet(() -> existing.stream()
                                    .min(Comparator.comparing(Building::getId))
                                    .orElseThrow());
            if (chosen == null) {
                chosen = existing.stream().min(Comparator.comparing(Building::getId)).orElseThrow();
            }
            ensureAlias(chosen, aliasRaw, aliasNormalized, matchRole);
            if (parentBuildingId != null) {
                assignParentIfEmpty(chosen, parentBuildingId);
            }
            chosen.setUsageCount(chosen.getUsageCount() + 1);
            chosen.setUpdatedAt(Instant.now());
            return buildingRepository.save(chosen);
        }

        Building b = new Building();
        b.setName(name);
        b.setBuildingType(buildingType == null || buildingType.isBlank() ? "BUILDING" : buildingType);
        b.setMatchRole(matchRole);
        b.setMatchKey(matchKey);
        b.setProvinceCode(provinceCode);
        b.setProvinceName(provinceName);
        b.setWardCode(wardCode);
        b.setWardName(wardName);
        b.setParentBuildingId(BuildingLibraryService.canHaveParent(b.getBuildingType()) ? parentBuildingId : null);
        b.setBuildingStatus("PENDING");
        b.setLocationStatus("EMPTY");
        b.setCreatedSource("API");
        b.setUsageCount(1);
        b.setCreatedAt(Instant.now());
        b.setUpdatedAt(Instant.now());
        Building saved = buildingRepository.save(b);

        BuildingAlias alias = new BuildingAlias();
        alias.setBuildingId(saved.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(aliasNormalized);
        alias.setMatchRole(matchRole);
        alias.setSource("API");
        alias.setUsageCount(1);
        alias.setCreatedAt(Instant.now());
        aliasRepository.save(alias);
        return saved;
    }

    private static int rankForCreate(String buildingType) {
        if ("PROJECT".equals(buildingType)) return BuildingLibraryService.RANK_URBAN;
        if ("COMPLEX".equals(buildingType)) return BuildingLibraryService.RANK_COMPLEX;
        if ("BLOCK".equals(buildingType)) return BuildingLibraryService.RANK_BLOCK;
        if ("UNIT_BLOCK".equals(buildingType)) return BuildingLibraryService.RANK_UNIT;
        return BuildingLibraryService.RANK_TOWER;
    }

    @Override
    @Transactional
    public void ensureAlias(Building building, String aliasRaw, String aliasNormalized, String matchRole) {
        var existing = aliasRepository.findByBuildingIdAndAliasRaw(building.getId(), aliasRaw);
        if (existing.isPresent()) {
            BuildingAlias alias = existing.get();
            alias.setUsageCount(alias.getUsageCount() + 1);
            aliasRepository.save(alias);
            return;
        }
        BuildingAlias alias = new BuildingAlias();
        alias.setBuildingId(building.getId());
        alias.setAliasRaw(aliasRaw);
        alias.setAliasNormalized(aliasNormalized);
        alias.setMatchRole(matchRole);
        alias.setSource("API");
        alias.setUsageCount(1);
        alias.setCreatedAt(Instant.now());
        aliasRepository.save(alias);
    }

    @Override
    @Transactional
    public void touchUsage(Building building) {
        building.setUsageCount(building.getUsageCount() + 1);
        building.setUpdatedAt(Instant.now());
        buildingRepository.save(building);
    }

    @Override
    @Transactional
    public void assignParentIfEmpty(Building child, Integer parentBuildingId) {
        if (child == null || parentBuildingId == null) return;
        if (!BuildingLibraryService.canHaveParent(child)) return;
        if (parentBuildingId.equals(child.getId())) return;
        if (child.getParentBuildingId() != null) return;
        child.setParentBuildingId(parentBuildingId);
        child.setUpdatedAt(Instant.now());
        buildingRepository.save(child);
    }
}
