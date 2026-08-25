package vn.pmtn.vnadmin.catalog.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

@Entity
@Table(name = "legacy_wards")
@IdClass(LegacyWard.Pk.class)
public class LegacyWard {

    @Id
    @Column(length = 20)
    private String code;

    @Id
    @Column(name = "province_code", length = 20)
    private String provinceCode;

    @Id
    @Column(name = "district_code", length = 20)
    private String districtCode;

    @Column(nullable = false)
    private String name;

    @Column(name = "short_name")
    private String shortName;

    @Column(name = "ward_type")
    private String wardType;

    private Double latitude;
    private Double longitude;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getProvinceCode() { return provinceCode; }
    public void setProvinceCode(String provinceCode) { this.provinceCode = provinceCode; }
    public String getDistrictCode() { return districtCode; }
    public void setDistrictCode(String districtCode) { this.districtCode = districtCode; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getShortName() { return shortName; }
    public void setShortName(String shortName) { this.shortName = shortName; }
    public String getWardType() { return wardType; }
    public void setWardType(String wardType) { this.wardType = wardType; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public static class Pk implements Serializable {
        private String code;
        private String provinceCode;
        private String districtCode;
        public Pk() {}
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Pk pk)) return false;
            return Objects.equals(code, pk.code)
                    && Objects.equals(provinceCode, pk.provinceCode)
                    && Objects.equals(districtCode, pk.districtCode);
        }
        @Override public int hashCode() { return Objects.hash(code, provinceCode, districtCode); }
    }
}
