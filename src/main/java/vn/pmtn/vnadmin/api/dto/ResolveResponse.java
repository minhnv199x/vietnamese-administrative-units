package vn.pmtn.vnadmin.api.dto;

import java.util.ArrayList;
import java.util.List;
import vn.pmtn.vnadmin.parser.AdminUnit;

/**
 * Unified new-address result. {@code source} is {@code NEW} when already from-2025,
 * or {@code CONVERTED} when mapped from legacy.
 */
public class ResolveResponse {
    private String source;
    private String resolution;
    private AdminUnit unit;
    private List<ConvertCandidate> candidates = new ArrayList<>();
    private ConvertCandidate resolved;
    private String street;
    private String legacyProvinceCode;
    private String legacyDistrictCode;
    private String legacyWardCode;

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getResolution() { return resolution; }
    public void setResolution(String resolution) { this.resolution = resolution; }
    public AdminUnit getUnit() { return unit; }
    public void setUnit(AdminUnit unit) { this.unit = unit; }
    public List<ConvertCandidate> getCandidates() { return candidates; }
    public void setCandidates(List<ConvertCandidate> candidates) { this.candidates = candidates; }
    public ConvertCandidate getResolved() { return resolved; }
    public void setResolved(ConvertCandidate resolved) { this.resolved = resolved; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getLegacyProvinceCode() { return legacyProvinceCode; }
    public void setLegacyProvinceCode(String legacyProvinceCode) { this.legacyProvinceCode = legacyProvinceCode; }
    public String getLegacyDistrictCode() { return legacyDistrictCode; }
    public void setLegacyDistrictCode(String legacyDistrictCode) { this.legacyDistrictCode = legacyDistrictCode; }
    public String getLegacyWardCode() { return legacyWardCode; }
    public void setLegacyWardCode(String legacyWardCode) { this.legacyWardCode = legacyWardCode; }
}
