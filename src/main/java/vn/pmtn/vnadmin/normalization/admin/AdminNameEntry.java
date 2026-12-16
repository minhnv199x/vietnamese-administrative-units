package vn.pmtn.vnadmin.normalization.admin;

/**
 * One administrative unit reachable by name.
 *
 * @param provinceCode for provinces their own code; for districts/wards the parent province code of the same era
 */
public record AdminNameEntry(AdminUnitLevel level, AdminEra era, String code, String provinceCode, String fullName) {
}
