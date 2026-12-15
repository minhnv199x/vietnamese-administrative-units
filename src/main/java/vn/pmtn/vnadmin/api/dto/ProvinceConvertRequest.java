package vn.pmtn.vnadmin.api.dto;

public class ProvinceConvertRequest {
    private String address;
    private String legacyProvinceCode;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getLegacyProvinceCode() { return legacyProvinceCode; }
    public void setLegacyProvinceCode(String legacyProvinceCode) { this.legacyProvinceCode = legacyProvinceCode; }
}
