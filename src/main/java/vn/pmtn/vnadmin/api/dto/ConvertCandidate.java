package vn.pmtn.vnadmin.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class ConvertCandidate {
    private String newProvinceCode;
    private String newWardCode;
    private String newProvinceName;
    private String newWardName;
    private boolean isDefault;

    public String getNewProvinceCode() { return newProvinceCode; }
    public void setNewProvinceCode(String newProvinceCode) { this.newProvinceCode = newProvinceCode; }
    public String getNewWardCode() { return newWardCode; }
    public void setNewWardCode(String newWardCode) { this.newWardCode = newWardCode; }
    public String getNewProvinceName() { return newProvinceName; }
    public void setNewProvinceName(String newProvinceName) { this.newProvinceName = newProvinceName; }
    public String getNewWardName() { return newWardName; }
    public void setNewWardName(String newWardName) { this.newWardName = newWardName; }

    @JsonProperty("isDefault")
    public boolean isDefault() { return isDefault; }
    public void setDefault(boolean aDefault) { isDefault = aDefault; }
}
