package vn.pmtn.vnadmin.normalization.admin;

public enum AdminUnitLevel {
    COUNTRY,
    PROVINCE,
    /** Only exists in the legacy (pre-07/2025) three-level structure. */
    DISTRICT,
    WARD
}
