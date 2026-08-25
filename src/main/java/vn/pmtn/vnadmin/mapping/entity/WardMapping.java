package vn.pmtn.vnadmin.mapping.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "ward_mapping")
public class WardMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "legacy_province_code", nullable = false, length = 20)
    private String legacyProvinceCode;

    @Column(name = "legacy_district_code", nullable = false, length = 20)
    private String legacyDistrictCode;

    @Column(name = "legacy_ward_code", nullable = false, length = 20)
    private String legacyWardCode;

    @Column(name = "new_province_code", nullable = false, length = 20)
    private String newProvinceCode;

    @Column(name = "new_ward_code", nullable = false, length = 20)
    private String newWardCode;

    @Column(name = "is_divided_ward", nullable = false)
    private boolean dividedWard;

    @Column(name = "is_default_new_ward", nullable = false)
    private boolean defaultNewWard;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getLegacyProvinceCode() { return legacyProvinceCode; }
    public void setLegacyProvinceCode(String legacyProvinceCode) { this.legacyProvinceCode = legacyProvinceCode; }
    public String getLegacyDistrictCode() { return legacyDistrictCode; }
    public void setLegacyDistrictCode(String legacyDistrictCode) { this.legacyDistrictCode = legacyDistrictCode; }
    public String getLegacyWardCode() { return legacyWardCode; }
    public void setLegacyWardCode(String legacyWardCode) { this.legacyWardCode = legacyWardCode; }
    public String getNewProvinceCode() { return newProvinceCode; }
    public void setNewProvinceCode(String newProvinceCode) { this.newProvinceCode = newProvinceCode; }
    public String getNewWardCode() { return newWardCode; }
    public void setNewWardCode(String newWardCode) { this.newWardCode = newWardCode; }
    public boolean isDividedWard() { return dividedWard; }
    public void setDividedWard(boolean dividedWard) { this.dividedWard = dividedWard; }
    public boolean isDefaultNewWard() { return defaultNewWard; }
    public void setDefaultNewWard(boolean defaultNewWard) { this.defaultNewWard = defaultNewWard; }
}
