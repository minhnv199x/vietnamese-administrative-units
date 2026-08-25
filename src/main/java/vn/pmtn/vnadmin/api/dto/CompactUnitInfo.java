package vn.pmtn.vnadmin.api.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class CompactUnitInfo {
    private String code;
    private String name;
    private String fullName;
    private String prefix;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    @JsonProperty("full_name")
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPrefix() { return prefix; }
    public void setPrefix(String prefix) { this.prefix = prefix; }
}
