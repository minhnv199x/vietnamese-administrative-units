package vn.pmtn.vnadmin.normalization.rules;

/** Administrative level implied by a prefix such as "Phường" or "Q.". */
public enum AdminPrefixLevel {
    WARD,
    DISTRICT,
    /** "Thành phố": a province-level city or a legacy provincial city (district level). */
    CITY,
    PROVINCE
}
