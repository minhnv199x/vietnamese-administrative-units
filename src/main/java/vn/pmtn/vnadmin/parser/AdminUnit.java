package vn.pmtn.vnadmin.parser;

public class AdminUnit {
    private String province;
    private String district;
    private String ward;
    private String street;
    private String shortProvince;
    private String shortDistrict;
    private String shortWard;
    private String districtType;
    private String wardType;
    private String provinceCode;
    private String districtCode;
    private String wardCode;
    private Double latitude;
    private Double longitude;
    private String provinceKey;
    private String districtKey;
    private String wardKey;
    private boolean showDistrict;

    public String getAddress() {
        return getAddress(false);
    }

    public String getAddress(boolean shortName) {
        String[] parts = shortName
                ? new String[]{street, shortWard, shortDistrict, shortProvince}
                : new String[]{street, ward, district, province};
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isBlank()) continue;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(p);
        }
        return sb.toString();
    }

    public String getProvince() { return province; }
    public void setProvince(String province) { this.province = province; }
    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }
    public String getWard() { return ward; }
    public void setWard(String ward) { this.ward = ward; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getShortProvince() { return shortProvince; }
    public void setShortProvince(String shortProvince) { this.shortProvince = shortProvince; }
    public String getShortDistrict() { return shortDistrict; }
    public void setShortDistrict(String shortDistrict) { this.shortDistrict = shortDistrict; }
    public String getShortWard() { return shortWard; }
    public void setShortWard(String shortWard) { this.shortWard = shortWard; }
    public String getDistrictType() { return districtType; }
    public void setDistrictType(String districtType) { this.districtType = districtType; }
    public String getWardType() { return wardType; }
    public void setWardType(String wardType) { this.wardType = wardType; }
    public String getProvinceCode() { return provinceCode; }
    public void setProvinceCode(String provinceCode) { this.provinceCode = provinceCode; }
    public String getDistrictCode() { return districtCode; }
    public void setDistrictCode(String districtCode) { this.districtCode = districtCode; }
    public String getWardCode() { return wardCode; }
    public void setWardCode(String wardCode) { this.wardCode = wardCode; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public String getProvinceKey() { return provinceKey; }
    public void setProvinceKey(String provinceKey) { this.provinceKey = provinceKey; }
    public String getDistrictKey() { return districtKey; }
    public void setDistrictKey(String districtKey) { this.districtKey = districtKey; }
    public String getWardKey() { return wardKey; }
    public void setWardKey(String wardKey) { this.wardKey = wardKey; }
    public boolean isShowDistrict() { return showDistrict; }
    public void setShowDistrict(boolean showDistrict) { this.showDistrict = showDistrict; }
}
