package vn.pmtn.vnadmin.building.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "building_alias")
public class BuildingAlias {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "building_id", nullable = false)
    private Integer buildingId;

    @Column(name = "alias_raw", nullable = false)
    private String aliasRaw;

    @Column(name = "alias_normalized", nullable = false)
    private String aliasNormalized;

    @Column(name = "match_role", nullable = false, length = 40)
    private String matchRole;

    @Column(nullable = false, length = 30)
    private String source = "API";

    @Column(name = "usage_count", nullable = false)
    private long usageCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Integer getId() { return id; }
    public void setId(Integer id) { this.id = id; }
    public Integer getBuildingId() { return buildingId; }
    public void setBuildingId(Integer buildingId) { this.buildingId = buildingId; }
    public String getAliasRaw() { return aliasRaw; }
    public void setAliasRaw(String aliasRaw) { this.aliasRaw = aliasRaw; }
    public String getAliasNormalized() { return aliasNormalized; }
    public void setAliasNormalized(String aliasNormalized) { this.aliasNormalized = aliasNormalized; }
    public String getMatchRole() { return matchRole; }
    public void setMatchRole(String matchRole) { this.matchRole = matchRole; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public long getUsageCount() { return usageCount; }
    public void setUsageCount(long usageCount) { this.usageCount = usageCount; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
