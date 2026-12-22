package vn.pmtn.vnadmin.building;

import java.math.BigDecimal;
import vn.pmtn.vnadmin.building.entity.Building;

/** Library hit attached to one recognized building-like component. */
public record BuildingAttachment(
        Integer buildingId,
        String name,
        String displayName,
        String buildingType,
        String buildingStatus,
        String locationStatus,
        String locationSource,
        BigDecimal latitude,
        BigDecimal longitude,
        Integer parentBuildingId) {

    static BuildingAttachment from(Building b) {
        boolean locationVerified = "VERIFIED".equals(b.getLocationStatus());
        return new BuildingAttachment(
                b.getId(),
                b.getName(),
                b.getDisplayName(),
                b.getBuildingType(),
                b.getBuildingStatus(),
                b.getLocationStatus(),
                b.getLocationSource(),
                locationVerified ? b.getLatitude() : null,
                locationVerified ? b.getLongitude() : null,
                b.getParentBuildingId());
    }
}
