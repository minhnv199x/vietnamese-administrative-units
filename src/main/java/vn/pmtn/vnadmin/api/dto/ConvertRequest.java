package vn.pmtn.vnadmin.api.dto;

public class ConvertRequest {
    private String address;
    private String legacyProvinceCode;
    private String legacyDistrictCode;
    private String legacyWardCode;
    private Double lat;
    private Double lon;
    private boolean parseFirst = true;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getLegacyProvinceCode() { return legacyProvinceCode; }
    public void setLegacyProvinceCode(String legacyProvinceCode) { this.legacyProvinceCode = legacyProvinceCode; }
    public String getLegacyDistrictCode() { return legacyDistrictCode; }
    public void setLegacyDistrictCode(String legacyDistrictCode) { this.legacyDistrictCode = legacyDistrictCode; }
    public String getLegacyWardCode() { return legacyWardCode; }
    public void setLegacyWardCode(String legacyWardCode) { this.legacyWardCode = legacyWardCode; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLon() { return lon; }
    public void setLon(Double lon) { this.lon = lon; }
    public boolean isParseFirst() { return parseFirst; }
    public void setParseFirst(boolean parseFirst) { this.parseFirst = parseFirst; }
}
