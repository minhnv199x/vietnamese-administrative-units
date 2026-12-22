package vn.pmtn.vnadmin.building.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "building")
public class Building {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String name;

    @Column(name = "building_type", nullable = false, length = 30)
    private String buildingType = "BUILDING";

    @Column(name = "display_name", insertable = false, updatable = false, length = 280)
    private String displayName;

    @Column(name = "match_role", nullable = false, length = 40)
    private String matchRole;

    @Column(name = "match_key", nullable = false)
    private String matchKey;

    @Column(name = "province_code", length = 20)
    private String provinceCode;

    @Column(name = "province_name", length = 150)
    private String provinceName;

    @Column(name = "ward_code", length = 20)
    private String wardCode;

    @Column(name = "ward_name", length = 150)
    private String wardName;

    @Column(name = "parent_building_id")
    private Integer parentBuildingId;

    @Column(precision = 10, scale = 7)
    private BigDecimal latitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal longitude;

    @Column(name = "location_source", length = 30)
    private String locationSource;

    @Column(name = "location_status", nullable = false, length = 20)
    private String locationStatus = "EMPTY";

    @Column(name = "building_status", nullable = false, length = 20)
    private String buildingStatus = "PENDING";

    @Column(name = "location_confirm_count", nullable = false)
    private int locationConfirmCount;

    @Column(name = "usage_count", nullable = false)
    private long usageCount;

    @Column(name = "merged_into_building_id")
    private Integer mergedIntoBuildingId;

    @Column(name = "created_source", nullable = false, length = 30)
    private String createdSource = "API";

    @Column(name = "verification_method", length = 20)
    private String verificationMethod;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "verified_by", length = 100)
    private String verifiedBy;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getBuildingType() { return buildingType; }
    public void setBuildingType(String buildingType) { this.buildingType = buildingType; }
    public String getDisplayName() {
        if (displayName != null && !displayName.isBlank()) return displayName;
        return vn.pmtn.vnadmin.building.BuildingDisplayName.of(buildingType, name);
    }
    public String getMatchRole() { return matchRole; }
    public void setMatchRole(String matchRole) { this.matchRole = matchRole; }
    public String getMatchKey() { return matchKey; }
    public void setMatchKey(String matchKey) { this.matchKey = matchKey; }
    public String getProvinceCode() { return provinceCode; }
    public void setProvinceCode(String provinceCode) { this.provinceCode = provinceCode; }
    public String getProvinceName() { return provinceName; }
    public void setProvinceName(String provinceName) { this.provinceName = provinceName; }
    public String getWardCode() { return wardCode; }
    public void setWardCode(String wardCode) { this.wardCode = wardCode; }
    public String getWardName() { return wardName; }
    public void setWardName(String wardName) { this.wardName = wardName; }
    public Integer getParentBuildingId() { return parentBuildingId; }
    public void setParentBuildingId(Integer parentBuildingId) { this.parentBuildingId = parentBuildingId; }
    public BigDecimal getLatitude() { return latitude; }
    public void setLatitude(BigDecimal latitude) { this.latitude = latitude; }
    public BigDecimal getLongitude() { return longitude; }
    public void setLongitude(BigDecimal longitude) { this.longitude = longitude; }
    public String getLocationSource() { return locationSource; }
    public void setLocationSource(String locationSource) { this.locationSource = locationSource; }
    public String getLocationStatus() { return locationStatus; }
    public void setLocationStatus(String locationStatus) { this.locationStatus = locationStatus; }
    public String getBuildingStatus() { return buildingStatus; }
    public void setBuildingStatus(String buildingStatus) { this.buildingStatus = buildingStatus; }
    public int getLocationConfirmCount() { return locationConfirmCount; }
    public void setLocationConfirmCount(int locationConfirmCount) { this.locationConfirmCount = locationConfirmCount; }
    public long getUsageCount() { return usageCount; }
    public void setUsageCount(long usageCount) { this.usageCount = usageCount; }
    public Integer getMergedIntoBuildingId() { return mergedIntoBuildingId; }
    public void setMergedIntoBuildingId(Integer mergedIntoBuildingId) { this.mergedIntoBuildingId = mergedIntoBuildingId; }
    public String getCreatedSource() { return createdSource; }
    public void setCreatedSource(String createdSource) { this.createdSource = createdSource; }
    public String getVerificationMethod() { return verificationMethod; }
    public void setVerificationMethod(String verificationMethod) { this.verificationMethod = verificationMethod; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(Instant verifiedAt) { this.verifiedAt = verifiedAt; }
    public String getVerifiedBy() { return verifiedBy; }
    public void setVerifiedBy(String verifiedBy) { this.verifiedBy = verifiedBy; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
