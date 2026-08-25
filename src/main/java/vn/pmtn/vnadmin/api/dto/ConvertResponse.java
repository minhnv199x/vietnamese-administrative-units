package vn.pmtn.vnadmin.api.dto;

import java.util.ArrayList;
import java.util.List;

public class ConvertResponse {
    private List<ConvertCandidate> candidates = new ArrayList<>();
    private ConvertCandidate resolved;
    private String resolution;
    private String legacyProvinceCode;
    private String legacyDistrictCode;
    private String legacyWardCode;
    private String street;

    public List<ConvertCandidate> getCandidates() { return candidates; }
    public void setCandidates(List<ConvertCandidate> candidates) { this.candidates = candidates; }
    public ConvertCandidate getResolved() { return resolved; }
    public void setResolved(ConvertCandidate resolved) { this.resolved = resolved; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public String getLegacyProvinceCode() { return legacyProvinceCode; }
    public void setLegacyProvinceCode(String legacyProvinceCode) { this.legacyProvinceCode = legacyProvinceCode; }
    public String getLegacyDistrictCode() { return legacyDistrictCode; }
    public void setLegacyDistrictCode(String legacyDistrictCode) { this.legacyDistrictCode = legacyDistrictCode; }
    public String getLegacyWardCode() { return legacyWardCode; }
    public void setLegacyWardCode(String legacyWardCode) { this.legacyWardCode = legacyWardCode; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
}
