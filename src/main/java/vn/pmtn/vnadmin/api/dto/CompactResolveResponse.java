package vn.pmtn.vnadmin.api.dto;

public class CompactResolveResponse {
    private String display;
    private String street;
    private String address;
    private CompactUnitInfo ward;
    private CompactUnitInfo province;

    public String getDisplay() { return display; }
    public void setDisplay(String display) { this.display = display; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public CompactUnitInfo getWard() { return ward; }
    public void setWard(CompactUnitInfo ward) { this.ward = ward; }
    public CompactUnitInfo getProvince() { return province; }
    public void setProvince(CompactUnitInfo province) { this.province = province; }
}
