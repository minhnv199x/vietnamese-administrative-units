package vn.pmtn.vnadmin.api.dto;

public class ParseRequest {
    private String address;
    private String mode = "FROM_2025";
    private boolean keepStreet = true;
    private int level = 0;

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }
    public boolean isKeepStreet() { return keepStreet; }
    public void setKeepStreet(boolean keepStreet) { this.keepStreet = keepStreet; }
    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }
}
