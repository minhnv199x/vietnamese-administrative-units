package vn.pmtn.vnadmin.normalization.rules;

/**
 * Verified street type label for a street name inside one province (e.g. Hà Nội Old Quarter → {@code Phố}).
 * The same name in another province is not covered ({@code Hàng Nan} in Thanh Hóa).
 *
 * @param lookupKey diacritic-aware key ({@code fold#marks}) so {@code Hàng Giấy} ≠ {@code Hàng Giầy}
 */
public record StreetLabelRule(String provinceCode, String name, String label, String lookupKey) {}
