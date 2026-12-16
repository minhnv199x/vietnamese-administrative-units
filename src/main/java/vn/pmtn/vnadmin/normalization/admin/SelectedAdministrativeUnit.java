package vn.pmtn.vnadmin.normalization.admin;

/** Ward and province resolved from the user's dropdown {@code wardCode}; authoritative for the output. */
public record SelectedAdministrativeUnit(
        String wardCode,
        String wardName,
        String wardFullName,
        String wardPrefix,
        String provinceCode,
        String provinceName,
        String provinceFullName,
        String provincePrefix,
        String postalCode) {
}
