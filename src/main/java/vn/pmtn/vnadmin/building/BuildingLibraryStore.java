package vn.pmtn.vnadmin.building;

import java.util.List;
import vn.pmtn.vnadmin.building.entity.Building;

/** Persistence port for lookup/create and parent links. */
public interface BuildingLibraryStore {

    Building findById(Integer id);

    /**
     * Step 1: match exact normalized calling form ({@code alias_normalized}) in the ward.
     * Returns distinct active buildings (PENDING/VERIFIED).
     */
    List<Building> findByAliasNormalized(String wardCode, String aliasNormalized);

    /**
     * Step 2: match core name ({@code building.match_key}) in the ward.
     * Returns distinct active buildings (PENDING/VERIFIED).
     */
    List<Building> findByMatchKey(String wardCode, String matchKey);

    Building createCandidate(String name, String matchRole, String matchKey,
                             String provinceCode, String provinceName,
                             String wardCode, String wardName,
                             String aliasRaw, String aliasNormalized,
                             Integer parentBuildingId, String buildingType);

    void ensureAlias(Building building, String aliasRaw, String aliasNormalized, String matchRole);

    void touchUsage(Building building);

    /** Set parent only when currently null. Does not overwrite a different parent. */
    void assignParentIfEmpty(Building child, Integer parentBuildingId);
}
