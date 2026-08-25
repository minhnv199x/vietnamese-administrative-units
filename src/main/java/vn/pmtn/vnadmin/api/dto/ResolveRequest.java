package vn.pmtn.vnadmin.api.dto;

public class ResolveRequest {
    private String address;
    private Double lat;
    private Double lon;
    private boolean keepStreet = true;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLon() { return lon; }
    public void setLon(Double lon) { this.lon = lon; }
    public boolean isKeepStreet() { return keepStreet; }
    public void setKeepStreet(boolean keepStreet) { this.keepStreet = keepStreet; }
}
